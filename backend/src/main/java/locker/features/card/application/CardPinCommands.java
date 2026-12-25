package locker.features.card.application;

import static locker.features.card.application.CardSupport.*;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;

/** Chỉ được gọi khi facade đang giữ khóa phiên PC/SC. */
final class CardPinCommands {
    private final CardSession session;

    CardPinCommands(CardSession session) {
        this.session = session;
    }

    Map<String, Object> createPin(CardContext ctx, Object pin, Object defaultPin) {
        String initialPin = defaultPin instanceof String value ? value : "";
        if (!initialPin.matches("[0-9]{6}")) throw bad("PIN mặc định phải gồm 6 chữ số.");
        byte[] personalPin = pinBytes(pin, "PIN mới");
        if (initialPin.equals(new String(personalPin, StandardCharsets.US_ASCII)))
            throw bad("PIN mới phải khác PIN mặc định.");
        byte[] payload = new byte[6 + personalPin.length];
        System.arraycopy(initialPin.getBytes(StandardCharsets.US_ASCII), 0, payload, 0, 6);
        System.arraycopy(personalPin, 0, payload, 6, personalPin.length);
        if (session.firmware >= 4) session.identity.authenticateCard(ctx, 0, null);
        session.mutate(
                ctx,
                "Đổi PIN lần đầu",
                0x01,
                0,
                0,
                payload,
                "PIN_CREATE",
                null,
                null,
                null,
                "Đã thay PIN mặc định trên applet");
        session.archive.activated(session.cardId);
        return m("pin", session.pinState(ctx));
    }

    Map<String, Object> verifyPin(CardContext ctx, Object pin) {
        byte[] data = pinBytes(pin, "PIN");
        // Đã xác thực RSA khi kết nối; giao dịch tiền có chứng minh riêng gắn số tiền.
        session.apdu(ctx, "Xác thực PIN", 0x02, 0, 0, data, null);
        return m("pin", session.pinState(ctx));
    }

    Map<String, Object> changePin(CardContext ctx, Object oldPin, Object newPin) {
        byte[] o = pinBytes(oldPin, "PIN cũ"), n = pinBytes(newPin, "PIN mới");
        if (Arrays.equals(o, n)) throw bad("PIN mới phải khác PIN hiện tại.");
        byte[] d = new byte[1 + o.length + n.length];
        d[0] = (byte) o.length;
        System.arraycopy(o, 0, d, 1, o.length);
        System.arraycopy(n, 0, d, 1 + o.length, n.length);
        if (session.firmware >= 4) session.identity.authenticateCard(ctx, 0, null);
        session.mutate(
                ctx, "Đổi PIN", 0x03, 0, 0, d, "PIN_CHANGE", null, null, null, "PIN được đổi");
        return m("pin", session.pinState(ctx));
    }
}
