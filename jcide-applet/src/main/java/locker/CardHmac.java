package locker;

import javacard.framework.*;
import javacard.security.MessageDigest;

/** HMAC-SHA256 theo RFC 2104 cho JCVM không hỗ trợ KeyBuilder.TYPE_HMAC. */
final class CardHmac {
    private MessageDigest digest;
    private byte[] innerPad, inner;

    CardHmac(MessageDigest shared) {
        digest = shared;
        innerPad = JCSystem.makeTransientByteArray((short) 64, JCSystem.CLEAR_ON_DESELECT);
        inner = JCSystem.makeTransientByteArray((short) 32, JCSystem.CLEAR_ON_DESELECT);
    }

    void setKey(byte[] key, short off, short len) {
        // Đầu vào chỉ là PIN tối đa 8 byte hoặc khóa MAC 32 byte đã dẫn xuất.
        if (len > 64) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        for (short i = 0; i < 64; i++) {
            byte b = i < len ? key[(short) (off + i)] : (byte) 0;
            innerPad[i] = (byte) (b ^ 0x36);
        }
        start();
    }

    void start() {
        digest.reset();
        digest.update(innerPad, (short) 0, (short) 64);
    }

    void update(byte[] input, short off, short len) {
        digest.update(input, off, len);
    }

    void sign(byte[] input, short off, short len, byte[] output, short target) {
        digest.doFinal(input, off, len, inner, (short) 0);
        for (short i = 0; i < 64; i++) innerPad[i] ^= 0x6A;
        digest.update(innerPad, (short) 0, (short) 64);
        for (short i = 0; i < 64; i++) innerPad[i] ^= 0x6A;
        digest.doFinal(inner, (short) 0, (short) 32, output, target);
        start();
    }

    boolean verify(byte[] input, short off, short len, byte[] tag, short target, short size) {
        if (size != 32) return false;
        sign(input, off, len, inner, (short) 0);
        byte diff = 0;
        for (short i = 0; i < 32; i++) diff |= (byte) (inner[i] ^ tag[(short) (target + i)]);
        return diff == 0;
    }

    void clear() {
        digest.reset();
        Util.arrayFillNonAtomic(innerPad, (short) 0, (short) 64, (byte) 0);
        Util.arrayFillNonAtomic(inner, (short) 0, (short) 32, (byte) 0);
    }
}
