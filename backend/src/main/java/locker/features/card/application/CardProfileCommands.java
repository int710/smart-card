package locker.features.card.application;

import static locker.features.card.application.CardSupport.*;

import locker.features.card.domain.CardException;
import locker.features.card.domain.CardPhoto;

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

/** Chỉ được gọi khi facade đang giữ khóa phiên PC/SC. */
final class CardProfileCommands {
    private final CardSession session;
    private final CardPinCommands pinCommands;
    private final CardWalletCommands wallet;

    CardProfileCommands(CardSession session, CardPinCommands pin, CardWalletCommands wallet) {
        this.session = session;
        this.pinCommands = pin;
        this.wallet = wallet;
    }

    Map<String, Object> readProfile(CardContext ctx) {
        Map<String, Object> p = new LinkedHashMap<>();
        for (int i = 0; i < KEYS.length; i++) {
            byte[] d = session.apdu(ctx, "Đọc " + KEYS[i], 0x11, i + 1, 0, null, 0);
            p.put(KEYS[i], new String(d, StandardCharsets.UTF_8));
        }
        int chunk = session.firmware >= 4 ? PHOTO_CHUNK : 100;
        ByteArrayOutputStream photo = new ByteArrayOutputStream();
        for (int off = 0; off < PHOTO_MAX; off += chunk) {
            byte[] d =
                    session.apdu(ctx, "Đọc ảnh @" + off, 0x13, off >> 8, off & 0xFF, null, chunk);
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
        session.archive.syncProfile(session.cardId, p, session.cardRevision);
        session.archive.extended(session.cardId, p);
        return m("profile", p);
    }

    Map<String, Object> writeProfile(CardContext ctx, Map<String, Object> body) {
        return updateExtended(ctx, body);
    }

    Map<String, Object> syncArchive(CardContext ctx, Object pin) {
        if (session.cardId == null) {
            throw new CardException("Chưa có thẻ được kết nối.", 409, null, null);
        }
        pinCommands.verifyPin(ctx, pin);
        try {
            Map<String, Object> profile = readProfile(ctx);
            long balance = wallet.readBalance(ctx);
            return m(
                    "cardId",
                    session.cardId,
                    "cardRevision",
                    session.cardRevision,
                    "profile",
                    profile.get("profile"),
                    "balance",
                    balance);
        } finally {
            session.logout(ctx);
        }
    }

    Map<String, Object> readExtended(CardContext ctx) {
        String[] fields = {"phone", "email"};
        Map<String, Object> result = new LinkedHashMap<>();
        for (int i = 0; i < fields.length; i++)
            result.put(
                    fields[i],
                    new String(
                            session.apdu(ctx, "Đọc " + fields[i], 0x15, i + 5, 0, null, 0),
                            StandardCharsets.UTF_8));
        return result;
    }

    Map<String, Object> updateExtended(CardContext ctx, Map<String, Object> body) {
        if (body.keySet().stream()
                .anyMatch(key -> !Set.of("pin", "phone", "email", "quequan").contains(key)))
            throw bad(
                    "Chỉ được sửa điện thoại, email và quê quán. Các trường định danh chỉ đọc; ảnh được cập nhật riêng.");
        String[] fields = {"quequan", "phone", "email"};
        List<byte[]> values = new ArrayList<>();
        for (int i = 0; i < fields.length; i++) {
            String value = contactInput(body.get(fields[i]), fields[i]);
            byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
            values.add(bytes);
        }
        if (session.cardId == null) throw bad("Hãy quét thẻ trước khi cập nhật.");
        byte[] version = session.apdu(ctx, "Kiểm tra hỗ trợ cập nhật thẻ", 0x0D, 0, 0, null, 2);
        if (version.length < 1 || (version[0] & 255) < 4)
            throw bad(
                    "Applet hiện tại chưa hỗ trợ quy tắc mới. Cần nạp CAP giao thức 4 (AES/RSA/ảnh) vào thẻ thử nghiệm; chưa ghi thay đổi.");
        pinCommands.verifyPin(ctx, body.get("pin"));
        try {
            ByteArrayOutputStream payload = new ByteArrayOutputStream();
            for (byte[] value : values) payload.write(value.length);
            for (byte[] value : values) payload.write(value, 0, value.length);
            session.mutate(
                    ctx,
                    "Cập nhật quê quán, điện thoại, email",
                    0x16,
                    0,
                    0,
                    payload.toByteArray(),
                    "PROFILE_WRITE",
                    null,
                    null,
                    null,
                    "Thông tin thẻ (3 trường)");
            Map<String, Object> actual = readProfile(ctx);
            return m("updated", true, "profile", actual.get("profile"));
        } finally {
            session.logout(ctx);
        }
    }

    Map<String, Object> updatePhoto(CardContext ctx, Map<String, Object> body) {
        if (body.keySet().stream().anyMatch(k -> !Set.of("pin", "anh").contains(k)))
            throw bad("Chỉ chấp nhận ảnh và PIN.");
        byte[] image = CardPhoto.decode(body.get("anh"));
        pinBytes(body.get("pin"), "PIN");
        if (session.cardId == null) throw bad("Hãy quét thẻ trước khi cập nhật ảnh.");
        if (session.firmware < 4)
            throw bad("Cần nạp CAP giao thức 4 (AES/RSA/ảnh) trước khi lưu ảnh.");
        pinCommands.verifyPin(ctx, body.get("pin"));
        try {
            session.apdu(
                    ctx,
                    "Bắt đầu ghi ảnh",
                    0x12,
                    255,
                    0,
                    ByteBuffer.allocate(2).putShort((short) image.length).array(),
                    null);
            for (int off = 0; off < image.length; off += PHOTO_CHUNK)
                session.apdu(
                        ctx,
                        "Ghi khối ảnh @" + off,
                        0x12,
                        off >> 8,
                        off & 255,
                        Arrays.copyOfRange(image, off, Math.min(image.length, off + PHOTO_CHUNK)),
                        null);
            byte[] digest;
            try {
                digest = java.security.MessageDigest.getInstance("SHA-256").digest(image);
            } catch (java.security.GeneralSecurityException e) {
                throw new IllegalStateException(e);
            }
            session.mutate(
                    ctx,
                    "Xác nhận ảnh trên thẻ",
                    0x12,
                    255,
                    1,
                    digest,
                    "PHOTO_WRITE",
                    null,
                    null,
                    null,
                    "Ảnh JPEG " + image.length + " byte");
            Map<String, Object> result = readProfile(ctx);
            Map<?, ?> actual = (Map<?, ?>) result.get("profile");
            if (!Base64.getEncoder().encodeToString(image).equals(actual.get("anh")))
                throw bad("Ảnh đọc lại không khớp dữ liệu gửi; cần kiểm tra thẻ.");
            return m("updated", true, "photoBytes", image.length, "profile", actual);
        } finally {
            session.logout(ctx);
        }
    }
}
