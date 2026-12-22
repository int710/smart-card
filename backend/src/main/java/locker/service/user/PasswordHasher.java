package locker.service.user;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Arrays;

public final class PasswordHasher {
    private static final int ITERATIONS = 210000;
    private static final SecureRandom RANDOM = new SecureRandom();
    private PasswordHasher() {}

    public static String hash(String password) {
        if (password == null || password.length() < 10 || password.length() > 128)
            throw new IllegalArgumentException("Mật khẩu tài khoản phải có từ 10 đến 128 ký tự.");
        byte[] salt = new byte[16]; RANDOM.nextBytes(salt);
        return ITERATIONS + "$" + Base64.getEncoder().encodeToString(salt) + "$"
                + Base64.getEncoder().encodeToString(derive(password, salt, ITERATIONS));
    }
    public static boolean verify(String password, String stored) {
        if (password == null || password.length() > 128 || stored == null) return false;
        try {
            String[] parts = stored.split("\\$");
            int iterations = Integer.parseInt(parts[0]);
            if (iterations < 100000 || iterations > 1000000) return false;
            return MessageDigest.isEqual(Base64.getDecoder().decode(parts[2]),
                    derive(password, Base64.getDecoder().decode(parts[1]), iterations));
        } catch (RuntimeException e) { return false; }
    }
    private static byte[] derive(String value, byte[] salt, int iterations) {
        char[] chars = value.toCharArray();
        PBEKeySpec spec = new PBEKeySpec(chars, salt, iterations, 256);
        try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(); }
        catch (Exception e) { throw new IllegalStateException("Không thể xử lý mật khẩu.", e); }
        finally { spec.clearPassword(); Arrays.fill(chars, '\0'); }
    }
}
