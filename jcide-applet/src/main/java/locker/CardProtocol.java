package locker;

import javacard.framework.APDU;
import javacard.framework.ISO7816;
import javacard.framework.ISOException;

/** Quy ước giao thức và kiểm tra dữ liệu cơ bản, không giữ trạng thái phiên. */
final class CardProtocol {
    static final byte VERSION = 5;
    static final byte BLANK = 0, PIN_CHANGE_REQUIRED = 1, ACTIVE = 2, LOCKED = 3, REVOKED = 4;

    private CardProtocol() {}

    static short receive(APDU apdu) {
        short received = apdu.setIncomingAndReceive();
        short length = apdu.getIncomingLength();
        if (length > 128) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        while (received < length) {
            short count = apdu.receiveBytes((short) (ISO7816.OFFSET_CDATA + received));
            if (count <= 0) ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
            received += count;
        }
        return length;
    }

    static void incrementRevision(byte[] revision) {
        for (short i = 3; i >= 0; i--) {
            short value = (short) ((revision[i] & 0xFF) + 1);
            revision[i] = (byte) value;
            if (value <= 0xFF) return;
        }
    }

    static void validateCardId(byte[] value, short offset) {
        if (value[offset] != 'K'
                || value[(short) (offset + 1)] != 'I'
                || value[(short) (offset + 2)] != 'O'
                || value[(short) (offset + 3)] != 'S'
                || value[(short) (offset + 4)] != 'K') ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        byte serial = 0;
        for (short i = 5; i < 20; i++) {
            byte digit = value[(short) (offset + i)];
            if (digit < '0' || digit > '9') ISOException.throwIt(ISO7816.SW_WRONG_DATA);
            if (i >= 13) serial |= (byte) (digit - '0');
        }
        if (serial == 0) ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        validateDate(value, (short) (offset + 5), false);
    }

    static void validateDate(byte[] value, short offset, boolean separated) {
        short year = 0;
        for (short i = 0; i < 4; i++) {
            short digit = (short) (value[(short) (offset + i)] - '0');
            if (digit < 0 || digit > 9) ISOException.throwIt(ISO7816.SW_WRONG_DATA);
            year = (short) (year * 10 + digit);
        }
        short monthOffset = (short) (offset + (separated ? 5 : 4));
        short dayOffset = (short) (offset + (separated ? 8 : 6));
        if (separated && (value[(short) (offset + 4)] != '-' || value[(short) (offset + 7)] != '-'))
            ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        short month = twoDigits(value, monthOffset), day = twoDigits(value, dayOffset);
        if (year == 0 || month < 1 || month > 12) ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        short maximum = 31;
        if (month == 4 || month == 6 || month == 9 || month == 11) maximum = 30;
        else if (month == 2)
            maximum = (short) (year % 400 == 0 || year % 4 == 0 && year % 100 != 0 ? 29 : 28);
        if (day < 1 || day > maximum) ISOException.throwIt(ISO7816.SW_WRONG_DATA);
    }

    private static short twoDigits(byte[] value, short offset) {
        short first = (short) (value[offset] - '0'),
                second = (short) (value[(short) (offset + 1)] - '0');
        if (first < 0 || first > 9 || second < 0 || second > 9)
            ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        return (short) (first * 10 + second);
    }

    /** Chặn ký tự điều khiển và chuỗi UTF-8 lỗi ngay tại biên APDU. */
    static void validateText(byte[] value, short offset, short length) {
        short end = (short) (offset + length);
        while (offset < end) {
            short first = (short) (value[offset++] & 0xFF);
            if (first < 0x20 || first == 0x7F) ISOException.throwIt(ISO7816.SW_WRONG_DATA);
            if (first < 0x80) continue;
            short count;
            if (first >= 0xC2 && first <= 0xDF) count = 1;
            else if (first >= 0xE0 && first <= 0xEF) count = 2;
            else if (first >= 0xF0 && first <= 0xF4) count = 3;
            else {
                ISOException.throwIt(ISO7816.SW_WRONG_DATA);
                return;
            }
            if ((short) (offset + count) > end) ISOException.throwIt(ISO7816.SW_WRONG_DATA);
            short next = (short) (value[offset] & 0xFF);
            if (first == 0xC2 && next < 0xA0) ISOException.throwIt(ISO7816.SW_WRONG_DATA);
            if (first == 0xE0 && next < 0xA0
                    || first == 0xED && next >= 0xA0
                    || first == 0xF0 && next < 0x90
                    || first == 0xF4 && next >= 0x90) ISOException.throwIt(ISO7816.SW_WRONG_DATA);
            for (short i = 0; i < count; i++) {
                short part = (short) (value[offset++] & 0xFF);
                if (part < 0x80 || part > 0xBF) ISOException.throwIt(ISO7816.SW_WRONG_DATA);
            }
        }
    }

    static void validateContact(byte field, byte[] value, short offset, short length) {
        validateText(value, offset, length);
        if (length == 0 || field == 4) return;
        if (field == 5) {
            if (length != 10) ISOException.throwIt(ISO7816.SW_WRONG_DATA);
            for (short i = 0; i < length; i++) {
                byte digit = value[(short) (offset + i)];
                if (digit < '0' || digit > '9') ISOException.throwIt(ISO7816.SW_WRONG_DATA);
            }
        } else if (field == 6) {
            short at = -1, dot = -1;
            for (short i = 0; i < length; i++) {
                byte character = value[(short) (offset + i)];
                if (character <= 0x20 || character >= 0x7F || character == '<' || character == '>')
                    ISOException.throwIt(ISO7816.SW_WRONG_DATA);
                if (character == '@') {
                    if (at >= 0) ISOException.throwIt(ISO7816.SW_WRONG_DATA);
                    if (i == 0 || value[(short) (offset + i - 1)] == '.')
                        ISOException.throwIt(ISO7816.SW_WRONG_DATA);
                    at = i;
                } else {
                    byte previous = i == 0 ? (byte) 0 : value[(short) (offset + i - 1)];
                    if (character == '.'
                            && (i == 0
                                    || i == (short) (length - 1)
                                    || previous == '.'
                                    || previous == '@'
                                    || at >= 0 && previous == '-'))
                        ISOException.throwIt(ISO7816.SW_WRONG_DATA);
                    if (at >= 0) {
                        boolean letter =
                                character >= 'a' && character <= 'z'
                                        || character >= 'A' && character <= 'Z';
                        boolean digit = character >= '0' && character <= '9';
                        if (!letter && !digit && character != '-' && character != '.')
                            ISOException.throwIt(ISO7816.SW_WRONG_DATA);
                        if (character == '-'
                                && (previous == '@'
                                        || previous == '.'
                                        || i == (short) (length - 1)))
                            ISOException.throwIt(ISO7816.SW_WRONG_DATA);
                        if (character == '.') dot = i;
                    }
                }
            }
            if (at <= 0 || dot <= (short) (at + 1) || dot == (short) (length - 1))
                ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        }
    }
}
