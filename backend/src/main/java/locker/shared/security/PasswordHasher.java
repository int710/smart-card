package locker.shared.security;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public final class PasswordHasher {
    private static final int ITERATIONS = 210000;
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordHasher() {}

    public static String hash(String password) {
        if (password == null || password.length() < 10 || password.length() > 128)
            throw new IllegalArgumentException("Mật khẩu phải có từ 10 đến 128 ký tự.");
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        return ITERATIONS
                + "$"
                + Base64.getEncoder().encodeToString(salt)
                + "$"
                + Base64.getEncoder().encodeToString(derive(password, salt, ITERATIONS));
    }

    public static boolean verify(String password, String stored) {
        if (password == null || password.length() > 128 || stored == null) return false;
        try {
            if (!isValidHash(stored)) return false;
            String[] parts = stored.split("\\$", -1);
            int iterations = Integer.parseInt(parts[0]);
            return MessageDigest.isEqual(
                    Base64.getDecoder().decode(parts[2]),
                    derive(password, Base64.getDecoder().decode(parts[1]), iterations));
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static boolean isValidHash(String stored) {
        if (stored == null || stored.length() > 256) return false;
        try {
            String[] parts = stored.split("\\$", -1);
            if (parts.length != 3) return false;
            int iterations = Integer.parseInt(parts[0]);
            return iterations >= 100000
                    && iterations <= 1000000
                    && Base64.getDecoder().decode(parts[1]).length == 16
                    && Base64.getDecoder().decode(parts[2]).length == 32;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static byte[] derive(String value, byte[] salt, int iterations) {
        char[] chars = value.toCharArray();
        PBEKeySpec spec = new PBEKeySpec(chars, salt, iterations, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec)
                    .getEncoded();
        } catch (Exception e) {
            throw new IllegalStateException("Không thể xử lý mật khẩu.", e);
        } finally {
            spec.clearPassword();
            Arrays.fill(chars, '\0');
        }
    }
}
