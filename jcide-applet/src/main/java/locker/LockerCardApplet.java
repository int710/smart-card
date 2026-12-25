package locker;

import javacard.framework.*;
import javacard.security.CryptoException;

/** Applet thẻ tủ đồ thông minh – giao thức 5, dữ liệu AES-CBC + HMAC, định danh RSA-2048. */
public class LockerCardApplet extends Applet {

    private static final byte CLA_LOCKER = (byte) 0x80;
    private static final byte INS_INITIAL_PIN_CHANGE = 0x01,
            INS_VERIFY = 0x02,
            INS_CHANGE_PIN = 0x03,
            INS_PIN_STATE = 0x04,
            INS_LOGOUT = 0x05,
            INS_CARD_ID = 0x06,
            INS_CARD_REVISION = 0x07,
            INS_PRE_PERSONALIZE = 0x08,
            INS_LIFECYCLE_STATE = 0x09,
            INS_ADMIN_AUTH = 0x0A,
            INS_ADMIN_ACTION = 0x0B,
            INS_PUBLIC_KEY = 0x0C,
            INS_PROOF = 0x0E,
            INS_PROTOCOL = 0x0D,
            INS_WRITE_INFO = 0x10,
            INS_READ_INFO = 0x11,
            INS_WRITE_PHOTO = 0x12,
            INS_READ_PHOTO = 0x13,
            INS_WRITE_EXT = 0x14,
            INS_READ_EXT = 0x15,
            INS_UPDATE_CONTACT = 0x16,
            INS_TOPUP = 0x20,
            INS_PAY = 0x21,
            INS_BALANCE = 0x22;
    private static final byte PIN_TRY_LIMIT = 3, PIN_MAX = 8, PIN_MIN = 4;
    private static final short SW_LOCKED = (short) 0x6983;

    private OwnerPIN pin;
    private OwnerPIN managementKey;
    private boolean managementReady = false;
    private byte resumeState = CardProtocol.PIN_CHANGE_REQUIRED;
    private boolean pinChangeRequired = false;
    private boolean pinCreated = false;
    private byte lifecycleState = CardProtocol.BLANK;
    private boolean coreLocked = false;
    private CardVault vault;
    private CardIdentity identity;
    private CardData data;
    private CardWallet wallet;
    private boolean[] txAuth;
    private byte[] cardId; // Mã ASCII KIOSKyyyyMMddNNNNNNN, chỉ ghi lúc cấp phát.
    private byte[] cardRevision;

    private byte initStage;
    private short initError;
    private byte initErrorKind;
    private boolean initialized;
    private short initialRam;

    private LockerCardApplet() {
        initialRam = JCSystem.getAvailableMemory(JCSystem.MEMORY_TYPE_TRANSIENT_DESELECT);
        // Thiếu tài nguyên thì để install thất bại; không đăng ký applet khởi tạo dở.
        initialize();
        initialized = true;
    }

    private void initialize() {
        pin = new OwnerPIN(PIN_TRY_LIMIT, PIN_MAX);
        managementKey = new OwnerPIN((byte) 5, (byte) 16);
        initStage = 1;
        vault = new CardVault();
        initStage = 2;
        identity = new CardIdentity();
        initStage = 3;
        cardRevision = new byte[4];
        cardId = new byte[20];
        txAuth = JCSystem.makeTransientBooleanArray((short) 1, JCSystem.CLEAR_ON_DESELECT);
        data = new CardData(vault, cardRevision);
        wallet = new CardWallet(vault, identity, cardRevision);
    }

    public static void install(byte[] bArray, short bOffset, byte bLength) {
        LockerCardApplet a = new LockerCardApplet();
        if (bLength == 0) {
            a.register();
            return;
        }
        byte aidLen = bArray[bOffset]; // giống mẫu trong tài liệu: AID đăng ký với JCRE
        if (aidLen != 0
                && (aidLen < 5
                        || aidLen > 16
                        || (short) ((aidLen & 0xFF) + 1) > (short) (bLength & 0xFF)))
            ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        if (aidLen == 0) a.register();
        else a.register(bArray, (short) (bOffset + 1), aidLen);
    }

    /** Bỏ chọn applet (chọn applet khác) thì hủy phiên PIN. */
    public void deselect() {
        if (!initialized) return;
        pin.reset();
        managementKey.reset();
        clearSession();
    }

    public void process(APDU apdu) {
        if (selectingApplet()) return;
        byte[] buf = apdu.getBuffer();
        if (buf[ISO7816.OFFSET_INS] == (byte) 0x0F && buf[ISO7816.OFFSET_CLA] == CLA_LOCKER) {
            buf[0] = (byte) (initialized ? 1 : -initErrorKind);
            buf[1] = initStage;
            Util.setShort(buf, (short) 2, initError);
            Util.setShort(buf, (short) 4, initialRam);
            Util.setShort(
                    buf,
                    (short) 6,
                    JCSystem.getAvailableMemory(JCSystem.MEMORY_TYPE_TRANSIENT_DESELECT));
            apdu.setOutgoingAndSend((short) 0, (short) 8);
            return;
        }
        if (!initialized) ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
        if (buf[ISO7816.OFFSET_CLA] != CLA_LOCKER)
            ISOException.throwIt(ISO7816.SW_CLA_NOT_SUPPORTED);

        switch (buf[ISO7816.OFFSET_INS]) {
            case INS_PROTOCOL:
                buf[0] = CardProtocol.VERSION;
                buf[1] = 0;
                apdu.setOutgoingAndSend((short) 0, (short) 2);
                break;
            case INS_PUBLIC_KEY:
                identity.publicKey(apdu);
                break;
            case INS_PROOF:
                short proofLen = recv(apdu);
                byte operation = buf[ISO7816.OFFSET_CDATA];
                if (operation != 0) {
                    if (operation != INS_TOPUP && operation != INS_PAY)
                        ISOException.throwIt(ISO7816.SW_WRONG_DATA);
                    requirePin();
                    requireTx();
                }
                try {
                    identity.sign(apdu, cardId, (short) 20, cardRevision, proofLen);
                } catch (CryptoException e) {
                    initError = e.getReason();
                    initErrorKind = 1;
                    initStage = (byte) (20 + CardIdentity.phase);
                    ISOException.throwIt((short) 0x6984);
                } catch (SystemException e) {
                    initError = e.getReason();
                    initErrorKind = 2;
                    initStage = (byte) (20 + CardIdentity.phase);
                    ISOException.throwIt((short) 0x6984);
                }
                break;
            case INS_ADMIN_AUTH:
                verifyManagement(apdu);
                break;
            case INS_ADMIN_ACTION:
                try {
                    manage(apdu);
                } finally {
                    managementKey.reset();
                    closePinSession();
                }
                break;
            case INS_INITIAL_PIN_CHANGE:
                try {
                    changeInitialPin(apdu);
                } finally {
                    closePinSession();
                }
                break;
            case INS_VERIFY:
                try {
                    verifyPin(apdu);
                } catch (RuntimeException error) {
                    closePinSession();
                    throw error;
                }
                break;
            case INS_CHANGE_PIN:
                try {
                    changePin(apdu);
                } finally {
                    closePinSession();
                }
                break;
            case INS_PIN_STATE:
                buf[0] = pin.getTriesRemaining();
                buf[1] = (byte) (pinCreated ? 1 : 0);
                buf[2] = (byte) (pin.isValidated() ? 1 : 0);
                buf[3] = (byte) (txAuth[0] ? 1 : 0);
                buf[4] = (byte) (pinChangeRequired ? 1 : 0);
                apdu.setOutgoingAndSend((short) 0, (short) 5);
                break;
            case INS_LOGOUT:
                pin.reset();
                managementKey.reset();
                clearSession();
                break;
            case INS_CARD_ID:
                Util.arrayCopy(cardId, (short) 0, buf, (short) 0, (short) 20);
                apdu.setOutgoingAndSend((short) 0, (short) 20);
                break;
            case INS_CARD_REVISION:
                Util.arrayCopy(cardRevision, (short) 0, buf, (short) 0, (short) 4);
                apdu.setOutgoingAndSend((short) 0, (short) 4);
                break;
            case INS_PRE_PERSONALIZE:
                prePersonalize(apdu);
                break;
            case INS_LIFECYCLE_STATE:
                buf[0] = lifecycleState;
                buf[1] = (byte) (coreLocked ? 1 : 0);
                apdu.setOutgoingAndSend((short) 0, (short) 2);
                break;
            case INS_WRITE_INFO:
                requirePin();
                data.writeInfo(apdu);
                break;
            case INS_READ_INFO:
                requirePin();
                data.readInfo(apdu);
                break;
            case INS_WRITE_PHOTO:
                requirePin();
                data.writePhoto(apdu);
                break;
            case INS_READ_PHOTO:
                requirePin();
                data.readPhoto(apdu);
                break;
            case INS_WRITE_EXT:
                requirePin();
                data.writeExt(apdu);
                break;
            case INS_UPDATE_CONTACT:
                requirePin();
                data.updateContact(apdu);
                break;
            case INS_READ_EXT:
                requirePin();
                data.readExt(apdu);
                break;
            case INS_TOPUP:
                requirePin();
                requireTx();
                wallet.topup(apdu);
                txAuth[0] = false;
                break;
            case INS_PAY:
                requirePin();
                requireTx();
                wallet.pay(apdu);
                txAuth[0] = false;
                break;
            case INS_BALANCE:
                requirePin();
                wallet.getBalance(apdu);
                break;
            default:
                ISOException.throwIt(ISO7816.SW_INS_NOT_SUPPORTED);
        }
    }

    /** Nhận dữ liệu lệnh và kiểm tra nhận đủ Lc byte (bộ đệm APDU tối thiểu 133 byte). */
    private short recv(APDU apdu) {
        return CardProtocol.receive(apdu);
    }

    // ---------- PIN ----------
    private void requirePin() {
        if (lifecycleState != CardProtocol.ACTIVE || !coreLocked)
            ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
        if (pin.getTriesRemaining() == 0) ISOException.throwIt(SW_LOCKED);
        if (!pin.isValidated()) ISOException.throwIt(ISO7816.SW_SECURITY_STATUS_NOT_SATISFIED);
    }

    /**
     * Mỗi giao dịch nạp/trả phải đi sau một lần xác thực PIN riêng (cờ bị xóa sau khi giao dịch
     * thành công).
     */
    private void requireTx() {
        if (!txAuth[0]) ISOException.throwIt(ISO7816.SW_SECURITY_STATUS_NOT_SATISFIED);
    }

    private void validateDigits(byte[] buf, short off, short len) {
        if (len < PIN_MIN || len > PIN_MAX) ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        for (short i = 0; i < len; i++) {
            byte digit = buf[(short) (off + i)];
            if (digit < (byte) '0' || digit > (byte) '9')
                ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        }
    }

    private void changeInitialPin(APDU apdu) {
        if (!pinCreated
                || lifecycleState != CardProtocol.PIN_CHANGE_REQUIRED
                || !coreLocked
                || !pinChangeRequired) ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
        byte[] buf = apdu.getBuffer();
        short len = recv(apdu);
        if (len < (short) (6 + PIN_MIN) || len > (short) (6 + PIN_MAX))
            ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        short pinOff = (short) (ISO7816.OFFSET_CDATA + 6);
        validateDigits(buf, pinOff, (short) (len - 6));
        if (len == 12 && Util.arrayCompare(buf, ISO7816.OFFSET_CDATA, buf, pinOff, (short) 6) == 0)
            ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        if (pin.getTriesRemaining() == 0) ISOException.throwIt(SW_LOCKED);
        if (!pin.check(buf, ISO7816.OFFSET_CDATA, (byte) 6)) {
            if (pin.getTriesRemaining() == 0) ISOException.throwIt(SW_LOCKED);
            ISOException.throwIt((short) (0x63C0 | pin.getTriesRemaining()));
        }
        JCSystem.beginTransaction();
        vault.unlock(buf, ISO7816.OFFSET_CDATA, (short) 6);
        vault.setPin(buf, pinOff, (short) (len - 6));
        pin.update(buf, pinOff, (byte) (len - 6));
        pinCreated = true;
        pinChangeRequired = false;
        lifecycleState = CardProtocol.ACTIVE;
        incrementRevision();
        JCSystem.commitTransaction();
    }

    private void checkOrFail(byte[] buf, short off, short len) {
        clearSession(); // mọi lần kiểm tra PIN đều thu hồi quyền giao dịch cũ
        if (pin.getTriesRemaining() == 0) ISOException.throwIt(SW_LOCKED);
        if (!pin.check(buf, off, (byte) len)) {
            if (pin.getTriesRemaining() == 0) ISOException.throwIt(SW_LOCKED);
            ISOException.throwIt((short) (0x63C0 | pin.getTriesRemaining()));
        }
    }

    private void verifyPin(APDU apdu) {
        if (!pinCreated || lifecycleState != CardProtocol.ACTIVE || !coreLocked)
            ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
        byte[] buf = apdu.getBuffer();
        short len = recv(apdu);
        validateDigits(buf, ISO7816.OFFSET_CDATA, len);
        checkOrFail(buf, ISO7816.OFFSET_CDATA, len);
        vault.unlock(buf, ISO7816.OFFSET_CDATA, len);
        txAuth[0] = true; // chỉ lệnh VERIFY (INS 02) mới cấp quyền cho một giao dịch
    }

    private void changePin(APDU apdu) {
        if (!pinCreated || lifecycleState != CardProtocol.ACTIVE || !coreLocked)
            ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
        byte[] buf = apdu.getBuffer();
        short len = recv(apdu);
        if (len < 1) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        short oldLen = (short) (buf[ISO7816.OFFSET_CDATA] & 0xFF);
        short newLen = (short) (len - 1 - oldLen);
        if (oldLen < PIN_MIN || oldLen > PIN_MAX || newLen < PIN_MIN || newLen > PIN_MAX)
            ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        short oldOff = (short) (ISO7816.OFFSET_CDATA + 1);
        short newOff = (short) (oldOff + oldLen);
        validateDigits(buf, oldOff, oldLen);
        validateDigits(buf, newOff, newLen);
        checkOrFail(buf, oldOff, oldLen);
        if (oldLen == newLen && Util.arrayCompare(buf, oldOff, buf, newOff, oldLen) == 0)
            ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        vault.unlock(buf, oldOff, oldLen);
        JCSystem.beginTransaction();
        vault.setPin(buf, newOff, newLen);
        pin.update(buf, newOff, (byte) newLen);
        incrementRevision();
        JCSystem.commitTransaction();
    }

    // ---------- Cấp phát và quản trị ----------
    private void prePersonalize(APDU apdu) {
        if (coreLocked) ISOException.throwIt(ISO7816.SW_SECURITY_STATUS_NOT_SATISFIED);
        byte[] buf = apdu.getBuffer();
        byte p1 = buf[ISO7816.OFFSET_P1];
        if (p1 == (byte) 0x00) {
            short len = recv(apdu);
            if (len != 20) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
            CardProtocol.validateCardId(buf, ISO7816.OFFSET_CDATA);
            JCSystem.beginTransaction();
            Util.arrayCopy(buf, ISO7816.OFFSET_CDATA, cardId, (short) 0, len);
            incrementRevision();
            JCSystem.commitTransaction();
            return;
        }
        if (p1 == (byte) 0xFD) {
            short len = recv(apdu);
            if (len != 16) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
            JCSystem.beginTransaction();
            managementKey.update(buf, ISO7816.OFFSET_CDATA, (byte) 16);
            managementReady = true;
            incrementRevision();
            JCSystem.commitTransaction();
            return;
        }
        if (p1 == (byte) 0xFE) {
            short len = recv(apdu);
            if (len != 6) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
            validateDigits(buf, ISO7816.OFFSET_CDATA, len);
            JCSystem.beginTransaction();
            setDefaultPin(buf, ISO7816.OFFSET_CDATA);
            pinChangeRequired = true;
            incrementRevision();
            JCSystem.commitTransaction();
            return;
        }
        if (p1 == (byte) 0xFF) {
            byte anyId = 0;
            for (short i = 0; i < 8; i++) anyId |= cardId[i];
            if (anyId == 0
                    || !data.hasRequiredIdentity()
                    || !pinChangeRequired
                    || !managementReady
                    || !pinCreated) ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
            JCSystem.beginTransaction();
            coreLocked = true;
            lifecycleState = CardProtocol.PIN_CHANGE_REQUIRED; // ISSUED_INACTIVE
            incrementRevision();
            JCSystem.commitTransaction();
            return;
        }
        data.writeProvisioningField(apdu);
    }

    private void verifyManagement(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        short len = recv(apdu);
        if (!coreLocked || !managementReady)
            ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
        if (len != 16) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        if (managementKey.getTriesRemaining() == 0) ISOException.throwIt(SW_LOCKED);
        if (!managementKey.check(buf, ISO7816.OFFSET_CDATA, (byte) 16))
            ISOException.throwIt(ISO7816.SW_SECURITY_STATUS_NOT_SATISFIED);
    }

    /** Một thao tác quản trị mỗi lần xác thực; không xóa định danh, hồ sơ hoặc số dư. */
    private void manage(APDU apdu) {
        if (!managementKey.isValidated())
            ISOException.throwIt(ISO7816.SW_SECURITY_STATUS_NOT_SATISFIED);
        byte[] buf = apdu.getBuffer();
        byte action = buf[ISO7816.OFFSET_P1];
        if (action < 1 || action > 5) ISOException.throwIt(ISO7816.SW_INCORRECT_P1P2);
        if (action == 1) {
            if (lifecycleState == CardProtocol.REVOKED)
                ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
            short len = recv(apdu);
            if (len != 6) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
            validateDigits(buf, ISO7816.OFFSET_CDATA, len);
            JCSystem.beginTransaction();
            setDefaultPin(buf, ISO7816.OFFSET_CDATA);
            pinChangeRequired = true;
            pinCreated = true;
            lifecycleState = CardProtocol.PIN_CHANGE_REQUIRED;
            resumeState = CardProtocol.PIN_CHANGE_REQUIRED;
            incrementRevision();
            JCSystem.commitTransaction();
            pin.resetAndUnblock();
        } else {
            if (action == 2
                    && lifecycleState != CardProtocol.PIN_CHANGE_REQUIRED
                    && lifecycleState != CardProtocol.ACTIVE)
                ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
            if (action == 3 && lifecycleState != CardProtocol.LOCKED)
                ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
            if (action == 4 && lifecycleState == CardProtocol.REVOKED)
                ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
            if (action == 5 && lifecycleState != CardProtocol.REVOKED)
                ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
            JCSystem.beginTransaction();
            if (action == 2) {
                resumeState = lifecycleState;
                lifecycleState = CardProtocol.LOCKED;
            } else if (action == 3) lifecycleState = resumeState;
            else if (action == 4) {
                if (lifecycleState == CardProtocol.PIN_CHANGE_REQUIRED
                        || lifecycleState == CardProtocol.ACTIVE) resumeState = lifecycleState;
                lifecycleState = CardProtocol.REVOKED;
            } else if (action == 5) lifecycleState = resumeState;
            incrementRevision();
            JCSystem.commitTransaction();
        }
        pin.reset();
        managementKey.reset();
        clearSession();
    }

    private void setDefaultPin(byte[] buffer, short offset) {
        vault.provisioningKey();
        vault.setPin(buffer, offset, (short) 6);
        pin.update(buffer, offset, (byte) 6);
        pinCreated = true;
    }

    private void closePinSession() {
        pin.reset();
        clearSession();
    }

    private void clearSession() {
        txAuth[0] = false;
        vault.clear();
        identity.clear();
        data.clear();
        wallet.clear();
    }

    private void incrementRevision() {
        CardProtocol.incrementRevision(cardRevision);
    }
}
