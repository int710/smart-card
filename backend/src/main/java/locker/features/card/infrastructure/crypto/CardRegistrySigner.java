package locker.features.card.infrastructure.crypto;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Bảo vệ bản ghi đối soát trên host; không thay thế khóa và xác thực trên chip. */
@Component
public final class CardRegistrySigner {
    private final SecretKeySpec key;

    public CardRegistrySigner(@Value("${locker.card.registry-signing-key}") String secret) {
        if (secret.isBlank())
            throw new IllegalArgumentException("Chưa cấu hình khóa ký sổ đăng ký thẻ.");
        key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    public String sign(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.GeneralSecurityException error) {
            throw new IllegalStateException("Không thể ký sổ đăng ký thẻ.", error);
        }
    }

    public boolean matches(String payload, String signature) {
        return signature != null
                && MessageDigest.isEqual(
                        sign(payload).getBytes(StandardCharsets.US_ASCII),
                        signature.getBytes(StandardCharsets.US_ASCII));
    }
}
