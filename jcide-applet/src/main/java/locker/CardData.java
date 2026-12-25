package locker;

import javacard.framework.*;
import javacard.security.MessageDigest;

/** Hồ sơ và ảnh mã hóa: ghi bank dự phòng, chỉ chuyển bank khi dữ liệu hoàn tất. */
final class CardData {
    private static final short INFO_SIZE = 154, EXT_SIZE = 96, PHOTO_MAX = 4096;
    private static final short PHOTO_CHUNK = 128, PHOTO_RECORD = 192, PHOTO_BANK = 6144;
    private final CardVault vault;
    private final byte[] cardRevision;
    private byte[] info, extInfo, profilePlain, profileStore, contactCommand, photo, photoDigest;
    private short[] infoLen, extInfoLen, photoStage;
    private byte profileBank, photoBank;
    private boolean profileReady;
    private short photoLen;
    private MessageDigest photoHash;

    CardData(CardVault vault, byte[] revision) {
        this.vault = vault;
        cardRevision = revision;
        profilePlain = JCSystem.makeTransientByteArray((short) 250, JCSystem.CLEAR_ON_DESELECT);
        info = profilePlain;
        extInfo = profilePlain;
        contactCommand = vault.buffer();
        profileStore = new byte[640];
        infoLen = new short[5];
        extInfoLen = new short[7];
        photo = new byte[(short) (PHOTO_BANK * 2)];
        photoStage = JCSystem.makeTransientShortArray((short) 3, JCSystem.CLEAR_ON_DESELECT);
        photoDigest = JCSystem.makeTransientByteArray((short) 32, JCSystem.CLEAR_ON_DESELECT);
        photoHash = MessageDigest.getInstance(MessageDigest.ALG_SHA_256, false);
    }

    boolean hasRequiredIdentity() {
        return infoLen[1] > 0 && infoLen[2] > 0;
    }

    void writeProvisioningField(APDU apdu) {
        byte[] buffer = apdu.getBuffer();
        byte field = buffer[ISO7816.OFFSET_P1];
        short limit, offset, length = recv(apdu);
        if (field == 5 || field == 6) {
            limit = extMax(field);
            offset = extOff(field);
        } else {
            fieldId(field);
            limit = fieldMax(field);
            offset = fieldOff(field);
        }
        if (length > limit) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        CardProtocol.validateContact(field, buffer, ISO7816.OFFSET_CDATA, length);
        if (field == 3 && length > 0) {
            if (length != 10) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
            CardProtocol.validateDate(buffer, ISO7816.OFFSET_CDATA, true);
        }
        vault.provisioningKey();
        loadProfile();
        JCSystem.beginTransaction();
        Util.arrayFillNonAtomic(profilePlain, offset, limit, (byte) 0);
        Util.arrayCopy(buffer, ISO7816.OFFSET_CDATA, profilePlain, offset, length);
        if (field <= 4) infoLen[field] = length;
        else extInfoLen[field] = length;
        saveProfile();
        incrementRevision();
        JCSystem.commitTransaction();
    }

    void clear() {
        photoStage[0] = 0;
        photoStage[1] = 0;
        photoHash.reset();
        Util.arrayFillNonAtomic(profilePlain, (short) 0, (short) 250, (byte) 0);
        Util.arrayFillNonAtomic(photoDigest, (short) 0, (short) 32, (byte) 0);
    }

    private void incrementRevision() {
        CardProtocol.incrementRevision(cardRevision);
    }

    private short recv(APDU apdu) {
        return CardProtocol.receive(apdu);
    }

    private byte fieldId(byte field) {
        if (field < 1 || field > 4) ISOException.throwIt(ISO7816.SW_INCORRECT_P1P2);
        return field;
    }

    private static short fieldMax(byte f) {
        switch (f) {
            case 1:
                return 16;
            case 2:
                return 64;
            case 3:
                return 10;
            case 4:
                return 64;
            default:
                return 0;
        }
    }

    private static short fieldOff(byte f) {
        switch (f) {
            case 1:
                return 0;
            case 2:
                return 16;
            case 3:
                return 80;
            case 4:
                return 90;
            default:
                return 0;
        }
    }

    // Thông tin liên hệ: 5=phone(32), 6=email(64). Không hỗ trợ field 7/8.
    private static short extMax(byte f) {
        switch (f) {
            case 5:
                return 32;
            case 6:
                return 64;
            default:
                return 0;
        }
    }

    private static short extOff(byte f) {
        switch (f) {
            case 5:
                return 154;
            case 6:
                return 186;
            default:
                return 0;
        }
    }

    void writeInfo(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        byte f = fieldId(buf[ISO7816.OFFSET_P1]);
        if (f != 4) ISOException.throwIt(ISO7816.SW_SECURITY_STATUS_NOT_SATISFIED);
        short len = recv(apdu);
        if (len > fieldMax(f)) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        CardProtocol.validateContact(f, buf, ISO7816.OFFSET_CDATA, len);
        loadProfile();
        JCSystem.beginTransaction();
        Util.arrayFillNonAtomic(info, fieldOff(f), fieldMax(f), (byte) 0);
        Util.arrayCopy(buf, ISO7816.OFFSET_CDATA, info, fieldOff(f), len);
        infoLen[f] = len;
        saveProfile();
        incrementRevision();
        JCSystem.commitTransaction();
    }

    void readInfo(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        byte f = fieldId(buf[ISO7816.OFFSET_P1]);
        loadProfile();
        short n = infoLen[f];
        Util.arrayCopy(info, fieldOff(f), buf, (short) 0, n);
        apdu.setOutgoingAndSend((short) 0, n);
    }

    void writeExt(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        byte f = buf[ISO7816.OFFSET_P1];
        if (f < 5 || f > 6) ISOException.throwIt(ISO7816.SW_INCORRECT_P1P2);
        short len = recv(apdu);
        if (len > extMax(f)) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        loadProfile();
        JCSystem.beginTransaction();
        Util.arrayFillNonAtomic(extInfo, extOff(f), extMax(f), (byte) 0);
        if (len == 1 && buf[ISO7816.OFFSET_CDATA] == 0) len = 0;
        CardProtocol.validateContact(f, buf, ISO7816.OFFSET_CDATA, len);
        Util.arrayCopy(buf, ISO7816.OFFSET_CDATA, extInfo, extOff(f), len);
        extInfoLen[f] = len;
        saveProfile();
        incrementRevision();
        JCSystem.commitTransaction();
    }

    void readExt(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        byte f = buf[ISO7816.OFFSET_P1];
        if (f < 5 || f > 6) ISOException.throwIt(ISO7816.SW_INCORRECT_P1P2);
        loadProfile();
        short n = extInfoLen[f];
        Util.arrayCopy(extInfo, extOff(f), buf, (short) 0, n);
        apdu.setOutgoingAndSend((short) 0, n);
    }

    /** Nhận đủ ba trường trước khi ghi để không cập nhật hồ sơ nửa chừng. */
    private short receiveContact(APDU apdu) {
        byte[] buffer = apdu.getBuffer();
        short received = apdu.setIncomingAndReceive();
        short length = apdu.getIncomingLength();
        if (length > 163) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        Util.arrayCopyNonAtomic(buffer, (short) 0, contactCommand, (short) 0, (short) 5);
        short total = 0;
        while (true) {
            if (received <= 0 || (short) (total + received) > length)
                ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
            Util.arrayCopyNonAtomic(
                    buffer,
                    total == 0 ? ISO7816.OFFSET_CDATA : (short) 0,
                    contactCommand,
                    (short) (5 + total),
                    received);
            total += received;
            if (total == length) break;
            received = apdu.receiveBytes((short) 0);
        }
        return length;
    }

    void updateContact(APDU apdu) {
        loadProfile();
        short len = receiveContact(apdu);
        byte[] buf = contactCommand;
        short base = ISO7816.OFFSET_CDATA;
        if (len < 3) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        short homeLen = (short) (buf[base] & 0xFF);
        short phoneLen = (short) (buf[(short) (base + 1)] & 0xFF);
        short emailLen = (short) (buf[(short) (base + 2)] & 0xFF);
        if (homeLen > 64
                || phoneLen > 32
                || emailLen > 64
                || len != (short) (3 + homeLen + phoneLen + emailLen))
            ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        short offset = (short) (base + 3);
        CardProtocol.validateContact((byte) 4, buf, offset, homeLen);
        CardProtocol.validateContact((byte) 5, buf, (short) (offset + homeLen), phoneLen);
        CardProtocol.validateContact(
                (byte) 6, buf, (short) (offset + homeLen + phoneLen), emailLen);
        JCSystem.beginTransaction();
        Util.arrayFillNonAtomic(info, fieldOff((byte) 4), (short) 64, (byte) 0);
        Util.arrayFillNonAtomic(extInfo, INFO_SIZE, EXT_SIZE, (byte) 0);
        Util.arrayCopy(buf, offset, info, fieldOff((byte) 4), homeLen);
        infoLen[4] = homeLen;
        offset += homeLen;
        Util.arrayCopy(buf, offset, extInfo, extOff((byte) 5), phoneLen);
        extInfoLen[5] = phoneLen;
        offset += phoneLen;
        Util.arrayCopy(buf, offset, extInfo, extOff((byte) 6), emailLen);
        extInfoLen[6] = emailLen;
        saveProfile();
        incrementRevision();
        JCSystem.commitTransaction();
    }

    private void loadProfile() {
        if (profileReady) {
            vault.open(
                    (byte) 1,
                    (short) 0,
                    profileStore,
                    (short) (profileBank * 320),
                    (short) 250,
                    profilePlain,
                    (short) 0);
        }
    }

    private void saveProfile() {
        byte next = (byte) (1 - profileBank);
        vault.seal(
                (byte) 1,
                (short) 0,
                profilePlain,
                (short) 0,
                (short) 250,
                profileStore,
                (short) (next * 320));
        profileBank = next;
        profileReady = true;
    }

    void writePhoto(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        byte p1 = buf[ISO7816.OFFSET_P1], p2 = buf[ISO7816.OFFSET_P2];
        short len = recv(apdu);
        if (p1 == (byte) 0xFF) {
            if (p2 == 0) {
                if (len != 2) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
                short expected = Util.getShort(buf, ISO7816.OFFSET_CDATA);
                if (expected < 1 || expected > PHOTO_MAX)
                    ISOException.throwIt(ISO7816.SW_WRONG_DATA);
                photoStage[0] = expected;
                photoStage[1] = 0;
                photoStage[2] = (short) (1 - photoBank);
                photoHash.reset();
                return;
            }
            if (p2 == 2) {
                photoStage[0] = 0;
                photoStage[1] = 0;
                return;
            }
            if (p2 != 1) ISOException.throwIt(ISO7816.SW_INCORRECT_P1P2);
            if (len != 32 || photoStage[0] == 0 || photoStage[1] != photoStage[0])
                ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
            photoHash.doFinal(buf, (short) 0, (short) 0, photoDigest, (short) 0);
            if (Util.arrayCompare(photoDigest, (short) 0, buf, ISO7816.OFFSET_CDATA, (short) 32)
                    != 0) {
                photoStage[0] = 0;
                ISOException.throwIt(ISO7816.SW_WRONG_DATA);
            }
            JCSystem.beginTransaction();
            photoBank = (byte) photoStage[2];
            photoLen = photoStage[0];
            incrementRevision();
            JCSystem.commitTransaction();
            photoStage[0] = 0;
            photoStage[1] = 0;
            return;
        }
        short offset = Util.getShort(buf, ISO7816.OFFSET_P1);
        short remaining = (short) (photoStage[0] - photoStage[1]);
        short expected = remaining > PHOTO_CHUNK ? PHOTO_CHUNK : remaining;
        if (photoStage[0] == 0
                || offset != photoStage[1]
                || offset % PHOTO_CHUNK != 0
                || len != expected
                || len == 0) ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        short index = (short) (offset / PHOTO_CHUNK);
        vault.seal(
                (byte) 2,
                index,
                buf,
                ISO7816.OFFSET_CDATA,
                len,
                photo,
                (short) (photoStage[2] * PHOTO_BANK + index * PHOTO_RECORD));
        photoHash.update(buf, ISO7816.OFFSET_CDATA, len);
        photoStage[1] += len;
    }

    void readPhoto(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        short offset = Util.getShort(buf, ISO7816.OFFSET_P1);
        short le = apdu.setOutgoing();
        if (offset < 0 || offset % PHOTO_CHUNK != 0)
            ISOException.throwIt(ISO7816.SW_INCORRECT_P1P2);
        if (offset >= photoLen) {
            apdu.setOutgoingLength((short) 0);
            return;
        }
        short n = (short) (photoLen - offset);
        if (n > PHOTO_CHUNK) n = PHOTO_CHUNK;
        short index = (short) (offset / PHOTO_CHUNK);
        vault.open(
                (byte) 2,
                index,
                photo,
                (short) (photoBank * PHOTO_BANK + index * PHOTO_RECORD),
                n,
                profilePlain,
                (short) 0);
        if (n > le) n = le;
        apdu.setOutgoingLength(n);
        apdu.sendBytesLong(profilePlain, (short) 0, n);
    }
}
