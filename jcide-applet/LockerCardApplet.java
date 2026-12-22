package locker;

import javacard.framework.*;
import javacard.security.MessageDigest;
import javacard.security.CryptoException;

/** Applet thẻ tủ đồ thông minh – giao thức 4, dữ liệu AES-CBC + HMAC, định danh RSA-2048. */
public class LockerCardApplet extends Applet {

    private static final byte CLA_LOCKER = (byte) 0x80;
    private static final byte INS_CREATE_PIN = 0x01, INS_VERIFY = 0x02,
            INS_CHANGE_PIN = 0x03, INS_PIN_STATE = 0x04, INS_LOGOUT = 0x05, INS_CARD_ID = 0x06,
            INS_CARD_REVISION = 0x07, INS_PRE_PERSONALIZE = 0x08, INS_LIFECYCLE_STATE = 0x09,
            INS_ADMIN_AUTH = 0x0A, INS_ADMIN_ACTION = 0x0B, INS_PUBLIC_KEY = 0x0C, INS_PROOF = 0x0E, INS_PROTOCOL = 0x0D,
            INS_WRITE_INFO = 0x10, INS_READ_INFO = 0x11,
            INS_WRITE_PHOTO = 0x12, INS_READ_PHOTO = 0x13,
            INS_WRITE_EXT = 0x14, INS_READ_EXT = 0x15, INS_UPDATE_CONTACT = 0x16,
            INS_TOPUP = 0x20, INS_PAY = 0x21, INS_BALANCE = 0x22;

    private static final byte PIN_TRY_LIMIT = 3, PIN_MAX = 8, PIN_MIN = 4;
    private static final short PHOTO_MAX = 4096;
    private static final short SW_LOCKED = (short) 0x6983;
    private static final short SW_INSUFFICIENT = (short) 0x6901;

    // Các trường hồ sơ nằm trong MỘT mảng phẳng `info` (Java Card 2.2.2 không có mảng nhiều chiều).
    // 1=maND(16) 2=hoten(64) 3=ngaysinh(10) 4=quequan(64)
    private static final short INFO_SIZE = 154;

    private static short fieldMax(byte f) {
        switch (f) { case 1: return 16; case 2: return 64; case 3: return 10; case 4: return 64; default: return 0; }
    }

    private static short fieldOff(byte f) {
        switch (f) { case 1: return 0; case 2: return 16; case 3: return 80; case 4: return 90; default: return 0; }
    }

    // Thông tin liên hệ: 5=phone(32), 6=email(64). Không hỗ trợ field 7/8.
    private static final short EXT_SIZE = 96;
    private static short extMax(byte f) {
        switch (f) { case 5: return 32; case 6: return 64; default: return 0; }
    }
    private static short extOff(byte f) {
        switch (f) { case 5: return 154; case 6: return 186; default: return 0; }
    }

    private OwnerPIN pin;
    private OwnerPIN activationCode;
    private OwnerPIN managementKey;
    private boolean managementReady = false;
    private byte resumeState = 1;
    private boolean activationReady = false;
    private boolean pinCreated = false;
    private byte lifecycleState = 0; // 0=PRE_PERSONALIZED, 1=ISSUED_INACTIVE, 2=ACTIVE
    private boolean coreLocked = false;
    private byte[] info;
    private short[] infoLen;
    private byte[] extInfo;
    private short[] extInfoLen;
    private CardVault vault;
    private CardIdentity identity;
    private byte[] profilePlain, profileStore, contactCommand;
    private byte profileBank;
    private boolean profileReady;
    private byte[] photo;
    private byte photoBank;
    private short[] photoStage;
    private MessageDigest photoHash;
    private byte[] photoDigest;
    private static final short PHOTO_CHUNK=128, PHOTO_RECORD=192, PHOTO_BANK=6144;
    private short photoLen = 0;
    private byte[] balance;   // 4 byte big-endian, không dấu
    private byte[] tmp;      // số tiền gửi xuống (tạm thời)
    private boolean[] txAuth;   // cờ tạm thời: PIN vừa được xác thực, cho phép ĐÚNG MỘT giao dịch nạp/trả
    private byte[] res;      // kết quả cộng/trừ trước khi ghi vào balance (tạm thời)
    private byte[] cardId;      // mã thẻ 8 byte, sinh ngẫu nhiên lúc cài applet, đọc không cần PIN
    private byte[] cardRevision;

    private byte initStage;
    private short initError;
    private byte initErrorKind;
    private boolean initialized;
    private short initialRam;
    private LockerCardApplet() {
        initialRam=JCSystem.getAvailableMemory(JCSystem.MEMORY_TYPE_TRANSIENT_DESELECT);
        try { initialize();initialized=true; }
        catch(CryptoException e) {initError=e.getReason();initErrorKind=1;failureStage();}
        catch(SystemException e) {initError=e.getReason();initErrorKind=2;failureStage();}
        catch(CardRuntimeException e) {initError=e.getReason();initErrorKind=3;failureStage();}
    }
    private void failureStage() {
        if(initStage==1)initStage=(byte)(10+CardVault.phase);
        else if(initStage==2)initStage=(byte)(20+CardIdentity.phase);
    }
    private void initialize() {
        pin = new OwnerPIN(PIN_TRY_LIMIT, PIN_MAX);
        activationCode = new OwnerPIN(PIN_TRY_LIMIT, (byte)6);
        managementKey = new OwnerPIN((byte)5, (byte)16);
        initStage=1;vault=new CardVault();initStage=2;identity=new CardIdentity();initStage=3;
        profilePlain=JCSystem.makeTransientByteArray((short)250,JCSystem.CLEAR_ON_DESELECT);
        profileStore=new byte[640];
        contactCommand=vault.buffer();
        info = profilePlain;
        infoLen = new short[5];
        extInfo = profilePlain;
        extInfoLen = new short[7];
        photo = new byte[(short)(PHOTO_BANK*2)];
        photoStage=JCSystem.makeTransientShortArray((short)3,JCSystem.CLEAR_ON_DESELECT);
        photoHash=MessageDigest.getInstance(MessageDigest.ALG_SHA_256,false);
        photoDigest=JCSystem.makeTransientByteArray((short)32,JCSystem.CLEAR_ON_DESELECT);
        balance = new byte[4];
        tmp = JCSystem.makeTransientByteArray((short) 4, JCSystem.CLEAR_ON_DESELECT);
        res = JCSystem.makeTransientByteArray((short) 4, JCSystem.CLEAR_ON_DESELECT);
        txAuth = JCSystem.makeTransientBooleanArray((short) 1, JCSystem.CLEAR_ON_DESELECT);
        cardId = new byte[8]; // Khởi tạo trắng (0000000000000000), chỉ nhận mã thẻ khi Admin phát hành
        cardRevision = new byte[4];
    }

    public static void install(byte[] bArray, short bOffset, byte bLength) {
        LockerCardApplet a = new LockerCardApplet();
        byte aidLen = bArray[bOffset];                  // giống mẫu trong tài liệu: AID đăng ký với JCRE
        if (aidLen == 0) a.register();
        else a.register(bArray, (short) (bOffset + 1), aidLen);
    }

    /** Bỏ chọn applet (chọn applet khác) thì hủy phiên PIN. */
    public void deselect() {
        if(!initialized)return;
        pin.reset();
        activationCode.reset();
        managementKey.reset();
        clearSession();
    }

    public void process(APDU apdu) {
        if (selectingApplet()) return;
        byte[] buf = apdu.getBuffer();
        if(buf[ISO7816.OFFSET_INS]==(byte)0x0F && buf[ISO7816.OFFSET_CLA]==CLA_LOCKER) {
            buf[0]=(byte)(initialized?1:-initErrorKind);buf[1]=initStage;Util.setShort(buf,(short)2,initError);Util.setShort(buf,(short)4,initialRam);Util.setShort(buf,(short)6,JCSystem.getAvailableMemory(JCSystem.MEMORY_TYPE_TRANSIENT_DESELECT));apdu.setOutgoingAndSend((short)0,(short)8);return;
        }
        if(!initialized)ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
        if (buf[ISO7816.OFFSET_CLA] != CLA_LOCKER)
            ISOException.throwIt(ISO7816.SW_CLA_NOT_SUPPORTED);

        switch (buf[ISO7816.OFFSET_INS]) {
            case INS_PROTOCOL:
                buf[0]=4; buf[1]=0;
                apdu.setOutgoingAndSend((short)0,(short)2); break;
            case INS_PUBLIC_KEY: identity.publicKey(apdu); break;
            case INS_PROOF:
                short proofLen=recv(apdu);
                byte operation=buf[ISO7816.OFFSET_CDATA];
                if(operation!=0) {
                    if(operation!=INS_TOPUP && operation!=INS_PAY) ISOException.throwIt(ISO7816.SW_WRONG_DATA);
                    requirePin();requireTx();
                }
                try {identity.sign(apdu,cardId,cardRevision,proofLen);}
                catch(CryptoException e) {initError=e.getReason();initErrorKind=1;initStage=(byte)(20+CardIdentity.phase);ISOException.throwIt((short)0x6984);}
                catch(SystemException e) {initError=e.getReason();initErrorKind=2;initStage=(byte)(20+CardIdentity.phase);ISOException.throwIt((short)0x6984);}
                break;
            case INS_ADMIN_AUTH: verifyManagement(apdu); break;
            case INS_ADMIN_ACTION: manage(apdu); break;
            case INS_CREATE_PIN:  createPin(apdu); break;
            case INS_VERIFY:      verifyPin(apdu); break;
            case INS_CHANGE_PIN:  changePin(apdu); break;
            case INS_PIN_STATE:
                buf[0] = pinCreated ? pin.getTriesRemaining() : activationCode.getTriesRemaining();
                buf[1] = (byte) (pinCreated ? 1 : 0);
                buf[2] = (byte) (pin.isValidated() ? 1 : 0);
                buf[3] = (byte) (txAuth[0] ? 1 : 0);
                apdu.setOutgoingAndSend((short) 0, (short) 4); break;
            case INS_LOGOUT: pin.reset(); managementKey.reset(); clearSession(); break;
            case INS_CARD_ID:
                Util.arrayCopy(cardId, (short) 0, buf, (short) 0, (short) 8);
                apdu.setOutgoingAndSend((short) 0, (short) 8); break;
            case INS_CARD_REVISION:
                Util.arrayCopy(cardRevision, (short) 0, buf, (short) 0, (short) 4);
                apdu.setOutgoingAndSend((short) 0, (short) 4); break;
            case INS_PRE_PERSONALIZE: prePersonalize(apdu); break;
            case INS_LIFECYCLE_STATE:
                buf[0] = lifecycleState;
                buf[1] = (byte) (coreLocked ? 1 : 0);
                apdu.setOutgoingAndSend((short) 0, (short) 2); break;
            case INS_WRITE_INFO:  requirePin(); writeInfo(apdu); break;
            case INS_READ_INFO:   requirePin(); readInfo(apdu); break;
            case INS_WRITE_PHOTO: requirePin(); writePhoto(apdu); break;
            case INS_READ_PHOTO:  requirePin(); readPhoto(apdu); break;
            case INS_WRITE_EXT:   requirePin(); writeExt(apdu); break;
            case INS_UPDATE_CONTACT: requirePin(); updateContact(apdu); break;
            case INS_READ_EXT:    requirePin(); readExt(apdu); break;
            case INS_TOPUP:       requirePin(); requireTx(); topup(apdu); break;
            case INS_PAY:         requirePin(); requireTx(); pay(apdu); break;
            case INS_BALANCE:     requirePin(); getBalance(apdu); break;
            default: ISOException.throwIt(ISO7816.SW_INS_NOT_SUPPORTED);
        }
    }

    /** Nhận dữ liệu lệnh và kiểm tra nhận đủ Lc byte (bộ đệm APDU tối thiểu 133 byte). */
    private short recv(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        short len = apdu.setIncomingAndReceive();
        if (len != (short) (buf[ISO7816.OFFSET_LC] & 0xFF)) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        return len;
    }

    // ---------- PIN ----------
    private void requirePin() {
        if (lifecycleState != 2 || !coreLocked) ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
        if (pin.getTriesRemaining() == 0) ISOException.throwIt(SW_LOCKED);
        if (!pin.isValidated()) ISOException.throwIt(ISO7816.SW_SECURITY_STATUS_NOT_SATISFIED);
    }

    /** Mỗi giao dịch nạp/trả phải đi sau một lần xác thực PIN riêng (cờ bị xóa sau khi giao dịch thành công). */
    private void requireTx() {
        if (!txAuth[0]) ISOException.throwIt(ISO7816.SW_SECURITY_STATUS_NOT_SATISFIED);
    }

    private void validateDigits(byte[] buf, short off, short len) {
        if (len < PIN_MIN || len > PIN_MAX) ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        for (short i=0;i<len;i++) {
            byte digit = buf[(short)(off+i)];
            if (digit < (byte)'0' || digit > (byte)'9') ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        }
    }

    private void createPin(APDU apdu) {
        if (pinCreated || lifecycleState != 1 || !coreLocked || !activationReady)
            ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
        byte[] buf = apdu.getBuffer();
        short len = recv(apdu);
        if (len < (short)(6+PIN_MIN) || len > (short)(6+PIN_MAX)) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        short pinOff = (short)(ISO7816.OFFSET_CDATA+6);
        validateDigits(buf,pinOff,(short)(len-6));
        if (activationCode.getTriesRemaining()==0) ISOException.throwIt(SW_LOCKED);
        if (!activationCode.check(buf,ISO7816.OFFSET_CDATA,(byte)6)) {
            if (activationCode.getTriesRemaining()==0) ISOException.throwIt(SW_LOCKED);
            ISOException.throwIt((short)(0x63C0 | activationCode.getTriesRemaining()));
        }
        JCSystem.beginTransaction();
        vault.provisioningKey();
        vault.setPin(buf,pinOff,(short)(len-6));
        pin.update(buf, pinOff, (byte)(len-6));
        pinCreated = true;
        activationReady = false;
        lifecycleState = 2;
        incrementRevision();
        JCSystem.commitTransaction();
        activationCode.reset();
    }

    private void checkOrFail(byte[] buf, short off, short len) {
        clearSession();                          // mọi lần kiểm tra PIN đều thu hồi quyền giao dịch cũ
        if (pin.getTriesRemaining() == 0) ISOException.throwIt(SW_LOCKED);
        if (!pin.check(buf, off, (byte) len)) {
            if (pin.getTriesRemaining() == 0) ISOException.throwIt(SW_LOCKED);
            ISOException.throwIt((short) (0x63C0 | pin.getTriesRemaining()));
        }
    }

    private void verifyPin(APDU apdu) {
        if (!pinCreated || lifecycleState != 2 || !coreLocked) ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
        byte[] buf = apdu.getBuffer();
        short len = recv(apdu);
        validateDigits(buf, ISO7816.OFFSET_CDATA, len);
        checkOrFail(buf, ISO7816.OFFSET_CDATA, len);
        vault.unlock(buf,ISO7816.OFFSET_CDATA,len);
        txAuth[0] = true;                          // chỉ lệnh VERIFY (INS 02) mới cấp quyền cho một giao dịch
    }

    private void changePin(APDU apdu) {
        if (!pinCreated || lifecycleState!=2 || !coreLocked) ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
        byte[] buf = apdu.getBuffer();
        short len = recv(apdu);
        if (len < 1) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        short oldLen = (short) (buf[ISO7816.OFFSET_CDATA] & 0xFF);
        short newLen = (short) (len - 1 - oldLen);
        if (oldLen < PIN_MIN || oldLen > PIN_MAX || newLen < PIN_MIN || newLen > PIN_MAX)
            ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        short oldOff = (short)(ISO7816.OFFSET_CDATA+1);
        short newOff = (short)(oldOff+oldLen);
        validateDigits(buf,oldOff,oldLen);
        validateDigits(buf,newOff,newLen);
        checkOrFail(buf,oldOff,oldLen);
        if (oldLen==newLen && Util.arrayCompare(buf,oldOff,buf,newOff,oldLen)==0)
            ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        vault.unlock(buf,oldOff,oldLen);
        JCSystem.beginTransaction();
        vault.setPin(buf,newOff,newLen);
        pin.update(buf, newOff, (byte) newLen);
        pin.check(buf, newOff, (byte) newLen);   // giữ trạng thái đã xác thực
        incrementRevision();
        JCSystem.commitTransaction();
    }

    // ---------- Thông tin chủ thẻ ----------
    private byte fieldId(byte p1) {
        if (p1 < 1 || p1 > 4) ISOException.throwIt(ISO7816.SW_INCORRECT_P1P2);
        return p1;
    }

    private void prePersonalize(APDU apdu) {
        if (coreLocked) ISOException.throwIt(ISO7816.SW_SECURITY_STATUS_NOT_SATISFIED);
        byte[] buf = apdu.getBuffer();
        byte p1 = buf[ISO7816.OFFSET_P1];
        if (p1 == (byte) 0x00) {
            short len = recv(apdu);
            if (len != 8) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
            JCSystem.beginTransaction();
            Util.arrayCopy(buf, ISO7816.OFFSET_CDATA, cardId, (short) 0, (short) 8);
            incrementRevision();
            JCSystem.commitTransaction();
            return;
        }
        if (p1 == (byte) 0xFD) {
            short len=recv(apdu);
            if(len!=16) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
            JCSystem.beginTransaction();
            managementKey.update(buf,ISO7816.OFFSET_CDATA,(byte)16);
            managementReady=true;
            incrementRevision();
            JCSystem.commitTransaction();
            return;
        }
        if (p1 == (byte) 0xFE) {
            short len = recv(apdu);
            if (len != 6) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
            validateDigits(buf,ISO7816.OFFSET_CDATA,len);
            JCSystem.beginTransaction();
            activationCode.update(buf,ISO7816.OFFSET_CDATA,(byte)6);
            activationReady = true;
            incrementRevision();
            JCSystem.commitTransaction();
            return;
        }
        if (p1 == (byte) 0xFF) {
            byte anyId=0;
            for(short i=0;i<8;i++) anyId |= cardId[i];
            if (anyId==0 || infoLen[1]==0 || infoLen[2]==0 || !activationReady || !managementReady || pinCreated)
                ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
            JCSystem.beginTransaction();
            coreLocked = true;
            lifecycleState = 1; // ISSUED_INACTIVE
            incrementRevision();
            JCSystem.commitTransaction();
            return;
        }
        if (p1 == 5 || p1 == 6) {
            short len = recv(apdu);
            if (len > extMax(p1)) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
            loadProfile();
            JCSystem.beginTransaction();
            Util.arrayFillNonAtomic(extInfo,extOff(p1),extMax(p1),(byte)0);
            Util.arrayCopy(buf, ISO7816.OFFSET_CDATA, extInfo, extOff(p1), len);
            extInfoLen[p1] = len;
            saveProfile();
            incrementRevision();
            JCSystem.commitTransaction();
            return;
        }
        byte f = fieldId(p1);
        short len = recv(apdu);
        if (len > fieldMax(f)) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        loadProfile();
        JCSystem.beginTransaction();
        Util.arrayFillNonAtomic(info,fieldOff(f),fieldMax(f),(byte)0);
        Util.arrayCopy(buf, ISO7816.OFFSET_CDATA, info, fieldOff(f), len);
        infoLen[f] = len;
        saveProfile();
        incrementRevision();
        JCSystem.commitTransaction();
    }

    private void verifyManagement(APDU apdu) {
        byte[] buf=apdu.getBuffer();
        short len=recv(apdu);
        if(!coreLocked || !managementReady) ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
        if(len!=16) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        if(managementKey.getTriesRemaining()==0) ISOException.throwIt(SW_LOCKED);
        if(!managementKey.check(buf,ISO7816.OFFSET_CDATA,(byte)16)) ISOException.throwIt(ISO7816.SW_SECURITY_STATUS_NOT_SATISFIED);
    }

    /** One authenticated management operation; core identity and balance are never cleared. */
    private void manage(APDU apdu) {
        if(!managementKey.isValidated()) ISOException.throwIt(ISO7816.SW_SECURITY_STATUS_NOT_SATISFIED);
        byte[] buf=apdu.getBuffer();
        byte action=buf[ISO7816.OFFSET_P1];
        if(action<1 || action>5) ISOException.throwIt(ISO7816.SW_INCORRECT_P1P2);
        if(action==1) {
            if(lifecycleState==4) ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
            short len=recv(apdu);
            if(len!=6) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
            validateDigits(buf,ISO7816.OFFSET_CDATA,len);
            JCSystem.beginTransaction();
            activationCode.update(buf,ISO7816.OFFSET_CDATA,(byte)6);
            activationReady=true;
            pinCreated=false;
            lifecycleState=1; resumeState=1;
            incrementRevision();
            JCSystem.commitTransaction();
            pin.resetAndUnblock();
        } else {
            if(action==2 && lifecycleState!=1 && lifecycleState!=2) ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
            if(action==3 && lifecycleState!=3) ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
            if(action==4 && lifecycleState==4) ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
            if(action==5 && lifecycleState!=4) ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
            JCSystem.beginTransaction();
            if(action==2) { resumeState=lifecycleState; lifecycleState=3; }
            else if(action==3) lifecycleState=resumeState;
            else if(action==4) { if(lifecycleState==1 || lifecycleState==2) resumeState=lifecycleState; lifecycleState=4; }
            else if(action==5) lifecycleState=resumeState;
            incrementRevision();
            JCSystem.commitTransaction();
        }
        pin.reset(); managementKey.reset(); clearSession();
    }

    private void writeInfo(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        byte f = fieldId(buf[ISO7816.OFFSET_P1]);
        if (coreLocked && f != 4) ISOException.throwIt(ISO7816.SW_SECURITY_STATUS_NOT_SATISFIED);
        short len = recv(apdu);
        if (len > fieldMax(f)) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        loadProfile();
        JCSystem.beginTransaction();
        Util.arrayFillNonAtomic(info,fieldOff(f),fieldMax(f),(byte)0);
        Util.arrayCopy(buf, ISO7816.OFFSET_CDATA, info, fieldOff(f), len);
        infoLen[f] = len;
        saveProfile();
        incrementRevision();
        JCSystem.commitTransaction();
    }

    private void readInfo(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        byte f = fieldId(buf[ISO7816.OFFSET_P1]);
        loadProfile();
        short n = infoLen[f];
        Util.arrayCopy(info, fieldOff(f), buf, (short) 0, n);
        apdu.setOutgoingAndSend((short) 0, n);
    }

    private void writeExt(APDU apdu) {
        if (lifecycleState != 2) ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
        byte[] buf = apdu.getBuffer();
        byte f = buf[ISO7816.OFFSET_P1];
        if (f < 5 || f > 6) ISOException.throwIt(ISO7816.SW_INCORRECT_P1P2);
        short len = recv(apdu);
        if (len > extMax(f)) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        loadProfile();
        JCSystem.beginTransaction();
        Util.arrayFillNonAtomic(extInfo,extOff(f),extMax(f),(byte)0);
        if (len==1 && buf[ISO7816.OFFSET_CDATA]==0) len=0;
        Util.arrayCopy(buf, ISO7816.OFFSET_CDATA, extInfo, extOff(f), len);
        extInfoLen[f] = len;
        saveProfile();
        incrementRevision();
        JCSystem.commitTransaction();
    }

    private void readExt(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        byte f = buf[ISO7816.OFFSET_P1];
        if (f < 5 || f > 6) ISOException.throwIt(ISO7816.SW_INCORRECT_P1P2);
        loadProfile();
        short n = extInfoLen[f];
        Util.arrayCopy(extInfo, extOff(f), buf, (short) 0, n);
        apdu.setOutgoingAndSend((short) 0, n);
    }

    /** One PIN-authorized transaction for hometown + phone + email; no partial update. */
    private short receiveContact(APDU apdu) {
        byte[] buffer=apdu.getBuffer();short received=apdu.setIncomingAndReceive();
        short length=apdu.getIncomingLength();
        if(length>163)ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        Util.arrayCopyNonAtomic(buffer,(short)0,contactCommand,(short)0,(short)5);
        short total=0;
        while(true) {
            if(received<=0 || (short)(total+received)>length)ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
            Util.arrayCopyNonAtomic(buffer,total==0?ISO7816.OFFSET_CDATA:(short)0,contactCommand,(short)(5+total),received);
            total+=received;if(total==length)break;
            received=apdu.receiveBytes((short)0);
        }
        return length;
    }
    private void updateContact(APDU apdu) {
        loadProfile();
        short len = receiveContact(apdu);
        byte[] buf = contactCommand;
        short base = ISO7816.OFFSET_CDATA;
        if (len < 3) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        short homeLen = (short)(buf[base] & 0xFF);
        short phoneLen = (short)(buf[(short)(base + 1)] & 0xFF);
        short emailLen = (short)(buf[(short)(base + 2)] & 0xFF);
        if (homeLen > 64 || phoneLen > 32 || emailLen > 64 || len != (short)(3 + homeLen + phoneLen + emailLen))
            ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        short offset = (short)(base + 3);
        JCSystem.beginTransaction();
        Util.arrayFillNonAtomic(info,fieldOff((byte)4),(short)64,(byte)0);
        Util.arrayFillNonAtomic(extInfo,INFO_SIZE,EXT_SIZE,(byte)0);
        Util.arrayCopy(buf, offset, info, fieldOff((byte)4), homeLen);
        infoLen[4] = homeLen;
        offset += homeLen;
        Util.arrayCopy(buf, offset, extInfo, extOff((byte)5), phoneLen);
        extInfoLen[5] = phoneLen;
        offset += phoneLen;
        Util.arrayCopy(buf, offset, extInfo, extOff((byte)6), emailLen);
        extInfoLen[6] = emailLen;
        saveProfile();
        incrementRevision();
        JCSystem.commitTransaction();
    }

    private void clearSession() {
        txAuth[0]=false;vault.clear();identity.clear();photoStage[0]=0;photoStage[1]=0;
        Util.arrayFillNonAtomic(info,(short)0,INFO_SIZE,(byte)0);
        Util.arrayFillNonAtomic(extInfo,INFO_SIZE,EXT_SIZE,(byte)0);
        Util.arrayFillNonAtomic(profilePlain,(short)0,(short)250,(byte)0);
        Util.arrayFillNonAtomic(contactCommand,(short)0,(short)168,(byte)0);
    }

    private void loadProfile() {
        if(!coreLocked)vault.provisioningKey();
        if(profileReady) {
            vault.open((byte)1,(short)0,profileStore,(short)(profileBank*320),(short)250,profilePlain,(short)0);
        }
    }
    private void saveProfile() {
        byte next=(byte)(1-profileBank);
        vault.seal((byte)1,(short)0,profilePlain,(short)0,(short)250,profileStore,(short)(next*320));
        profileBank=next;profileReady=true;
    }
    private void writePhoto(APDU apdu) {
        byte[] buf=apdu.getBuffer();
        byte p1=buf[ISO7816.OFFSET_P1],p2=buf[ISO7816.OFFSET_P2];
        short len=recv(apdu);
        if(p1==(byte)0xFF) {
            if(p2==0) {
                if(len!=2)ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
                short expected=Util.getShort(buf,ISO7816.OFFSET_CDATA);
                if(expected<1 || expected>PHOTO_MAX)ISOException.throwIt(ISO7816.SW_WRONG_DATA);
                photoStage[0]=expected;photoStage[1]=0;photoStage[2]=(short)(1-photoBank);photoHash.reset();return;
            }
            if(p2==2) {photoStage[0]=0;photoStage[1]=0;return;}
            if(p2!=1)ISOException.throwIt(ISO7816.SW_INCORRECT_P1P2);
            if(len!=32 || photoStage[0]==0 || photoStage[1]!=photoStage[0])ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
            photoHash.doFinal(buf,(short)0,(short)0,photoDigest,(short)0);
            if(Util.arrayCompare(photoDigest,(short)0,buf,ISO7816.OFFSET_CDATA,(short)32)!=0) {
                photoStage[0]=0;ISOException.throwIt(ISO7816.SW_WRONG_DATA);
            }
            JCSystem.beginTransaction();photoBank=(byte)photoStage[2];photoLen=photoStage[0];incrementRevision();JCSystem.commitTransaction();
            photoStage[0]=0;photoStage[1]=0;return;
        }
        short offset=Util.getShort(buf,ISO7816.OFFSET_P1);
        short remaining=(short)(photoStage[0]-photoStage[1]);
        short expected=remaining>PHOTO_CHUNK?PHOTO_CHUNK:remaining;
        if(photoStage[0]==0 || offset!=photoStage[1] || offset%PHOTO_CHUNK!=0 || len!=expected || len==0)
            ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        short index=(short)(offset/PHOTO_CHUNK);
        vault.seal((byte)2,index,buf,ISO7816.OFFSET_CDATA,len,photo,(short)(photoStage[2]*PHOTO_BANK+index*PHOTO_RECORD));
        photoHash.update(buf,ISO7816.OFFSET_CDATA,len);photoStage[1]+=len;
    }
    private void readPhoto(APDU apdu) {
        byte[] buf=apdu.getBuffer();short offset=Util.getShort(buf,ISO7816.OFFSET_P1);
        short le=apdu.setOutgoing();
        if(offset<0 || offset%PHOTO_CHUNK!=0)ISOException.throwIt(ISO7816.SW_INCORRECT_P1P2);
        if(offset>=photoLen) {apdu.setOutgoingLength((short)0);return;}
        short n=(short)(photoLen-offset);if(n>PHOTO_CHUNK)n=PHOTO_CHUNK;
        short index=(short)(offset/PHOTO_CHUNK);
        vault.open((byte)2,index,photo,(short)(photoBank*PHOTO_BANK+index*PHOTO_RECORD),n,profilePlain,(short)0);
        if(n>le)n=le;apdu.setOutgoingLength(n);apdu.sendBytesLong(profilePlain,(short)0,n);
    }

    // ---------- Số dư ----------
    private void readAmount(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        short len = recv(apdu);
        if (len != 4) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        identity.consume(buf[ISO7816.OFFSET_INS],buf,ISO7816.OFFSET_CDATA,cardRevision);
        Util.arrayCopy(buf, ISO7816.OFFSET_CDATA, tmp, (short) 0, (short) 4);
    }

    private void topup(APDU apdu) {
        readAmount(apdu);
        short carry = 0;
        for (short i = 3; i >= 0; i--) {
            short s = (short) ((balance[i] & 0xFF) + (tmp[i] & 0xFF) + carry);
            tmp[i] = (byte) s;
            carry = (short) (s >> 8);
        }
        if (carry != 0) ISOException.throwIt(ISO7816.SW_WRONG_DATA); // tràn số
        JCSystem.beginTransaction();
        Util.arrayCopy(tmp, (short) 0, balance, (short) 0, (short) 4);
        incrementRevision();
        JCSystem.commitTransaction();
        txAuth[0] = false;                         // dùng hết quyền: giao dịch sau phải nhập lại PIN
    }

    private void pay(APDU apdu) {
        readAmount(apdu);
        for (short i = 0; i < 4; i++) {          // balance >= amount ?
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
        JCSystem.beginTransaction();
        Util.arrayCopy(res, (short) 0, balance, (short) 0, (short) 4);
        incrementRevision();
        JCSystem.commitTransaction();
        txAuth[0] = false;                         // dùng hết quyền: giao dịch sau phải nhập lại PIN
          // arrayCopy là nguyên tử: balance không bao giờ nằm ở trạng thái nửa chừng
    }

    private void incrementRevision() {
        for (short i = 3; i >= 0; i--) {
            short value = (short) ((cardRevision[i] & 0xFF) + 1);
            cardRevision[i] = (byte) value;
            if (value <= 0xFF) return;
        }
    }

    private void getBalance(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        Util.arrayCopy(balance, (short) 0, buf, (short) 0, (short) 4);
        apdu.setOutgoingAndSend((short) 0, (short) 4);
    }
}
