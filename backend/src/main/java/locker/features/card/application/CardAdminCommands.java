package locker.features.card.application;

import static locker.features.card.application.CardSupport.*;

import locker.features.card.domain.CardException;
import locker.features.card.domain.CardIdCodec;
import locker.features.card.domain.CardInput;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/** Chỉ được gọi khi facade đang giữ khóa phiên PC/SC. */
final class CardAdminCommands {
    private final CardSession session;

    CardAdminCommands(CardSession session) {
        this.session = session;
    }

    long provision(
            CardContext ctx,
            String issuedId,
            Map<String, String> profile,
            String defaultPin,
            String managementKey,
            String reader) {
        String encodedId;
        try {
            encodedId = CardIdCodec.chipId(issuedId);
        } catch (IllegalArgumentException e) {
            throw bad(e.getMessage());
        }
        if (defaultPin == null || !defaultPin.matches("[0-9]{6}"))
            throw bad("PIN mặc định không hợp lệ.");
        if (managementKey == null || !managementKey.matches("[0-9A-Fa-f]{32}"))
            throw bad("Chưa có khóa quản trị cho thẻ.");
        Map<String, String> canonical = new LinkedHashMap<>();
        for (int i = 0; i < KEYS.length; i++) {
            String key = KEYS[i];
            canonical.put(
                    key,
                    key.equals("ngaysinh")
                            ? CardInput.dateOfBirth(profile.getOrDefault(key, ""))
                            : CardInput.text(profile.getOrDefault(key, ""), key, MAX[i], i < 2));
        }
        canonical.put("phone", CardInput.contact(profile.getOrDefault("phone", ""), "phone"));
        canonical.put("email", CardInput.contact(profile.getOrDefault("email", ""), "email"));
        try {
            session.connectInternal(ctx, reader, true);
            requireManagementProtocol(ctx);
            byte[] version = session.apdu(ctx, "Kiểm tra phiên bản cấp thẻ", 0x0D, 0, 0, null, 2);
            if (version.length < 1 || (version[0] & 255) < 4)
                throw bad(
                        "Cần nạp CAP giao thức 4 (AES/RSA/ảnh) trước khi cấp thẻ mới. Chưa ghi dữ liệu.");
            if (issuedId.startsWith("KIOSK") && session.firmware < 5)
                throw bad("Mã KIOSK cần applet giao thức 5; chưa ghi dữ liệu.");
            if (!"0000000000000000".equals(session.cardId) && !issuedId.equals(session.cardId))
                throw bad(
                        "Applet đang mang mã thẻ khác. Hãy đặt đúng thẻ trắng hoặc thẻ đang cấp dở vào đầu đọc.");
            byte[] state = session.apdu(ctx, "Đọc trạng thái cấp phát", 0x09, 0, 0, null, 2);
            if (state.length != 2) throw bad("Applet trả trạng thái cấp phát không hợp lệ.");
            if (state[1] == 1) {
                if (!issuedId.equals(session.cardId) || state[0] != 1)
                    throw bad("Applet đã cấp phát hoặc kích hoạt; không thể ghi đè.");
                session.identity.pinPublicKey(ctx);
                session.apdu(
                        ctx,
                        "Kiểm tra khóa quản trị khi tiếp tục",
                        0x0A,
                        0,
                        0,
                        fromHex(managementKey),
                        null);
                session.cardRevision = session.readCardRevision(ctx);
                session.identity.authenticateCard(ctx, 0, null);
                return session.cardRevision;
            }
            session.apdu(ctx, "Cấp mã thẻ", 0x08, 0, 0, fromHex(encodedId), null);
            session.cardId = issuedId;
            session.identity.pinPublicKey(ctx);
            for (int i = 0; i < KEYS.length; i++) {
                byte[] value = canonical.getOrDefault(KEYS[i], "").getBytes(StandardCharsets.UTF_8);
                if (value.length > 0)
                    session.apdu(ctx, "Cấp hồ sơ " + KEYS[i], 0x08, i + 1, 0, value, null);
            }
            String[] contacts = {"phone", "email"};
            for (int i = 0; i < contacts.length; i++) {
                byte[] value =
                        canonical.getOrDefault(contacts[i], "").getBytes(StandardCharsets.UTF_8);
                if (value.length > (i == 0 ? 32 : 64))
                    throw bad(contacts[i] + " vượt giới hạn applet.");
                if (value.length > 0)
                    session.apdu(ctx, "Cấp " + contacts[i], 0x08, i + 5, 0, value, null);
            }
            session.apdu(ctx, "Cấp khóa quản trị", 0x08, 0xFD, 0, fromHex(managementKey), null);
            session.apdu(
                    ctx,
                    "Cấp PIN mặc định",
                    0x08,
                    0xFE,
                    0,
                    defaultPin.getBytes(StandardCharsets.US_ASCII),
                    null);
            session.apdu(ctx, "Hoàn tất cấp thẻ", 0x08, 0xFF, 0, null, null);
            byte[] verified = session.apdu(ctx, "Kiểm tra trạng thái đã cấp", 0x09, 0, 0, null, 2);
            if (verified.length != 2
                    || verified[0] != 1
                    || verified[1] != 1
                    || !issuedId.equals(session.readCardId(ctx)))
                throw bad(
                        "Chưa xác nhận được cấp phát trên applet. Hãy thử lại với cùng hồ sơ và thẻ.");
            session.pinState(ctx);
            session.cardRevision = session.readCardRevision(ctx);
            session.identity.authenticateCard(ctx, 0, null);
            return session.cardRevision;
        } finally {
            session.dropConnection();
        }
    }

    void requireManagementProtocol(CardContext ctx) {
        try {
            byte[] version = session.apdu(ctx, "Phiên bản giao thức applet", 0x0D, 0, 0, null, 2);
            if (version.length != 2 || version[0] < 2)
                throw bad(
                        "Applet đang chạy là bản cũ. Cần nạp CAP mới trong JCIDE trước khi cấp thẻ hoặc phục hồi PIN.");
        } catch (CardException e) {
            if ("6D00".equals(e.sw))
                throw bad(
                        "JCIDE đang chạy applet cũ, chưa hỗ trợ giao thức cấp phát/quản trị. Sửa file nguồn chưa cập nhật JCVM; hãy build và nạp CAP mới. Chưa ghi dữ liệu cấp phát.");
            throw e;
        }
    }

    Map<String, Object> diagnose(CardContext ctx, String reader) {
        try {
            session.connectInternal(ctx, reader, true);
            byte[] state = session.apdu(ctx, "Chẩn đoán vòng đời", 0x09, 0, 0, null, 2);
            int version = 0;
            try {
                byte[] data = session.apdu(ctx, "Chẩn đoán phiên bản", 0x0D, 0, 0, null, 2);
                if (data.length == 2) version = data[0] & 255;
            } catch (CardException e) {
                if (!"6D00".equals(e.sw)) throw e;
            }
            Map<String, Object> result =
                    m(
                            "cardId",
                            session.cardId,
                            "reader",
                            session.readerName,
                            "appletState",
                            state.length > 0 ? state[0] & 255 : -1,
                            "coreLocked",
                            state.length > 1 && state[1] == 1,
                            "protocolVersion",
                            version,
                            "pin",
                            session.pinState(ctx),
                            "revision",
                            session.cardRevision);
            try {
                var stored = session.archive.getCard(session.cardId);
                result.put("registered", true);
                result.put("registryStatus", stored.getLifecycleStatus());
                result.put("profileCode", stored.getProfileCode());
            } catch (IllegalArgumentException e) {
                result.put("registered", false);
            }
            return result;
        } finally {
            session.dropConnection();
        }
    }

    Map<String, Object> manageCard(
            CardContext ctx, String expectedId, String key, String action, String otp) {
        int command =
                switch (action) {
                    case "reset-pin" -> 1;
                    case "lock" -> 2;
                    case "unlock" -> 3;
                    case "revoke" -> 4;
                    case "restore", "restore-unusable" -> 5;
                    default -> throw bad("Thao tác quản trị không hợp lệ.");
                };
        if (key == null || !key.matches("[0-9A-Fa-f]{32}"))
            throw bad(
                    "Thẻ cũ chưa được cấp khóa quản trị trên applet. Hãy cấp lại bằng applet mới; không thể reset PIN chỉ trong database.");
        try {
            session.connectInternal(ctx, null, true);
            if (!expectedId.equals(session.cardId))
                throw bad(
                        "Thẻ trong đầu đọc "
                                + session.cardId
                                + " không phải thẻ cần thao tác "
                                + expectedId
                                + ".");
            requireManagementProtocol(ctx);
            if (session.firmware >= 4) session.identity.authenticateCard(ctx, 0, null);
            session.archive.seen(session.cardId, session.cardRevision);
            byte[] state = session.apdu(ctx, "Trạng thái trước quản trị", 0x09, 0, 0, null, 2);
            int current = state.length > 0 ? state[0] & 255 : -1;
            if ("restore-unusable".equals(action) && current == 3) command = 3;
            boolean already =
                    command == 2 && current == 3
                            || command == 3 && (current == 1 || current == 2)
                            || command == 4 && current == 4
                            || command == 5 && (current == 1 || current == 2);
            session.apdu(ctx, "Xác thực quyền quản trị applet", 0x0A, 0, 0, fromHex(key), null);
            if (!already) {
                byte[] payload = null;
                if (command == 1) {
                    if (otp == null || !otp.matches("[0-9]{6}"))
                        throw bad("PIN mặc định phục hồi không hợp lệ.");
                    payload = otp.getBytes(StandardCharsets.US_ASCII);
                }
                session.mutate(
                        ctx,
                        "Quản trị thẻ: " + action,
                        0x0B,
                        command,
                        0,
                        payload,
                        "ADMIN_" + action.toUpperCase(java.util.Locale.ROOT).replace('-', '_'),
                        null,
                        null,
                        null,
                        "Quản trị applet");
            }
            byte[] after = session.apdu(ctx, "Trạng thái sau quản trị", 0x09, 0, 0, null, 2);
            Map<String, Object> pin = session.pinState(ctx);
            return m(
                    "appletState",
                    after.length > 0 ? after[0] & 255 : -1,
                    "revision",
                    session.cardRevision,
                    "pin",
                    pin);
        } finally {
            session.dropConnection();
        }
    }
}
