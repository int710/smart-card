package locker;

import javacard.framework.*;
import javacard.security.*;

import javacardx.crypto.Cipher;

final class CardIdentity {
    static byte phase;
    private KeyPair pair;
    private Cipher rsa;
    private Signature nativeSignature;
    private byte[] signature;
    private MessageDigest sha;
    private byte[] work, intent, signedRevision;
    private boolean[] ready;
    // Tiền tố DigestInfo SHA-256 chuẩn cho nhánh tương thích PKCS#1 v1.5.
    private static final byte[] DER = {
        (byte) 0x30,
        (byte) 0x31,
        (byte) 0x30,
        (byte) 0x0D,
        (byte) 0x06,
        (byte) 0x09,
        (byte) 0x60,
        (byte) 0x86,
        (byte) 0x48,
        (byte) 0x01,
        (byte) 0x65,
        (byte) 0x03,
        (byte) 0x04,
        (byte) 0x02,
        (byte) 0x01,
        (byte) 0x05,
        (byte) 0x00,
        (byte) 0x04,
        (byte) 0x20
    };

    CardIdentity() {
        phase = 1;
        pair = new KeyPair(KeyPair.ALG_RSA, KeyBuilder.LENGTH_RSA_2048);
        phase = 2;
        pair.genKeyPair();
        phase = 3;
        // Mã 40 là RSA-SHA256-PKCS1; giữ khả năng build với API Java Card 2.2.2.
        try {
            nativeSignature = Signature.getInstance((byte) 40, false);
        } catch (CryptoException e) {
            if (e.getReason() != CryptoException.NO_SUCH_ALGORITHM) throw e;
        }
        if (nativeSignature == null) rsa = Cipher.getInstance(Cipher.ALG_RSA_NOPAD, false);
        phase = 4;
        sha = MessageDigest.getInstance(MessageDigest.ALG_SHA_256, false);
        phase = 5;
        // Chỉ chứa thông điệp/chữ ký công khai; giữ persistent để phù hợp RAM JCVM.
        work = new byte[544];
        signature = new byte[256];
        phase = 6;
        signedRevision = JCSystem.makeTransientByteArray((short) 4, JCSystem.CLEAR_ON_DESELECT);
        intent = JCSystem.makeTransientByteArray((short) 5, JCSystem.CLEAR_ON_DESELECT);
        ready = JCSystem.makeTransientBooleanArray((short) 1, JCSystem.CLEAR_ON_DESELECT);
    }

    void publicKey(APDU apdu) {
        byte p = apdu.getBuffer()[ISO7816.OFFSET_P1];
        short n;
        if (p == 0) n = ((RSAPublicKey) pair.getPublic()).getModulus(work, (short) 0);
        else if (p == 1) n = ((RSAPublicKey) pair.getPublic()).getExponent(work, (short) 0);
        else {
            ISOException.throwIt(ISO7816.SW_INCORRECT_P1P2);
            return;
        }
        apdu.setOutgoing();
        apdu.setOutgoingLength(n);
        apdu.sendBytesLong(work, (short) 0, n);
    }

    void sign(APDU apdu, byte[] id, short idLength, byte[] revision, short len) {
        if (len != 37) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        byte[] buf = apdu.getBuffer();
        ready[0] = false;
        Util.arrayCopyNonAtomic(buf, ISO7816.OFFSET_CDATA, intent, (short) 0, (short) 5);
        work[256] = 0x53;
        work[257] = 0x4C;
        work[258] = (byte) (idLength == 20 ? 0x35 : 0x34);
        work[259] = 0;
        Util.arrayCopyNonAtomic(id, (short) 0, work, (short) 260, idLength);
        Util.arrayCopyNonAtomic(revision, (short) 0, work, (short) (260 + idLength), (short) 4);
        Util.arrayCopyNonAtomic(
                buf, ISO7816.OFFSET_CDATA, work, (short) (264 + idLength), (short) 37);
        short messageLength = (short) (45 + idLength);
        if (nativeSignature != null) {
            phase = 7;
            nativeSignature.init(pair.getPrivate(), Signature.MODE_SIGN);
            phase = 8;
            nativeSignature.sign(work, (short) 256, messageLength, signature, (short) 0);
        } else {
            sha.doFinal(work, (short) 256, messageLength, work, (short) 512);
            work[0] = 0;
            work[1] = 1;
            Util.arrayFillNonAtomic(work, (short) 2, (short) 202, (byte) 0xFF);
            work[204] = 0;
            Util.arrayCopyNonAtomic(DER, (short) 0, work, (short) 205, (short) 19);
            Util.arrayCopyNonAtomic(work, (short) 512, work, (short) 224, (short) 32);
            phase = 7;
            rsa.init(pair.getPrivate(), Cipher.MODE_DECRYPT);
            phase = 8;
            short signatureLength = rsa.doFinal(work, (short) 0, (short) 256, signature, (short) 0);
            if (signatureLength < 256) {
                Util.arrayCopyNonAtomic(
                        signature,
                        (short) 0,
                        signature,
                        (short) (256 - signatureLength),
                        signatureLength);
                Util.arrayFillNonAtomic(
                        signature, (short) 0, (short) (256 - signatureLength), (byte) 0);
            }
        }
        phase = 9;
        Util.arrayCopyNonAtomic(revision, (short) 0, signedRevision, (short) 0, (short) 4);
        ready[0] = intent[0] != 0;
        apdu.setOutgoing();
        apdu.setOutgoingLength((short) 256);
        apdu.sendBytesLong(signature, (short) 0, (short) 256);
    }

    void consume(byte op, byte[] amount, short off, byte[] revision) {
        boolean valid =
                ready[0]
                        && Util.arrayCompare(
                                        signedRevision, (short) 0, revision, (short) 0, (short) 4)
                                == 0
                        && intent[0] == op
                        && Util.arrayCompare(intent, (short) 1, amount, off, (short) 4) == 0;
        ready[0] = false;
        if (!valid) ISOException.throwIt(ISO7816.SW_SECURITY_STATUS_NOT_SATISFIED);
    }

    void clear() {
        ready[0] = false;
    }
}
