package locker.features.card.infrastructure.crypto;

import locker.features.card.domain.CardException;

import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.security.*;
import java.security.spec.*;
import java.util.Base64;

/** Canonical protocol-4 RSA/SHA-256 proof. Only public keys leave the card. */
public final class CardCrypto {
    private CardCrypto() {}

    public static String publicKey(byte[] modulus, byte[] exponent) {
        try {
            if (modulus.length != 256)
                throw new IllegalArgumentException("Khóa RSA phải có 2048 bit.");
            BigInteger e = new BigInteger(1, exponent), n = new BigInteger(1, modulus);
            if (n.bitLength() != 2048 || e.compareTo(BigInteger.valueOf(65537)) != 0)
                throw new IllegalArgumentException("Tham số RSA không hợp lệ.");
            return Base64.getEncoder()
                    .encodeToString(
                            KeyFactory.getInstance("RSA")
                                    .generatePublic(new RSAPublicKeySpec(n, e))
                                    .getEncoded());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Không đọc được khóa RSA.", e);
        }
    }

    public static byte[] message(byte[] chipId, long revision, byte[] request) {
        if ((chipId.length != 8 && chipId.length != 20) || request.length != 37)
            throw new IllegalArgumentException("Sai cấu trúc chứng minh thẻ.");
        return ByteBuffer.allocate(45 + chipId.length)
                .put(new byte[] {0x53, 0x4c, (byte) (chipId.length == 20 ? 0x35 : 0x34), 0})
                .put(chipId)
                .putInt((int) revision)
                .put(request)
                .array();
    }

    public static void verify(
            String encoded, byte[] chipId, long revision, byte[] request, byte[] proof) {
        try {
            PublicKey key =
                    KeyFactory.getInstance("RSA")
                            .generatePublic(
                                    new X509EncodedKeySpec(Base64.getDecoder().decode(encoded)));
            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initVerify(key);
            signature.update(message(chipId, revision, request));
            if (proof.length != 256 || !signature.verify(proof))
                throw new GeneralSecurityException("Invalid signature");
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new CardException(
                    "Xác thực RSA thất bại. Khóa, mã thẻ hoặc nội dung giao dịch không khớp.",
                    403,
                    "6982",
                    null);
        }
    }

    public static String fingerprint(String encoded) {
        try {
            return java.util.HexFormat.of()
                    .formatHex(
                            MessageDigest.getInstance("SHA-256")
                                    .digest(Base64.getDecoder().decode(encoded)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
