package locker.service.card;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import javax.smartcardio.Card;
import javax.smartcardio.CardChannel;
import javax.smartcardio.CardTerminal;
import javax.smartcardio.CommandAPDU;
import javax.smartcardio.ResponseAPDU;
import javax.smartcardio.TerminalFactory;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Giao tiếp APDU với thẻ qua PC/SC (javax.smartcardio): đầu đọc ảo của JCIDE hoặc đầu đọc thật. */
@Service
public class SmartCardService {

    /* ---------- kiểu dữ liệu phụ ---------- */
    public record ApduLog(String label, String cmd, String rsp, String sw) {
    }

    public static class Ctx {
        public final List<ApduLog> log = new ArrayList<>();
    }

    public static class CardException extends RuntimeException {
        public final int status;

        public final String sw;
        public final Integer tries;

        public CardException(String msg, int status, String sw, Integer tries) {
            super(msg);
            this.status = status;
            this.sw = sw;
            this.tries = tries;
        }
    }

    // Trả về bytes response từ applet
    private record Resp(byte[] data, int sw) {
    }

    /* ---------- hằng số ---------- */
    private static final String[] KEYS = { "maND", "hoten", "ngaysinh", "quequan" };
    private static final int[] MAX = { 16, 64, 10, 64 };
    private static final int PHOTO_CHUNK = 128;
    private static final int PHOTO_MAX = 4096;
    private static final int INS_CARD_REVISION = 0x07;
    private static final Map<Integer, String> SW_MSG = Map.of(
            0x6983, "Thẻ đã bị khóa do nhập sai PIN hoặc mã kích hoạt quá số lần cho phép.",
            0x6982, "Chưa xác thực PIN.",
            0x6901, "Số dư không đủ để thanh toán.",
            0x6984, "Dữ liệu mật mã hoặc chữ ký trên thẻ không hợp lệ; chưa chấp nhận thao tác.",
            0x6985, "Applet chưa được cấp phát / kích hoạt hoặc không đúng trạng thái thao tác.",
            0x6700, "Độ dài dữ liệu không hợp lệ.",
            0x6A80, "Dữ liệu không hợp lệ (độ dài PIN 4–8, hoặc số dư bị tràn).",
            0x6A86, "Tham số P1/P2 không hợp lệ.",
            0x6D00, "Applet không hỗ trợ lệnh này (applet cũ? hãy nạp bản applet mới trong jcide-applet).",
            0x6E00, "Sai CLA: kiểm tra locker.pcsc.cla khớp CLA trong applet.");

    private final String aidHex;
    private final String readerHint;
    private final String protocol;
    private final int cla;
    private final CardArchiveService archive;
    private Card card;
    private CardChannel channel;
    private String readerName;
    private String cardId;
    private long cardRevision;
    private int firmware;
    private final java.security.SecureRandom nonceSource=new java.security.SecureRandom();

    public SmartCardService(@Value("${locker.pcsc.aid:F001020304050600}") String aidHex,
            @Value("${locker.pcsc.reader-name:}") String readerHint,
            @Value("${locker.pcsc.protocol:T=0}") String protocol,
            @Value("${locker.pcsc.cla:80}") String claHex,
            @Value("${locker.pcsc.library:}") String library,
            CardArchiveService archive) {
        if (!library.isBlank()) {
            System.setProperty("sun.security.smartcardio.library", library.trim());
        }
        this.aidHex = aidHex.replace(" ", "");
        this.readerHint = readerHint.trim();
        this.protocol = protocol.trim();
        this.cla = Integer.parseInt(claHex.trim(), 16);
        this.archive = archive;
    }

    /* ---------- đầu đọc PC/SC & vòng đời kết nối ---------- */
    public synchronized boolean isConnected() {
        return channel != null;
    }

    protected List<CardTerminal> terminals() throws javax.smartcardio.CardException {
        return TerminalFactory.getDefault().terminals().list();
    }

    /** Liệt kê đầu đọc mà hệ điều hành thấy (đầu đọc thật hoặc đầu đọc ảo của JCIDE). */
    public synchronized Map<String, Object> readers() {
        List<Map<String, Object>> out = new ArrayList<>();
        String err = null;
        try {
            for (CardTerminal t : terminals()) {
                out.add(m("name", t.getName(), "cardPresent", t.isCardPresent()));
            }
        } catch (Throwable e) {
            if (!isNoReaders(e)) {
                err = pcscMessage(e);
            }
        }
        return m("readers", out, "readerError", err, "current", readerName);
    }

    /** "Quẹt thẻ": connect("T=0") rồi gửi 00 A4 04 00 Lc AID để chọn applet, giống SmartCardWord.connectCard(). */
    public synchronized Map<String, Object> connect(Ctx ctx, String reader) {
        return connectInternal(ctx, reader, false);
    }

    private Map<String, Object> connectInternal(Ctx ctx, String reader, boolean provisioning) {
        dropConnection();
        try {
            List<CardTerminal> terminals = terminals();
            if (terminals.isEmpty()) {
                throw new CardException(
                        pcscMessage(new RuntimeException("No card terminals")),
                        409,
                        null,
                        null);
            }
            String want = (reader != null && !reader.isBlank()) ? reader : readerHint;
            StringBuilder seen = new StringBuilder();
            for (CardTerminal x : terminals) {
                seen.append(seen.length() > 0 ? "; " : "")
                        .append(x.getName())
                        .append(x.isCardPresent() ? " (có thẻ)" : " (chưa có thẻ)");
            }
            String jcideTip = " Nếu dùng JCIDE: ngắt kết nối Debug Shell/simulator của IDE (CB port) rồi thử lại.";
            CardTerminal t = null;
            if (!want.isBlank()) {
                for (CardTerminal x : terminals) {
                    if (x.getName().toLowerCase().contains(want.toLowerCase())) {
                        t = x;
                        break;
                    }
                }
                if (t == null) {
                    throw new CardException(
                            "Không có đầu đọc nào có tên chứa \"" + want + "\". Đầu đọc thấy: " + seen,
                            409,
                            null,
                            null);
                }
            } else { // không chỉ định: chọn đầu đọc đầu tiên ĐANG CÓ THẺ
                for (CardTerminal x : terminals) {
                    if (x.isCardPresent()) {
                        t = x;
                        break;
                    }
                }
                if (t == null) {
                    throw new CardException(
                            "Không đầu đọc nào đang có thẻ. Đầu đọc thấy: " + seen + "." + jcideTip,
                            409,
                            null,
                            null);
                }
            }
            if (!t.isCardPresent()) {
                throw new CardException(
                        "Đầu đọc \"" + t.getName() + "\" chưa có thẻ." + jcideTip,
                        409,
                        null,
                        null);
            }

            Card c = t.connect(protocol);
            CardChannel ch = c.getBasicChannel();
            byte[] aid = fromHex(aidHex);
            byte[] sel = new byte[5 + aid.length]; // 00 A4 04 00 Lc AID
            sel[1] = (byte) 0xA4;
            sel[2] = 0x04;
            sel[3] = 0x00;
            sel[4] = (byte) aid.length;
            System.arraycopy(aid, 0, sel, 5, aid.length);
            ResponseAPDU r = ch.transmit(new CommandAPDU(sel));
            String sw = String.format("%04X", r.getSW());
            ctx.log.add(new ApduLog("Chọn applet", hex(sel), hex(r.getBytes()), sw));
            if (r.getSW() != 0x9000) {
                c.disconnect(false);
                String msg = r.getSW() == 0x6400
                        ? "Thẻ đã bị vô hiệu hóa (6400)."
                        : r.getSW() == 0x6A82
                                ? "Không tìm thấy applet có AID " + aidHex
                                        + " (6A82). Hãy chạy/nạp applet và kiểm tra AID."
                                : "Không chọn được applet (SW=" + sw + ").";
                throw new CardException(msg, 409, sw, null);
            }
            card = c;
            channel = ch;
            readerName = t.getName();
            requireCryptoReady(ctx);
            cardId = readCardId(ctx);
            if (!provisioning) { archive.requireIssued(cardId); reconcileLifecycle(ctx); }
            cardRevision = readCardRevision(ctx);
            try {byte[] version=apdu(ctx,"Phiên bản giao thức",0x0D,0,0,null,2);firmware=version.length==2?version[0]&255:0;}
            catch(CardException e) {if(!"6D00".equals(e.sw))throw e;firmware=0;}
            if(!provisioning && firmware>=4) authenticateCard(ctx,0,null);
            if (!provisioning) archive.seen(cardId, cardRevision);
            Map<String, Object> logoutResult = logout(ctx);
            return m(
                    "connected",
                    true,
                    "card",
                    cardInfo(),
                    "reader",
                    readerName,
                    "pin",
                    logoutResult.get("pin"));
        } catch (CardException e) {
            dropConnection();
            throw e;
        } catch (DataAccessException e) {
            dropConnection();
            throw e;
        } catch (Throwable e) {
            dropConnection();
            throw new CardException(pcscMessage(e), 409, null, null);
        }
    }

    /** Dùng cho kiosk: đảm bảo có thẻ trong đầu đọc, tự kết nối lại nếu mất kết nối. Trả mã thẻ. */
    public synchronized String ensureCard(Ctx ctx) {
        if (channel != null) {
            try {
                String currentId = readCardId(ctx);
                if (!currentId.equals(cardId)) {
                    cardId = currentId;
                    cardRevision = readCardRevision(ctx);
                    archive.requireIssued(cardId);
                    archive.seen(cardId, cardRevision);
                }
                archive.requireIssued(currentId);
                reconcileLifecycle(ctx);
                return currentId;
            } catch (CardException e) {
                // mất kết nối -> kết nối lại
            }
        }
        connect(ctx, null);
        return cardId;
    }

    /** card.disconnect(false) như SmartCardWord.disconnect(). */
    public synchronized Map<String, Object> disconnect() {
        dropConnection();
        return m("connected", false);
    }

    private void dropConnection() {
        try {
            if (card != null) {
                if(channel!=null) { try { channel.transmit(new CommandAPDU(cla,0x05,0,0)); } catch(Exception ignored) {} }
                card.disconnect(false);
            }
        } catch (Exception ignored) {
        }
        card = null;
        channel = null;
        readerName = null;
        cardId = null;
        cardRevision = 0;
        firmware=0;
    }

    public synchronized Map<String, Object> status(Ctx ctx) {
        if (channel == null) {
            return m("connected", false);
        }
        try {
            ensureCard(ctx);
            return m("connected", true, "card", cardInfo(), "reader", readerName, "pin", pinState(ctx));
        } catch (CardException e) {
            if (channel == null) {
                return m("connected", false, "note", e.getMessage());
            }
            throw e;
        }
    }

    private Map<String, Object> cardInfo() {
        return m(
                "id",
                cardId,
                "label",
                cardId.substring(0, Math.min(8, cardId.length())));
    }

    private String readCardId(Ctx ctx) {
        String raw=hex(apdu(ctx,"Đọc mã thẻ",0x06,0,0,null,8)).replace(" ","");
        String resolved=archive.resolveCardId(raw);
        return resolved==null?raw:resolved;
    }

    private void reconcileLifecycle(Ctx ctx) {
        byte[] state=apdu(ctx,"Trạng thái applet",0x09,0,0,null,2);
        if(state.length==2 && state[0]==3) throw new CardException("Applet đang bị khóa quản trị.",403,"6985",null);
        if(state.length==2 && state[0]==4) throw new CardException("Applet đã bị thu hồi.",403,"6985",null);
        if (state.length!=2 || state[1]!=1 || (state[0]!=1 && state[0]!=2))
            throw new CardException("Mã thẻ đã có nhưng applet chưa khóa định danh / hoàn tất cấp phát. Mở Chẩn đoán đầu đọc và Tiếp tục cấp thẻ; nếu applet cũ, cần nạp CAP mới trong JCIDE.",403,"6985",null);
        if (state[0]==2) archive.observeActive(cardId);
    }

    private long readCardRevision(Ctx ctx) {
        return Integer.toUnsignedLong(ByteBuffer.wrap(apdu(
                ctx,
                "Đọc phiên bản dữ liệu thẻ",
                INS_CARD_REVISION,
                0,
                0,
                null,
                4)).getInt());
    }

    private static boolean isNoReaders(Throwable e) {
        String t = chainText(e).toLowerCase();
        return t.contains("no_readers") || t.contains("no card terminals") || t.contains("no terminals");
    }

    private static String pcscMessage(Throwable e) {
        if (isNoReaders(e)) {
            return "Không thấy đầu đọc PC/SC nào. Hãy bật JCIDE (chạy JCVM, tick Enable PCSC Interface) hoặc cắm đầu đọc.";
        }
        String t = chainText(e);
        if (t.contains("NO_SERVICE")
                || t.contains("SERVICE_STOPPED")
                || t.contains("NoSuchAlgorithm")
                || t.contains("libpcsclite")) {
            return "Dịch vụ PC/SC chưa chạy hoặc Java không tìm thấy thư viện PC/SC (" + t
                    + "). Windows: bật dịch vụ Smart Card. Linux: cài pcscd và đặt locker.pcsc.library.";
        }
        return "Lỗi PC/SC: " + t;
    }

    private static String chainText(Throwable e) {
        StringBuilder sb = new StringBuilder();
        for (Throwable x = e; x != null; x = x.getCause()) {
            if (sb.length() > 0) {
                sb.append(" <- ");
            }
            sb.append(x.getClass().getSimpleName());
            if (x.getMessage() != null) {
                sb.append(": ").append(x.getMessage());
            }
        }
        return sb.toString();
    }

    /* ---------- PIN ---------- */
    public synchronized Map<String, Object> createPin(Ctx ctx, Object pin, Object otp) {
        String activationCode = String.valueOf(otp == null ? "" : otp);
        if (!activationCode.matches("[0-9]{6}")) throw bad("Mã kích hoạt phải gồm 6 chữ số.");
        byte[] personalPin = pinBytes(pin, "PIN");
        byte[] payload = new byte[6 + personalPin.length];
        System.arraycopy(activationCode.getBytes(StandardCharsets.US_ASCII), 0, payload, 0, 6);
        System.arraycopy(personalPin, 0, payload, 6, personalPin.length);
        if(firmware>=4)authenticateCard(ctx,0,null);
        mutate(ctx, "Kích hoạt và tạo PIN", 0x01, 0, 0, payload,
                "PIN_CREATE", null, null, null, "PIN được tạo trên applet");
        archive.activated(cardId);
        return m("pin", pinState(ctx));
    }

    public synchronized Map<String, Object> verifyPin(Ctx ctx, Object pin) {
        byte[] data=pinBytes(pin,"PIN");
        if(firmware>=4)authenticateCard(ctx,0,null);
        apdu(ctx, "Xác thực PIN", 0x02, 0, 0, data, null);
        return m("pin", pinState(ctx));
    }

    public synchronized Map<String, Object> changePin(Ctx ctx, Object oldPin, Object newPin) {
        byte[] o = pinBytes(oldPin, "PIN cũ"), n = pinBytes(newPin, "PIN mới");
        if (Arrays.equals(o, n)) throw bad("PIN mới phải khác PIN hiện tại.");
        byte[] d = new byte[1 + o.length + n.length];
        d[0] = (byte) o.length;
        System.arraycopy(o, 0, d, 1, o.length);
        System.arraycopy(n, 0, d, 1 + o.length, n.length);
        if(firmware>=4)authenticateCard(ctx,0,null);
        mutate(ctx, "Đổi PIN", 0x03, 0, 0, d,
                "PIN_CHANGE", null, null, null, "PIN được đổi");
        return m("pin", pinState(ctx));
    }

    public synchronized Map<String, Object> logout(Ctx ctx) {
        apdu(ctx, "Đăng xuất (hủy xác thực)", 0x05, 0, 0, null, null);
        return m("pin", pinState(ctx));
    }

    public synchronized Map<String, Object> pin(Ctx ctx) {
        return m("pin", pinState(ctx));
    }

    private Map<String, Object> pinState(Ctx ctx) {
        byte[] d = apdu(ctx, "Trạng thái PIN", 0x04, 0, 0, null, 4);
        if (d.length < 3) {
            throw new CardException(
                    "Applet trả trạng thái PIN không hợp lệ (" + d.length + " byte).",
                    502,
                    null,
                    null);
        }
        int tries=d[0]&0xFF;
        if(tries>3) throw bad("Applet trả bộ đếm PIN không hợp lệ.");
        archive.observePinState(cardId,tries,d[1]==1);
        return m(
                "tries",
                d[0] & 0xFF,
                "created",
                d[1] == 1,
                "validated",
                d[2] == 1,
                "txAuthorized", d.length >= 4 ? d[3] == 1 : null,
                "checkedAt", java.time.Instant.now());
    }

    /* ---------- Hồ sơ ---------- */
    public synchronized Map<String, Object> readProfile(Ctx ctx) {
        Map<String, Object> p = new LinkedHashMap<>();
        for (int i = 0; i < KEYS.length; i++) {
            byte[] d = apdu(ctx, "Đọc " + KEYS[i], 0x11, i + 1, 0, null, 0);
            p.put(KEYS[i], new String(d, StandardCharsets.UTF_8));
        }
        int chunk=firmware>=4?PHOTO_CHUNK:100;
        ByteArrayOutputStream photo = new ByteArrayOutputStream();
        for (int off = 0; off < PHOTO_MAX; off += chunk) {
            byte[] d = apdu(
                    ctx,
                    "Đọc ảnh @" + off,
                    0x13,
                    off >> 8,
                    off & 0xFF,
                    null,
                    chunk);
            if (d.length == 0) {
                break;
            }
            photo.write(d, 0, d.length);
            if (d.length < chunk) {
                break;
            }
        }
        p.put("anh", Base64.getEncoder().encodeToString(photo.toByteArray()));
        p.putAll(readExtended(ctx));
        archive.syncProfile(cardId, p, cardRevision);
        archive.extended(cardId,p);
        return m("profile", p);
    }

    public synchronized Map<String, Object> writeProfile(Ctx ctx, Map<String, Object> body) {
        return updateExtended(ctx, body);
    }

    /* ---------- Ví ---------- */
    public synchronized Map<String, Object> balance(Ctx ctx) {
        return m("balance", readBalance(ctx));
    }

    public synchronized Map<String, Object> syncArchive(Ctx ctx, Object pin) {
        if (cardId == null) {
            throw new CardException("Chưa có thẻ được kết nối.", 409, null, null);
        }
        verifyPin(ctx, pin);
        try {
            Map<String, Object> profile = readProfile(ctx);
            long balance = readBalance(ctx);
            return m(
                    "cardId",
                    cardId,
                    "cardRevision",
                    cardRevision,
                    "profile", profile.get("profile"), "balance", balance);
        } finally {
            logout(ctx);
        }
    }

    public synchronized Map<String, Object> topup(Ctx ctx, Object amount, Object pin) {
        return topupFromPayment(ctx, amount, pin, null);
    }

    /** Payment reference is persisted with the existing card journal before any money APDU is sent. */
    public synchronized Map<String, Object> topupFromPayment(Ctx ctx, Object amount, Object pin, String reference) {
        byte[] amountData = amountBytes(amount);
        verifyPin(ctx, pin);
        long amountValue = Integer.toUnsignedLong(ByteBuffer.wrap(amountData).getInt());
        long beforeBalance = readBalance(ctx);
        long expectedBalance = Math.addExact(beforeBalance, amountValue);
        mutate(ctx, "Nạp tiền", 0x20, 0, 0, amountData,
                "TOPUP", amountValue, beforeBalance, expectedBalance, reference);
        return m("balance", readBalance(ctx));
    }

    public synchronized Map<String, Object> pay(Ctx ctx, Object amount) {
        return charge(ctx, amount, "PAYMENT", "Thanh toán", null);
    }

    public synchronized Map<String, Object> payForRentalStart(Ctx ctx, Object amount, Long rentalId) {
        return charge(ctx, amount, "RENTAL_START", "Gửi đồ", rentalId);
    }

    public synchronized Map<String, Object> payForRentalEnd(Ctx ctx, Object amount, Long rentalId) {
        return charge(ctx, amount, "RENTAL_END", "Lấy đồ", rentalId);
    }

    private Map<String, Object> charge(Ctx ctx, Object amount, String operationType,
            String details, Long rentalId) {
        return charge(ctx, amountBytes(amount), operationType, details, rentalId);
    }

    private Map<String, Object> charge(Ctx ctx, byte[] amountData, String operationType,
            String details, Long rentalId) {
        long amountValue = Integer.toUnsignedLong(ByteBuffer.wrap(amountData).getInt());
        long beforeBalance = readBalance(ctx);
        long expectedBalance = beforeBalance - amountValue;
        mutate(ctx, "Thanh toán phí tủ", 0x21, 0, 0, amountData,
                operationType, amountValue, beforeBalance, expectedBalance, details, rentalId);
        return m("balance", readBalance(ctx));
    }

    public synchronized Map<String, Object> pay(Ctx ctx, Object amount, Object pin) {
        byte[] amountData = amountBytes(amount);
        verifyPin(ctx, pin);
        return charge(ctx, amountData, "PAYMENT", "Thanh toán", null);
    }

    private long readBalance(Ctx ctx) {
        byte[] d = apdu(ctx, "Xem số dư", 0x22, 0, 0, null, 4);
        long balance = Integer.toUnsignedLong(ByteBuffer.wrap(d).getInt());
        archive.syncBalance(cardId, balance, cardRevision);
        return balance;
    }

    private byte[] mutate(Ctx ctx, String label, int ins, int p1, int p2, byte[] data,
            String type, Long amount, Long beforeBalance, Long expectedBalance,
            String details) {
        return mutate(ctx, label, ins, p1, p2, data, type, amount, beforeBalance,
                expectedBalance, details, null);
    }

    private byte[] mutate(Ctx ctx, String label, int ins, int p1, int p2, byte[] data,
            String type, Long amount, Long beforeBalance, Long expectedBalance,
            String details, Long rentalId) {
        if(ins==0x20 || ins==0x21) authenticateCard(ctx,ins,data);
        UUID operation = archive.beginOperation(cardId, type, amount,
                beforeBalance, cardRevision, details, rentalId);
        byte[] response;
        try {
            response = apdu(ctx, label, ins, p1, p2, data, null);
        } catch (CardException e) {
            if (e.sw == null) {
                archive.markOperationUnknown(operation, "CARD_CONNECTION_LOST");
            } else {
                archive.failOperation(operation, e.sw);
            }
            throw e;
        }

        long nextRevision = readCardRevision(ctx);
        long expectedRevision = (cardRevision + 1L) & 0xFFFFFFFFL;
        if (nextRevision != expectedRevision) {
            cardRevision = nextRevision;
            archive.markOperationUnknown(operation, "REVISION_MISMATCH");
            throw new IllegalStateException(
                    "Phiên bản thẻ không tăng như mong đợi; thao tác cần được đối soát.");
        }
        cardRevision = nextRevision;
        archive.completeOperation(operation, expectedBalance, cardRevision);
        return response;
    }

    /* ---------- APDU ---------- */
    /** Gửi APDU CLA=0x80; trả data nếu SW=9000, ngược lại ném CardException. */
    private byte[] apdu(Ctx ctx, String label, int ins, int p1, int p2, byte[] data, Integer le) {
        boolean hasData = data != null && data.length > 0;
        byte[] cmd = hasData
                ? new byte[5 + data.length + (le!=null?1:0)]
                : le != null ? new byte[5] : new byte[4];
        cmd[0] = (byte) cla;
        cmd[1] = (byte) ins;
        cmd[2] = (byte) p1;
        cmd[3] = (byte) p2;
        if (hasData) {
            cmd[4] = (byte) data.length;
            System.arraycopy(data, 0, cmd, 5, data.length);
            if(le!=null)cmd[cmd.length-1]=(byte)(int)le;
        } else if (le != null) {
            cmd[4] = (byte) (int) le;
        }

        Resp r = tx(ctx, label, cmd);
        if ((r.sw() >> 8) == 0x6C && !hasData && le != null) {
            // Le sai -> gửi lại đúng độ dài
            cmd[4] = (byte) (r.sw() & 0xFF);
            r = tx(ctx, label + " (gửi lại)", cmd);
        }
        if (r.sw() == 0x9000) {
            return r.data();
        }
        String sw = String.format("%04X", r.sw());
        if(ins==0x01 || ins==0x02 || ins==0x03) {
            // Read INS 04 even when authentication failed. OTP/admin retry counters must not be mistaken for PIN retries.
            try { pinState(ctx); } catch(CardException ignored) { /* Preserve the original card error. */ }
        }
        if ((r.sw() & 0xFFF0) == 0x63C0) {
            int t = r.sw() & 0xF;
            throw new CardException((ins == 0x01 ? "Sai mã kích hoạt. Còn " : "Sai PIN. Còn ") + t + " lần thử.", 400, sw, t);
        }
        throw new CardException(SW_MSG.getOrDefault(r.sw(), "Thẻ trả về lỗi SW=" + sw), 400, sw, null);
    }

    private Resp tx(Ctx ctx, String label, byte[] cmd) {
        if (channel == null) {
            throw new CardException(
                    "Chưa có thẻ trong đầu đọc. Vào tab Đầu đọc để kết nối.",
                    409,
                    null,
                    null);
        }
        ResponseAPDU r;
        try {
            r = channel.transmit(new CommandAPDU(cmd));
        } catch (javax.smartcardio.CardException | IllegalStateException e) {
            dropConnection();
            throw new CardException(
                    "Mất kết nối với thẻ/đầu đọc (" + e.getMessage() + "). Hãy kết nối lại.",
                    409,
                    null,
                    null);
        }
        ctx.log.add(new ApduLog(
                label,
                sensitiveCommand(cmd) ? hex(Arrays.copyOf(cmd, 4)) + " [DỮ LIỆU BẢO MẬT]" : hex(cmd),
                sensitiveResponse(cmd) ? "[DỮ LIỆU CÁ NHÂN] " + String.format("%04X",r.getSW()) : hex(r.getBytes()),
                String.format("%04X", r.getSW())));
        return new Resp(r.getData(), r.getSW());
    }

    /** Admin-only provisioning; accepts a blank applet and resumes interrupted issuance of the same ID. */
    public synchronized long provision(Ctx ctx, String issuedId, Map<String, String> profile, String otp, String managementKey, String reader) {
        String encodedId;
        try { encodedId=CardIdCodec.chipId(issuedId); }
        catch(IllegalArgumentException e) { throw bad(e.getMessage()); }
        if (!otp.matches("[0-9]{6}")) throw bad("Mã kích hoạt không hợp lệ.");
        if(managementKey==null || !managementKey.matches("[0-9A-Fa-f]{32}")) throw bad("Chưa có khóa quản trị cho thẻ.");
        for (int i=0; i<KEYS.length; i++) {
            byte[] value = profile.getOrDefault(KEYS[i], "").getBytes(StandardCharsets.UTF_8);
            if (value.length > MAX[i]) throw bad(KEYS[i] + " vượt giới hạn dữ liệu applet.");
        }
        String[] contactKeys={"phone","email"};
        for(int i=0;i<contactKeys.length;i++) {
            byte[] value=profile.getOrDefault(contactKeys[i],"").getBytes(StandardCharsets.UTF_8);
            if(value.length>(i==0?32:64)) throw bad(contactKeys[i]+" vượt giới hạn applet.");
        }
        try {
            connectInternal(ctx, reader, true);
            requireManagementProtocol(ctx);
            byte[] firmware=apdu(ctx,"Kiểm tra phiên bản cấp thẻ",0x0D,0,0,null,2);
            if(firmware.length<1 || (firmware[0]&255)<4) throw bad("Cần nạp CAP giao thức 4 (AES/RSA/ảnh) trước khi cấp thẻ mới. Chưa ghi dữ liệu.");
            if (!"0000000000000000".equals(cardId) && !issuedId.equals(cardId))
                throw bad("Applet đang mang mã thẻ khác. Hãy đặt đúng thẻ trắng hoặc thẻ đang cấp dở vào đầu đọc.");
            byte[] state = apdu(ctx, "Đọc trạng thái cấp phát", 0x09,0,0,null,2);
            if (state.length!=2) throw bad("Applet trả trạng thái cấp phát không hợp lệ.");
            if (state[1] == 1) {
                if (!issuedId.equals(cardId) || state[0]!=1) throw bad("Applet đã cấp phát hoặc kích hoạt; không thể ghi đè.");
                pinPublicKey(ctx);
                apdu(ctx,"Kiểm tra khóa quản trị khi tiếp tục",0x0A,0,0,fromHex(managementKey),null);
                cardRevision=readCardRevision(ctx);
                authenticateCard(ctx,0,null);
                return cardRevision;
            }
            apdu(ctx,"Cấp mã thẻ",0x08,0,0,fromHex(encodedId),null);
            cardId = issuedId;
            pinPublicKey(ctx);
            for (int i=0; i<KEYS.length; i++) {
                byte[] value = profile.getOrDefault(KEYS[i], "").getBytes(StandardCharsets.UTF_8);
                if (value.length>0) apdu(ctx,"Cấp hồ sơ " + KEYS[i],0x08,i+1,0,value,null);
            }
            String[] contacts={"phone","email"};
            for(int i=0;i<contacts.length;i++) {
                byte[] value=profile.getOrDefault(contacts[i],"").getBytes(StandardCharsets.UTF_8);
                if(value.length>(i==0?32:64)) throw bad(contacts[i]+" vượt giới hạn applet.");
                if(value.length>0) apdu(ctx,"Cấp "+contacts[i],0x08,i+5,0,value,null);
            }
            apdu(ctx,"Cấp khóa quản trị",0x08,0xFD,0,fromHex(managementKey),null);
            apdu(ctx,"Cấp mã kích hoạt",0x08,0xFE,0,otp.getBytes(StandardCharsets.US_ASCII),null);
            apdu(ctx,"Hoàn tất cấp thẻ",0x08,0xFF,0,null,null);
            byte[] verified = apdu(ctx,"Kiểm tra trạng thái đã cấp",0x09,0,0,null,2);
            if (verified.length!=2 || verified[0]!=1 || verified[1]!=1 || !issuedId.equals(readCardId(ctx)))
                throw bad("Chưa xác nhận được cấp phát trên applet. Hãy thử lại với cùng hồ sơ và thẻ.");
            pinState(ctx);
            cardRevision=readCardRevision(ctx);
            authenticateCard(ctx,0,null);
            return cardRevision;
        } finally { dropConnection(); }
    }

    private void requireManagementProtocol(Ctx ctx) {
        try {
            byte[] version=apdu(ctx,"Phiên bản giao thức applet",0x0D,0,0,null,2);
            if(version.length!=2 || version[0]<2) throw bad("Applet đang chạy là bản cũ. Cần nạp CAP mới trong JCIDE trước khi cấp thẻ hoặc phục hồi PIN.");
        } catch(CardException e) {
            if("6D00".equals(e.sw)) throw bad("JCIDE đang chạy applet cũ, chưa hỗ trợ giao thức cấp phát/quản trị. Sửa file nguồn chưa cập nhật JCVM; hãy build và nạp CAP mới. Chưa ghi dữ liệu cấp phát.");
            throw e;
        }
    }

    /** Diagnostics deliberately bypass registration checks; never writes or marks an unissued card usable. */
    public synchronized Map<String,Object> diagnose(Ctx ctx,String reader) {
        try {
            connectInternal(ctx,reader,true);
            byte[] state=apdu(ctx,"Chẩn đoán vòng đời",0x09,0,0,null,2);
            int version=0;
            try { byte[] data=apdu(ctx,"Chẩn đoán phiên bản",0x0D,0,0,null,2); if(data.length==2) version=data[0]&255; }
            catch(CardException e) { if(!"6D00".equals(e.sw)) throw e; }
            Map<String,Object> result=m("cardId",cardId,"reader",readerName,"appletState",state.length>0?state[0]&255:-1,
                "coreLocked",state.length>1 && state[1]==1,"protocolVersion",version,"pin",pinState(ctx),"revision",cardRevision);
            try {
                var stored=archive.getCard(cardId);
                result.put("registered",true); result.put("registryStatus",stored.getLifecycleStatus()); result.put("profileCode",stored.getProfileCode());
            } catch(IllegalArgumentException e) { result.put("registered",false); }
            return result;
        } finally { dropConnection(); }
    }

    public synchronized Map<String,Object> manageCard(Ctx ctx,String expectedId,String key,String action,String otp) {
        int command=switch(action) {case "reset-pin"->1;case "lock"->2;case "unlock"->3;case "revoke"->4;case "restore"->5;default->throw bad("Thao tác quản trị không hợp lệ.");};
        if(key==null || !key.matches("[0-9A-Fa-f]{32}")) throw bad("Thẻ cũ chưa được cấp khóa quản trị trên applet. Hãy cấp lại bằng applet mới; không thể reset PIN chỉ trong database.");
        try {
            connectInternal(ctx,null,true);
            if(!expectedId.equals(cardId)) throw bad("Thẻ trong đầu đọc "+cardId+" không phải thẻ cần thao tác "+expectedId+".");
            requireManagementProtocol(ctx);
            if(firmware>=4)authenticateCard(ctx,0,null);
            archive.seen(cardId,cardRevision);
            byte[] state=apdu(ctx,"Trạng thái trước quản trị",0x09,0,0,null,2);
            int current=state.length>0?state[0]&255:-1;
            boolean already=command==2 && current==3 || command==3 && (current==1 || current==2) || command==4 && current==4 || command==5 && (current==1 || current==2);
            apdu(ctx,"Xác thực quyền quản trị applet",0x0A,0,0,fromHex(key),null);
            if(!already) {
                byte[] payload=null;
                if(command==1) {
                    if(otp==null || !otp.matches("[0-9]{6}")) throw bad("Mã kích hoạt phục hồi không hợp lệ.");
                    payload=otp.getBytes(StandardCharsets.US_ASCII);
                }
                mutate(ctx,"Quản trị thẻ: "+action,0x0B,command,0,payload,"ADMIN_"+action.toUpperCase(java.util.Locale.ROOT).replace('-','_'),null,null,null,"Quản trị applet");
            }
            byte[] after=apdu(ctx,"Trạng thái sau quản trị",0x09,0,0,null,2);
            Map<String,Object> pin=pinState(ctx);
            return m("appletState",after.length>0?after[0]&255:-1,"revision",cardRevision,"pin",pin);
        } finally { dropConnection(); }
    }

    private Map<String,Object> readExtended(Ctx ctx) {
        String[] fields={"phone","email"};
        Map<String,Object> result=new LinkedHashMap<>();
        for(int i=0;i<fields.length;i++) result.put(fields[i],new String(apdu(ctx,"Đọc "+fields[i],0x15,i+5,0,null,0),StandardCharsets.UTF_8));
        return result;
    }

    public synchronized Map<String,Object> updateExtended(Ctx ctx, Map<String,Object> body) {
        if(body.keySet().stream().anyMatch(key -> !Set.of("pin","phone","email","quequan").contains(key)))
            throw bad("Chỉ được sửa điện thoại, email và quê quán. Các trường định danh chỉ đọc; ảnh được cập nhật riêng.");
        String[] fields = {"quequan","phone","email"};
        int[] limits = {64,32,64};
        List<byte[]> values = new ArrayList<>();
        for(int i=0;i<fields.length;i++) {
            if(!(body.get(fields[i]) instanceof String)) throw bad("Cần gửi đủ quê quán, điện thoại và email dưới dạng chuỗi.");
            String value=((String)body.get(fields[i])).trim();
            byte[] bytes=value.getBytes(StandardCharsets.UTF_8);
            if(bytes.length>limits[i] || value.indexOf(0)>=0) throw bad(fields[i]+" vượt giới hạn "+limits[i]+" byte hoặc có ký tự không hợp lệ.");
            if(fields[i].equals("email") && !value.isEmpty() && !value.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) throw bad("Email không hợp lệ.");
            if(fields[i].equals("phone") && !value.isEmpty() && !value.matches("[+0-9(). -]{3,32}")) throw bad("Số điện thoại không hợp lệ.");
            values.add(bytes);
        }
        if(cardId==null) throw bad("Hãy quét thẻ trước khi cập nhật.");
        byte[] version=apdu(ctx,"Kiểm tra hỗ trợ cập nhật thẻ",0x0D,0,0,null,2);
        if(version.length<1 || (version[0]&255)<4) throw bad("Applet hiện tại chưa hỗ trợ quy tắc mới. Cần nạp CAP giao thức 4 (AES/RSA/ảnh) vào thẻ thử nghiệm; chưa ghi thay đổi.");
        verifyPin(ctx,body.get("pin"));
        try {
            ByteArrayOutputStream payload=new ByteArrayOutputStream();
            for(byte[] value:values) payload.write(value.length);
            for(byte[] value:values) payload.write(value,0,value.length);
            mutate(ctx,"Cập nhật quê quán, điện thoại, email",0x16,0,0,payload.toByteArray(),"PROFILE_WRITE",null,null,null,"Thông tin thẻ (3 trường)");
            Map<String,Object> actual=readProfile(ctx);
            return m("updated",true,"profile",actual.get("profile"));
        } finally { logout(ctx); }
    }

    private static boolean sensitiveCommand(byte[] cmd) {
        int ins = cmd[1] & 0xff;
        return ins==0x08 || ins==0x10 || ins==0x12 || ins==0x14 || ins==0x16 || ins==0x01 || ins==0x02 || ins==0x03 || ins==0x0A || ins==0x0B || ins==0x08 && ((cmd[2]&0xff)==0xFE || (cmd[2]&0xff)==0xFD);
    }

    private static boolean sensitiveResponse(byte[] cmd) {
        int ins=cmd[1]&255;return ins==0x11 || ins==0x13 || ins==0x15;
    }
    private void requireCryptoReady(Ctx ctx) {
        try {
            byte[] diagnostic=apdu(ctx,"Kiểm tra khởi tạo mật mã",0x0F,0,0,null,8);
            if(diagnostic.length==8 && diagnostic[0]!=1) {
                int kind=-(int)diagnostic[0],stage=diagnostic[1]&255,reason=((diagnostic[2]&255)<<8)|(diagnostic[3]&255);
                throw bad("Applet chưa khởi tạo mật mã: "+(kind==2?"bộ nhớ/hệ thống":"thuật toán")+", bước "+stage+", mã "+reason+". Kiểm tra SDK và RAM JCVM; chưa ghi dữ liệu.");
            }
        } catch(CardException e) {if(!"6D00".equals(e.sw))throw e;}
    }
    private void pinPublicKey(Ctx ctx) {
        String key=CardCrypto.publicKey(apdu(ctx,"Đọc modulus RSA",0x0C,0,0,null,256),apdu(ctx,"Đọc exponent RSA",0x0C,1,0,null,3));
        archive.registerRsaKey(cardId,key);
    }
    private void authenticateCard(Ctx ctx,int operation,byte[] amount) {
        if(firmware<4)throw bad("Cần nạp CAP giao thức 4 (AES/RSA/ảnh) và cấp thẻ có khóa RSA trước khi giao dịch.");
        String publicKey=archive.pinnedRsaKey(cardId);
        byte[] nonce=new byte[32];nonceSource.nextBytes(nonce);
        byte[] request=new byte[37];request[0]=(byte)operation;
        if(amount!=null)System.arraycopy(amount,0,request,1,4);
        System.arraycopy(nonce,0,request,5,32);
        long revision=readCardRevision(ctx);
        byte[] proof=apdu(ctx,"Chứng minh RSA của thẻ",0x0E,0,0,request,256);
        CardCrypto.verify(publicKey,fromHex(CardIdCodec.chipId(cardId)),revision,request,proof);
    }
    public synchronized Map<String,Object> updatePhoto(Ctx ctx,Map<String,Object> body) {
        if(body.keySet().stream().anyMatch(k->!Set.of("pin","anh").contains(k)))throw bad("Chỉ chấp nhận ảnh và PIN.");
        byte[] image=CardPhoto.decode(body.get("anh"));
        pinBytes(body.get("pin"),"PIN");
        if(cardId==null)throw bad("Hãy quét thẻ trước khi cập nhật ảnh.");
        if(firmware<4)throw bad("Cần nạp CAP giao thức 4 (AES/RSA/ảnh) trước khi lưu ảnh.");
        verifyPin(ctx,body.get("pin"));
        try {
            apdu(ctx,"Bắt đầu ghi ảnh",0x12,255,0,ByteBuffer.allocate(2).putShort((short)image.length).array(),null);
            for(int off=0;off<image.length;off+=PHOTO_CHUNK)
                apdu(ctx,"Ghi khối ảnh @"+off,0x12,off>>8,off&255,Arrays.copyOfRange(image,off,Math.min(image.length,off+PHOTO_CHUNK)),null);
            byte[] digest;
            try {digest=java.security.MessageDigest.getInstance("SHA-256").digest(image);}
            catch(java.security.GeneralSecurityException e) {throw new IllegalStateException(e);}
            mutate(ctx,"Xác nhận ảnh trên thẻ",0x12,255,1,digest,"PHOTO_WRITE",null,null,null,"Ảnh JPEG "+image.length+" byte");
            Map<String,Object> result=readProfile(ctx);
            Map<?,?> actual=(Map<?,?>)result.get("profile");
            if(!Base64.getEncoder().encodeToString(image).equals(actual.get("anh")))throw bad("Ảnh đọc lại không khớp dữ liệu gửi; cần kiểm tra thẻ.");
            return m("updated",true,"photoBytes",image.length,"profile",actual);
        } finally {logout(ctx);}
    }

    /* ---------- tiện ích ---------- */
    private static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) {
            sb.append(String.format("%02X ", x));
        }
        return sb.toString().trim();
    }

    private static byte[] fromHex(String h) {
        byte[] b = new byte[h.length() / 2];
        for (int i = 0; i < b.length; i++) {
            b[i] = (byte) Integer.parseInt(
                    h.substring(2 * i, 2 * i + 2),
                    16);
        }
        return b;
    }

    private static CardException bad(String msg) {
        return new CardException(msg, 400, null, null);
    }

    private static byte[] pinBytes(Object p, String name) {
        String s = String.valueOf(p == null ? "" : p);
        if (!s.matches("\\d{4,8}")) {
            throw bad(name + " phải gồm 4–8 chữ số.");
        }
        return s.getBytes(StandardCharsets.US_ASCII);
    }

    private static byte[] amountBytes(Object v) {
        long n;
        try {
            n = Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw bad("Số tiền phải là số nguyên dương.");
        }
        if (n < 1 || n > 0xFFFFFFFFL) {
            throw bad("Số tiền phải là số nguyên dương.");
        }
        return ByteBuffer.allocate(4).putInt((int) n).array();
    }

    private static Map<String, Object> m(Object... kv) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            map.put((String) kv[i], kv[i + 1]);
        }
        return map;
    }
}
