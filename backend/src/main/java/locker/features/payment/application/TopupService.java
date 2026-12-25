package locker.features.payment.application;

import static locker.features.payment.domain.PaymentRules.*;

import com.fasterxml.jackson.databind.JsonNode;

import locker.features.card.application.CardArchiveService;
import locker.features.card.application.CardContext;
import locker.features.card.application.CardLifecycleService;
import locker.features.card.application.SmartCardService;
import locker.features.payment.infrastructure.ZaloPayGateway;
import locker.features.user.application.UserAccountService.Identity;
import locker.features.user.domain.UserForbiddenException;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class TopupService {
    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter ORDER_DATE = DateTimeFormatter.ofPattern("yyMMdd");
    private static final Pattern TRANSACTION_ID = Pattern.compile("[1-9][0-9]{0,31}");
    private static final String RECONCILE_CREDITS =
            """
            UPDATE payment_orders p
            SET credit_status='CREDITED', credited_at=COALESCE(p.credited_at,CURRENT_TIMESTAMP)
            FROM card_operations o
            WHERE o.details='ZALOPAY:'||p.id AND o.card_id=p.card_id AND o.amount=p.amount
              AND o.operation_type='TOPUP' AND o.status='SUCCEEDED'
              AND p.credit_status IN ('PROCESSING','REVIEW')
            """;
    private final JdbcTemplate db;
    private final ZaloPayGateway gateway;
    private final CardLifecycleService owners;
    private final CardArchiveService archive;
    private final SmartCardService card;

    public TopupService(
            JdbcTemplate db,
            ZaloPayGateway gateway,
            CardLifecycleService owners,
            CardArchiveService archive,
            SmartCardService card) {
        this.db = db;
        this.gateway = gateway;
        this.owners = owners;
        this.archive = archive;
        this.card = card;
    }

    public Map<String, Object> create(
            Identity user, String cardId, Object rawAmount, UUID requestKey) {
        gateway.requireConfigured();
        long amount = amount(rawAmount);
        owners.requireOwner(cardId, user.profileCode());
        requireActive(cardId);
        String id =
                LocalDate.now(VIETNAM_ZONE).format(ORDER_DATE)
                        + "_"
                        + UUID.randomUUID().toString().replace("-", "");
        int inserted =
                db.update(
                        "INSERT INTO payment_orders(id,account_id,card_id,request_key,amount)"
                                + " VALUES (?,?,?,?,?) ON CONFLICT(account_id,request_key) DO NOTHING",
                        id,
                        user.accountId(),
                        cardId,
                        requestKey,
                        amount);
        var order =
                db.queryForMap(
                        "SELECT * FROM payment_orders WHERE account_id=? AND request_key=?",
                        user.accountId(),
                        requestKey);
        if (!cardId.equals(order.get("card_id"))
                || amount != ((Number) order.get("amount")).longValue())
            throw new IllegalArgumentException("Mã yêu cầu đã dùng cho một giao dịch khác.");
        if (inserted == 0) return view(order);
        // Lưu đơn trước khi gọi cổng; thử lại sau timeout phải dùng đúng đơn cũ.
        JsonNode result = gateway.create(id, user.accountId().toString(), amount);
        if (result.path("return_code").asInt() != 1) {
            db.update(
                    "UPDATE payment_orders SET payment_status='FAILED' WHERE id=? AND"
                            + " payment_status='PENDING'",
                    id);
            throw new IllegalArgumentException(
                    "ZaloPay chưa chấp nhận đơn. Hãy kiểm tra lại cấu hình hoặc thử đơn mới.");
        }
        String url = result.path("order_url").asText("");
        if (!safePaymentUrl(url))
            throw new IllegalStateException(
                    "Không nhận được địa chỉ thanh toán hợp lệ. Kiểm tra trạng thái đơn trước khi"
                            + " tạo lại.");
        db.update("UPDATE payment_orders SET order_url=? WHERE id=?", url, id);
        return view(get(id));
    }

    public List<Map<String, Object>> list(Identity user) {
        db.update(RECONCILE_CREDITS + " AND p.account_id=?", user.accountId());
        return db
                .queryForList(
                        "SELECT * FROM payment_orders WHERE account_id=? ORDER BY"
                                + " (payment_status='PAID' AND credit_status<>'CREDITED')"
                                + " DESC,created_at DESC LIMIT 30",
                        user.accountId())
                .stream()
                .map(this::view)
                .toList();
    }

    public List<Map<String, Object>> adminList() {
        reconcileCredits();
        return db
                .queryForList(
                        "SELECT * FROM payment_orders ORDER BY (payment_status='PAID' AND"
                                + " credit_status<>'CREDITED') DESC,created_at DESC LIMIT 100")
                .stream()
                .map(
                        row -> {
                            var value = view(row);
                            value.put("providerTransaction", row.get("provider_transaction"));
                            return value;
                        })
                .toList();
    }

    public void adminRefresh(String id) {
        queryPending(get(id));
        db.update(RECONCILE_CREDITS + " AND p.id=?", id);
    }

    public Map<String, Object> refresh(Identity user, String id) {
        var order = get(id);
        if (!user.accountId().equals(order.get("account_id")))
            throw new UserForbiddenException("Bạn không có quyền xem đơn này.");
        queryPending(order);
        db.update(RECONCILE_CREDITS + " AND p.id=?", id);
        return view(get(id));
    }

    public void callback(JsonNode body) {
        JsonNode data = gateway.verifyCallback(body);
        String id = data.path("app_trans_id").asText();
        var order = get(id);
        if (!order.get("account_id").toString().equals(data.path("app_user").asText()))
            throw new IllegalArgumentException("Sai người thanh toán.");
        paid(id, data.path("amount").asLong(-1), data.path("zp_trans_id").asText());
    }

    public Map<String, Object> pending(CardContext ctx, String cardId, Object pin) {
        if (!card.ensureCard(ctx).equals(cardId))
            throw new IllegalArgumentException("Hãy quét lại đúng thẻ.");
        card.verifyPin(ctx, pin);
        try {
            return pendingForCard(cardId);
        } finally {
            card.logout(ctx);
        }
    }

    private Map<String, Object> pendingForCard(String cardId) {
        db.update(RECONCILE_CREDITS + " AND p.card_id=?", cardId);
        var orders =
                db.queryForList(
                        "SELECT * FROM payment_orders WHERE card_id=? AND payment_status='PAID' AND"
                                + " credit_status<>'CREDITED' ORDER BY created_at LIMIT 30",
                        cardId);
        return Map.of("orders", orders.stream().map(this::view).toList());
    }

    public Map<String, Object> claim(CardContext ctx, String id, String expectedCard, Object pin) {
        synchronized (card) {
            String connected = card.ensureCard(ctx);
            var order = get(id);
            if (!connected.equals(expectedCard) || !connected.equals(order.get("card_id")))
                throw new IllegalArgumentException("Hãy đặt đúng thẻ nhận tiền vào đầu đọc.");
            var account = archive.getCard(connected);
            var binding =
                    db.queryForList(
                            "SELECT id FROM user_accounts WHERE id=? AND profile_code=? AND"
                                    + " enabled=TRUE",
                            order.get("account_id"),
                            account.getProfileCode());
            if (binding.isEmpty())
                throw new IllegalArgumentException(
                        "Chủ thẻ không còn khớp đơn thanh toán; liên hệ quản trị viên.");
            requireActive(connected);
            // Xác minh PIN trước khi giữ quyền nhận tiền, tránh làm mất lượt vì nhập sai.
            card.verifyPin(ctx, pin);
            try {
                if (db.update(
                                "UPDATE payment_orders SET credit_status='PROCESSING' WHERE id=?"
                                        + " AND payment_status='PAID' AND credit_status='WAITING'",
                                id)
                        != 1)
                    throw new IllegalArgumentException(
                            "Đơn chưa thanh toán, đã nhận hoặc đang cần đối soát. Không nạp lại.");
                return creditCard(ctx, id, order.get("amount"), pin);
            } finally {
                try {
                    card.logout(ctx);
                } catch (RuntimeException ignored) {
                    /* Giữ nguyên kết quả ghi thẻ để đối soát sau khi kết nối lại. */
                }
            }
        }
    }

    private Map<String, Object> creditCard(CardContext ctx, String id, Object amount, Object pin) {
        try {
            var result = card.topupFromPayment(ctx, amount, pin, "ZALOPAY:" + id);
            db.update(
                    "UPDATE payment_orders SET"
                            + " credit_status='CREDITED',credited_at=CURRENT_TIMESTAMP WHERE id=?",
                    id);
            return result;
        } catch (RuntimeException error) {
            // Chưa rõ chip đã ghi hay chưa thì chặn nhận lại, chờ nhật ký xác nhận.
            db.update(
                    "UPDATE payment_orders SET credit_status='REVIEW' WHERE id=? AND"
                            + " credit_status='PROCESSING'",
                    id);
            throw error;
        }
    }

    @Scheduled(fixedDelay = 60000, initialDelay = 60000)
    public void poll() {
        if (!gateway.configured()) return;
        // Ưu tiên đơn chưa kiểm tra/lâu chưa kiểm tra để đơn cũ không chặn hàng đợi.
        // Truy vấn thêm sau cửa sổ 15 phút; không suy đoán thất bại chỉ từ thời gian.
        var rows =
                db.queryForList(
                        """
                        SELECT * FROM payment_orders
                        WHERE payment_status='PENDING'
                          AND (checked_at IS NULL OR checked_at<created_at+INTERVAL '16 minutes')
                          AND (checked_at IS NULL OR checked_at<=CURRENT_TIMESTAMP-INTERVAL '1 minute')
                        ORDER BY checked_at NULLS FIRST,created_at LIMIT 10
                        """);
        for (var order : rows) {
            try {
                queryPending(order);
            } catch (RuntimeException ignored) {
                /* Giữ đơn để lần truy vấn tiếp theo xử lý. */
            }
        }
        reconcileCredits();
    }

    private void queryPending(Map<String, Object> order) {
        if (!"PENDING".equals(order.get("payment_status"))) return;
        String id = (String) order.get("id");
        // Giữ lượt truy vấn bằng SQL để nhiều yêu cầu làm mới không gọi cổng đồng thời.
        if (db.update(
                        "UPDATE payment_orders SET checked_at=CURRENT_TIMESTAMP WHERE id=? AND"
                                + " (checked_at IS NULL OR checked_at<CURRENT_TIMESTAMP-INTERVAL '30"
                                + " seconds')",
                        id)
                == 0) return;
        JsonNode result;
        try {
            result = gateway.query(id);
        } catch (RuntimeException e) {
            db.update("UPDATE payment_orders SET checked_at=NULL WHERE id=?", id);
            throw e;
        }
        if (result.path("return_code").asInt() == 1)
            paid(id, result.path("amount").asLong(-1), result.path("zp_trans_id").asText());
        else if (result.path("return_code").asInt() == 2
                && result.path("sub_return_code").asInt() == -54)
            db.update(
                    "UPDATE payment_orders SET payment_status='FAILED' WHERE id=? AND"
                            + " payment_status='PENDING'",
                    id);
        // Lỗi cấu hình/yêu cầu không chứng minh giao dịch thanh toán đã thất bại.
    }

    private void paid(String id, long amount, String transaction) {
        var order = get(id);
        if (((Number) order.get("amount")).longValue() != amount
                || !TRANSACTION_ID.matcher(transaction).matches())
            throw new IllegalArgumentException("Số tiền hoặc mã thanh toán không khớp.");
        Object previous = order.get("provider_transaction");
        if (previous != null && !previous.equals(transaction))
            throw new IllegalArgumentException("Đơn đã gắn với giao dịch khác.");
        db.update(
                "UPDATE payment_orders SET"
                        + " payment_status='PAID',provider_transaction=?,paid_at=COALESCE(paid_at,CURRENT_TIMESTAMP)"
                        + " WHERE id=? AND (provider_transaction IS NULL OR provider_transaction=?)",
                transaction,
                id,
                transaction);
    }

    private void requireActive(String id) {
        var c = archive.requireIssued(id);
        if (!"ACTIVE".equals(c.getLifecycleStatus()))
            throw new IllegalArgumentException("Thẻ phải đang hoạt động để nạp tiền.");
    }

    private Map<String, Object> get(String id) {
        return db.queryForList("SELECT * FROM payment_orders WHERE id=?", id).stream()
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn nạp tiền."));
    }

    private void reconcileCredits() {
        // Chỉ nhật ký ghi chip thành công mới đủ căn cứ kết thúc khoản chờ đối soát.
        db.update(RECONCILE_CREDITS);
    }

    private Map<String, Object> view(Map<String, Object> row) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", row.get("id"));
        out.put("cardId", row.get("card_id"));
        out.put("amount", row.get("amount"));
        out.put("paymentStatus", row.get("payment_status"));
        out.put("creditStatus", row.get("credit_status"));
        out.put("orderUrl", row.get("order_url"));
        out.put("createdAt", ((java.sql.Timestamp) row.get("created_at")).toInstant().toString());
        return out;
    }
}
