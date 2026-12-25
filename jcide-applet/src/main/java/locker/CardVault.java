package locker;

import javacard.framework.*;
import javacard.security.*;

import javacardx.crypto.Cipher;

/** Master key ngẫu nhiên; PIN chỉ bọc khóa, đổi PIN không mã hóa lại dữ liệu. */
final class CardVault {
    static byte phase;
    // Tham số phòng lab có kiểm thử đối chiếu JCE; không tự hạ vòng lặp khi chạy chậm.
    static final short ROUNDS = 2048;
    private AESKey enc, recovery, kek;
    private Cipher cipher;
    private CardHmac mac, prf;
    private MessageDigest sha;
    private RandomData random;
    private byte[] salt, pinWrap, recoveryWrap;
    private byte[] work, raw, u, total;
    private boolean[] unlocked;

    CardVault() {
        phase = 1;
        enc =
                (AESKey)
                        KeyBuilder.buildKey(
                                KeyBuilder.TYPE_AES_TRANSIENT_DESELECT,
                                KeyBuilder.LENGTH_AES_128,
                                false);
        phase = 2;
        kek =
                (AESKey)
                        KeyBuilder.buildKey(
                                KeyBuilder.TYPE_AES_TRANSIENT_DESELECT,
                                KeyBuilder.LENGTH_AES_128,
                                false);
        phase = 3;
        recovery =
                (AESKey) KeyBuilder.buildKey(KeyBuilder.TYPE_AES, KeyBuilder.LENGTH_AES_128, false);
        phase = 6;
        cipher = Cipher.getInstance(Cipher.ALG_AES_BLOCK_128_CBC_NOPAD, false);
        phase = 9;
        sha = MessageDigest.getInstance(MessageDigest.ALG_SHA_256, false);
        phase = 7;
        mac = new CardHmac(sha);
        phase = 8;
        prf = new CardHmac(sha);
        phase = 10;
        random = RandomData.getInstance(RandomData.ALG_SECURE_RANDOM);
        salt = new byte[16];
        pinWrap = new byte[16];
        recoveryWrap = new byte[16];
        work = JCSystem.makeTransientByteArray((short) 320, JCSystem.CLEAR_ON_DESELECT);
        raw = JCSystem.makeTransientByteArray((short) 16, JCSystem.CLEAR_ON_DESELECT);
        u = JCSystem.makeTransientByteArray((short) 32, JCSystem.CLEAR_ON_DESELECT);
        total = JCSystem.makeTransientByteArray((short) 32, JCSystem.CLEAR_ON_DESELECT);
        unlocked = JCSystem.makeTransientBooleanArray((short) 1, JCSystem.CLEAR_ON_DESELECT);
        random.generateData(salt, (short) 0, (short) 16);
        random.generateData(work, (short) 0, (short) 16);
        recovery.setKey(work, (short) 0);
        random.generateData(raw, (short) 0, (short) 16);
        wrap(recovery, raw, recoveryWrap, Cipher.MODE_ENCRYPT);
        sessionKeys();
    }

    private void wrap(AESKey key, byte[] input, byte[] output, byte mode) {
        Util.arrayFillNonAtomic(work, (short) 256, (short) 16, (byte) 0);
        cipher.init(key, mode, work, (short) 256, (short) 16);
        cipher.doFinal(input, (short) 0, (short) 16, work, (short) 272);
        Util.arrayCopy(work, (short) 272, output, (short) 0, (short) 16);
    }

    private void sessionKeys() {
        // Tách khóa mã hóa và khóa MAC từ cùng master key, chỉ giữ trong RAM phiên.
        sha.reset();
        sha.update(raw, (short) 0, (short) 16);
        work[0] = 0x45;
        sha.doFinal(work, (short) 0, (short) 1, u, (short) 0);
        enc.setKey(u, (short) 0);
        sha.reset();
        sha.update(raw, (short) 0, (short) 16);
        work[0] = 0x4D;
        sha.doFinal(work, (short) 0, (short) 1, u, (short) 0);
        mac.setKey(u, (short) 0, (short) 32);
        unlocked[0] = true;
    }

    void provisioningKey() {
        wrap(recovery, recoveryWrap, raw, Cipher.MODE_DECRYPT);
        sessionKeys();
    }

    private void derive(byte[] pin, short off, short len) {
        // PBKDF2-HMAC-SHA256: U1=PRF(PIN,salt||1), Uj=PRF(PIN,Uj-1), XOR các U.
        prf.setKey(pin, off, len);
        Util.arrayCopyNonAtomic(salt, (short) 0, work, (short) 0, (short) 16);
        Util.arrayFillNonAtomic(work, (short) 16, (short) 4, (byte) 0);
        work[19] = 1;
        prf.sign(work, (short) 0, (short) 20, u, (short) 0);
        Util.arrayCopyNonAtomic(u, (short) 0, total, (short) 0, (short) 32);
        for (short i = 1; i < ROUNDS; i++) {
            prf.sign(u, (short) 0, (short) 32, work, (short) 0);
            Util.arrayCopyNonAtomic(work, (short) 0, u, (short) 0, (short) 32);
            for (short j = 0; j < 32; j++) total[j] ^= u[j];
        }
        kek.setKey(total, (short) 0);
        prf.clear();
        Util.arrayFillNonAtomic(total, (short) 0, (short) 32, (byte) 0);
    }

    void setPin(byte[] pin, short off, short len) {
        if (!unlocked[0]) provisioningKey();
        derive(pin, off, len);
        wrap(kek, raw, pinWrap, Cipher.MODE_ENCRYPT);
        kek.clearKey();
    }

    void unlock(byte[] pin, short off, short len) {
        derive(pin, off, len);
        wrap(kek, pinWrap, raw, Cipher.MODE_DECRYPT);
        kek.clearKey();
        sessionKeys();
    }

    void clear() {
        unlocked[0] = false;
        enc.clearKey();
        mac.clear();
        kek.clearKey();
        prf.clear();
        Util.arrayFillNonAtomic(raw, (short) 0, (short) 16, (byte) 0);
        Util.arrayFillNonAtomic(work, (short) 0, (short) 320, (byte) 0);
        Util.arrayFillNonAtomic(u, (short) 0, (short) 32, (byte) 0);
        Util.arrayFillNonAtomic(total, (short) 0, (short) 32, (byte) 0);
    }

    private void requireKey() {
        if (!unlocked[0]) ISOException.throwIt(ISO7816.SW_SECURITY_STATUS_NOT_SATISFIED);
    }

    private short padded(short len) {
        return (short) ((len / 16 + 1) * 16);
    }

    byte[] buffer() {
        return work;
    }

    private void context(byte type, short index, short len) {
        work[304] = type;
        Util.setShort(work, (short) 305, index);
        Util.setShort(work, (short) 307, len);
        mac.start();
        mac.update(work, (short) 304, (short) 5);
    }

    void seal(
            byte type,
            short index,
            byte[] plain,
            short off,
            short len,
            byte[] store,
            short target) {
        requireKey();
        short p = padded(len);
        Util.arrayCopyNonAtomic(plain, off, work, (short) 0, len);
        Util.arrayFillNonAtomic(work, len, (short) (p - len), (byte) (p - len));
        random.generateData(work, (short) 256, (short) 16);
        Util.arrayCopyNonAtomic(work, (short) 256, store, target, (short) 16);
        cipher.init(enc, Cipher.MODE_ENCRYPT, work, (short) 256, (short) 16);
        // Chỉ ghi bank chưa dùng, không cần đưa cả ảnh vào vùng đệm transaction.
        cipher.doFinal(work, (short) 0, p, store, (short) (target + 16));
        context(type, index, len);
        mac.sign(store, target, (short) (16 + p), work, (short) 272);
        Util.arrayCopyNonAtomic(work, (short) 272, store, (short) (target + 16 + p), (short) 32);
        Util.arrayFillNonAtomic(work, (short) 0, p, (byte) 0);
    }

    void open(
            byte type,
            short index,
            byte[] store,
            short source,
            short len,
            byte[] output,
            short off) {
        requireKey();
        short p = padded(len);
        context(type, index, len);
        if (!mac.verify(
                store, source, (short) (16 + p), store, (short) (source + 16 + p), (short) 32))
            ISOException.throwIt((short) 0x6984);
        cipher.init(enc, Cipher.MODE_DECRYPT, store, source, (short) 16);
        cipher.doFinal(store, (short) (source + 16), p, work, (short) 0);
        for (short i = len; i < p; i++)
            if (work[i] != (byte) (p - len)) ISOException.throwIt((short) 0x6984);
        Util.arrayCopyNonAtomic(work, (short) 0, output, off, len);
        Util.arrayFillNonAtomic(work, (short) 0, p, (byte) 0);
    }
}
