package locker.service.payment;

import com.fasterxml.jackson.databind.JsonNode;
import locker.service.card.CardArchiveService;
import locker.service.card.SmartCardService;
import locker.service.card.VirtualCardLifecycleService;
import locker.service.user.UserAccountService.Identity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class TopupService {
    private final JdbcTemplate db;
    private final ZaloPayGateway gateway;
    private final VirtualCardLifecycleService owners;
    private final CardArchiveService archive;
    private final SmartCardService card;

    public TopupService(JdbcTemplate db,ZaloPayGateway gateway,VirtualCardLifecycleService owners,
                        CardArchiveService archive,SmartCardService card) {
        this.db=db; this.gateway=gateway; this.owners=owners; this.archive=archive; this.card=card;
    }

    public Map<String,Object> create(Identity user,String cardId,Object rawAmount,UUID requestKey) {
        gateway.requireConfigured();
        long amount=amount(rawAmount);
        owners.requireOwner(cardId,user.profileCode()); requireActive(cardId);
        String id=LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).format(DateTimeFormatter.ofPattern("yyMMdd"))
                +"_"+UUID.randomUUID().toString().replace("-","");
        int inserted=db.update("INSERT INTO payment_orders(id,account_id,card_id,request_key,amount) VALUES (?,?,?,?,?) ON CONFLICT(account_id,request_key) DO NOTHING",
                id,user.accountId(),cardId,requestKey,amount);
        var order=db.queryForMap("SELECT * FROM payment_orders WHERE account_id=? AND request_key=?",user.accountId(),requestKey);
        if (!cardId.equals(order.get("card_id")) || amount!=((Number)order.get("amount")).longValue())
            throw new IllegalArgumentException("Mã yêu cầu đã dùng cho một giao dịch khác.");
        if (inserted==0) return view(order);
        // The order is committed before the outbound request. A timeout never creates another order on retry.
        JsonNode result=gateway.create(id,user.accountId().toString(),amount);
        if (result.path("return_code").asInt()!=1) {
            db.update("UPDATE payment_orders SET payment_status='FAILED' WHERE id=? AND payment_status='PENDING'",id);
            throw new IllegalArgumentException("ZaloPay chưa chấp nhận đơn. Hãy kiểm tra lại cấu hình hoặc thử đơn mới.");
        }
        String url=result.path("order_url").asText("");
        if (!safePaymentUrl(url)) throw new IllegalStateException("Không nhận được địa chỉ thanh toán hợp lệ. Kiểm tra trạng thái đơn trước khi tạo lại.");
        db.update("UPDATE payment_orders SET order_url=? WHERE id=?",url,id);
        return view(get(id));
    }

    public List<Map<String,Object>> list(Identity user) {
        reconcileCredits();
        return db.queryForList("SELECT * FROM payment_orders WHERE account_id=? ORDER BY (payment_status='PAID' AND credit_status<>'CREDITED') DESC,created_at DESC LIMIT 30",user.accountId())
                .stream().map(this::view).toList();
    }

    public List<Map<String,Object>> adminList() {
        reconcileCredits();
        return db.queryForList("SELECT * FROM payment_orders ORDER BY (payment_status='PAID' AND credit_status<>'CREDITED') DESC,created_at DESC LIMIT 100").stream().map(row->{
            var value=view(row); value.put("providerTransaction",row.get("provider_transaction")); return value;
        }).toList();
    }

    public void adminRefresh(String id) { queryPending(get(id)); reconcileCredits(); }

    public Map<String,Object> refresh(Identity user,String id) {
        var order=get(id);
        if (!user.accountId().equals(order.get("account_id"))) throw new locker.service.user.UserForbiddenException("Bạn không có quyền xem đơn này.");
        queryPending(order);
        reconcileCredits();
        return view(get(id));
    }

    public void callback(JsonNode body) {
        JsonNode data=gateway.verifyCallback(body);
        String id=data.path("app_trans_id").asText();
        var order=get(id);
        if (!order.get("account_id").toString().equals(data.path("app_user").asText()))
            throw new IllegalArgumentException("Sai người thanh toán.");
        paid(id,data.path("amount").asLong(-1),data.path("zp_trans_id").asText());
    }

    public Map<String,Object> pending(SmartCardService.Ctx ctx,String cardId,Object pin) {
        if (!card.ensureCard(ctx).equals(cardId)) throw new IllegalArgumentException("Hãy quét lại đúng thẻ.");
        card.verifyPin(ctx,pin);
        try { return pendingForCard(cardId); }
        finally { card.logout(ctx); }
    }

    private Map<String,Object> pendingForCard(String cardId) {
        reconcileCredits();
        var orders=db.queryForList("SELECT * FROM payment_orders WHERE card_id=? AND payment_status='PAID' AND credit_status<>'CREDITED' ORDER BY created_at LIMIT 30",cardId);
        return Map.of("orders",orders.stream().map(this::view).toList());
    }

    public Map<String,Object> claim(SmartCardService.Ctx ctx,String id,String expectedCard,Object pin) {
        synchronized (card) {
            String connected=card.ensureCard(ctx);
            var order=get(id);
            if (!connected.equals(expectedCard) || !connected.equals(order.get("card_id")))
                throw new IllegalArgumentException("Hãy đặt đúng thẻ nhận tiền vào đầu đọc.");
            var account=archive.getCard(connected);
            var binding=db.queryForList("SELECT id FROM user_accounts WHERE id=? AND profile_code=? AND enabled=TRUE",order.get("account_id"),account.getProfileCode());
            if (binding.isEmpty()) throw new IllegalArgumentException("Chủ thẻ không còn khớp đơn thanh toán; liên hệ quản trị viên.");
            requireActive(connected);
            card.verifyPin(ctx,pin); // Wrong PIN must not consume the claim.
            if (db.update("UPDATE payment_orders SET credit_status='PROCESSING' WHERE id=? AND payment_status='PAID' AND credit_status='WAITING'",id)!=1)
                throw new IllegalArgumentException("Đơn chưa thanh toán, đã nhận hoặc đang cần đối soát. Không nạp lại.");
            try {
                Map<String,Object> result=card.topupFromPayment(ctx,order.get("amount"),pin,"ZALOPAY:"+id);
                db.update("UPDATE payment_orders SET credit_status='CREDITED',credited_at=CURRENT_TIMESTAMP WHERE id=?",id);
                return result;
            } catch (RuntimeException e) {
                // Fail closed even if the process stopped between reserving the order and writing the chip.
                db.update("UPDATE payment_orders SET credit_status='REVIEW' WHERE id=? AND credit_status='PROCESSING'",id);
                throw e;
            } finally { try { card.logout(ctx); } catch (RuntimeException ignored) { } }
        }
    }

    @Scheduled(fixedDelay=60000,initialDelay=60000)
    public void poll() {
        if (!gateway.configured()) return;
        // Include one final query after the 15-minute payment window; never infer failure from time alone.
        var rows=db.queryForList("SELECT * FROM payment_orders WHERE payment_status='PENDING' AND (checked_at IS NULL OR checked_at<created_at+INTERVAL '16 minutes') ORDER BY created_at LIMIT 10");
        for (var order:rows) { try { queryPending(order); } catch (RuntimeException ignored) { /* Retained for the next poll/user query. */ } }
        reconcileCredits();
    }

    private void queryPending(Map<String,Object> order) {
        if (!"PENDING".equals(order.get("payment_status"))) return;
        String id=(String)order.get("id");
        // Atomic throttle also prevents rapid user refreshes from flooding the provider.
        if (db.update("UPDATE payment_orders SET checked_at=CURRENT_TIMESTAMP WHERE id=? AND (checked_at IS NULL OR checked_at<CURRENT_TIMESTAMP-INTERVAL '30 seconds')",id)==0) return;
        JsonNode result;
        try { result=gateway.query(id); }
        catch (RuntimeException e) {
            db.update("UPDATE payment_orders SET checked_at=NULL WHERE id=?",id);
            throw e;
        }
        if (result.path("return_code").asInt()==1)
            paid(id,result.path("amount").asLong(-1),result.path("zp_trans_id").asText());
        else if (result.path("return_code").asInt()==2 && result.path("sub_return_code").asInt()==-54)
            db.update("UPDATE payment_orders SET payment_status='FAILED' WHERE id=? AND payment_status='PENDING'",id);
        // Other query failures may be request/configuration errors: do not infer a failed payment.
    }

    private void paid(String id,long amount,String transaction) {
        var order=get(id);
        if (((Number)order.get("amount")).longValue()!=amount || !transaction.matches("[1-9][0-9]{0,31}"))
            throw new IllegalArgumentException("Số tiền hoặc mã thanh toán không khớp.");
        Object previous=order.get("provider_transaction");
        if (previous!=null && !previous.equals(transaction)) throw new IllegalArgumentException("Đơn đã gắn với giao dịch khác.");
        db.update("UPDATE payment_orders SET payment_status='PAID',provider_transaction=?,paid_at=COALESCE(paid_at,CURRENT_TIMESTAMP) WHERE id=? AND (provider_transaction IS NULL OR provider_transaction=?)",transaction,id,transaction);
    }

    private void requireActive(String id) {
        var c=archive.requireIssued(id);
        if (!"ACTIVE".equals(c.getLifecycleStatus())) throw new IllegalArgumentException("Thẻ phải đang hoạt động để nạp tiền.");
    }

    private Map<String,Object> get(String id) {
        return db.queryForList("SELECT * FROM payment_orders WHERE id=?",id).stream().findFirst()
                .orElseThrow(()->new IllegalArgumentException("Không tìm thấy đơn nạp tiền."));
    }

    private void reconcileCredits() {
        // Existing card journal resolves an interrupted APDU on reconnection. Only its confirmed success releases the claim.
        db.update("UPDATE payment_orders p SET credit_status='CREDITED',credited_at=COALESCE(p.credited_at,CURRENT_TIMESTAMP) FROM card_operations o WHERE o.details='ZALOPAY:'||p.id AND o.card_id=p.card_id AND o.amount=p.amount AND o.operation_type='TOPUP' AND o.status='SUCCEEDED' AND p.credit_status IN ('PROCESSING','REVIEW')");
    }

    private Map<String,Object> view(Map<String,Object> row) {
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("id",row.get("id")); out.put("cardId",row.get("card_id")); out.put("amount",row.get("amount"));
        out.put("paymentStatus",row.get("payment_status")); out.put("creditStatus",row.get("credit_status"));
        out.put("orderUrl",row.get("order_url")); out.put("createdAt",((java.sql.Timestamp)row.get("created_at")).toInstant().toString());
        return out;
    }

    static long amount(Object raw) {
        String text=Objects.toString(raw,"");
        if (!text.matches("[0-9]{1,7}")) throw new IllegalArgumentException("Số tiền phải là số nguyên từ 1.000 đến 5.000.000đ.");
        long value=Long.parseLong(text);
        if (value<1000 || value>5000000) throw new IllegalArgumentException("Số tiền phải từ 1.000 đến 5.000.000đ.");
        return value;
    }

    static boolean safePaymentUrl(String value) {
        try {
            var uri=java.net.URI.create(value);
            String host=uri.getHost();
            return "https".equals(uri.getScheme()) && uri.getUserInfo()==null && host!=null
                    && (host.equals("zalopay.vn") || host.endsWith(".zalopay.vn"));
        } catch (IllegalArgumentException e) { return false; }
    }
}
