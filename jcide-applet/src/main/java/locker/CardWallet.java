package locker;

import javacard.framework.*;

/** Số dư và revision được commit cùng nhau; không cấp phát bộ nhớ trong process(). */
final class CardWallet {
    private static final short SW_INSUFFICIENT = (short) 0x6901;
    private final CardIdentity identity;
    private final CardVault vault;
    private final byte[] cardRevision;
    private byte[] balance, balanceStore, tmp, res;
    private byte balanceBank;
    private boolean balanceReady;

    CardWallet(CardVault vault, CardIdentity identity, byte[] revision) {
        this.vault = vault;
        this.identity = identity;
        cardRevision = revision;
        balance = JCSystem.makeTransientByteArray((short) 4, JCSystem.CLEAR_ON_DESELECT);
        balanceStore = new byte[128];
        tmp = JCSystem.makeTransientByteArray((short) 4, JCSystem.CLEAR_ON_DESELECT);
        res = JCSystem.makeTransientByteArray((short) 4, JCSystem.CLEAR_ON_DESELECT);
    }

    private short recv(APDU apdu) {
        return CardProtocol.receive(apdu);
    }

    private void incrementRevision() {
        CardProtocol.incrementRevision(cardRevision);
    }

    void clear() {
        Util.arrayFillNonAtomic(balance, (short) 0, (short) 4, (byte) 0);
        Util.arrayFillNonAtomic(tmp, (short) 0, (short) 4, (byte) 0);
        Util.arrayFillNonAtomic(res, (short) 0, (short) 4, (byte) 0);
    }

    private void readAmount(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        short len = recv(apdu);
        if (len != 4) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        byte nonzero = 0;
        for (short i = 0; i < 4; i++) nonzero |= buf[(short) (ISO7816.OFFSET_CDATA + i)];
        if (nonzero == 0) ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        identity.consume(buf[ISO7816.OFFSET_INS], buf, ISO7816.OFFSET_CDATA, cardRevision);
        Util.arrayCopy(buf, ISO7816.OFFSET_CDATA, tmp, (short) 0, (short) 4);
    }

    void topup(APDU apdu) {
        readAmount(apdu);
        loadBalance();
        short carry = 0;
        for (short i = 3; i >= 0; i--) {
            short s = (short) ((balance[i] & 0xFF) + (tmp[i] & 0xFF) + carry);
            tmp[i] = (byte) s;
            carry = (short) (s >> 8);
        }
        if (carry != 0) ISOException.throwIt(ISO7816.SW_WRONG_DATA); // tràn số
        commitBalance(tmp);
    }

    void pay(APDU apdu) {
        readAmount(apdu);
        loadBalance();
        for (short i = 0; i < 4; i++) { // balance >= amount ?
            short b = (short) (balance[i] & 0xFF), a = (short) (tmp[i] & 0xFF);
            if (b > a) break;
            if (b < a) ISOException.throwIt(SW_INSUFFICIENT);
        }
        short borrow = 0;
        for (short i = 3; i >= 0; i--) {
            short d = (short) ((balance[i] & 0xFF) - (tmp[i] & 0xFF) - borrow);
            borrow = (short) (d < 0 ? 1 : 0);
            res[i] = (byte) d;
        }
        commitBalance(res);
    }

    private void loadBalance() {
        if (balanceReady)
            vault.open(
                    (byte) 3,
                    (short) 0,
                    balanceStore,
                    (short) (balanceBank * 64),
                    (short) 4,
                    balance,
                    (short) 0);
        else Util.arrayFillNonAtomic(balance, (short) 0, (short) 4, (byte) 0);
    }

    private void commitBalance(byte[] result) {
        byte next = (byte) (1 - balanceBank);
        // Ghi bản mã vào bank phụ trước; transaction chỉ đổi con trỏ và revision.
        vault.seal(
                (byte) 3,
                (short) 0,
                result,
                (short) 0,
                (short) 4,
                balanceStore,
                (short) (next * 64));
        JCSystem.beginTransaction();
        balanceBank = next;
        balanceReady = true;
        incrementRevision();
        JCSystem.commitTransaction();
    }

    void getBalance(APDU apdu) {
        loadBalance();
        byte[] buf = apdu.getBuffer();
        Util.arrayCopy(balance, (short) 0, buf, (short) 0, (short) 4);
        apdu.setOutgoingAndSend((short) 0, (short) 4);
    }
}
