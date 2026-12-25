package locker.features.card.domain;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoField;
import java.util.HexFormat;

/** Mã KIOSK được lưu nguyên dạng ASCII trên chip v5; vẫn đọc được định danh cũ. */
public final class CardIdCodec {
    private static final DateTimeFormatter DATE =
            new DateTimeFormatterBuilder()
                    .appendValueReduced(ChronoField.YEAR, 2, 2, 2000)
                    .appendPattern("MMdd")
                    .toFormatter()
                    .withResolverStyle(ResolverStyle.STRICT);

    private CardIdCodec() {}

    public static String chipId(String displayId) {
        if (displayId == null) throw new IllegalArgumentException("Mã thẻ không hợp lệ.");
        if (displayId.matches("KIOSK[0-9]{15}")) {
            try {
                if (LocalDate.parse(displayId.substring(5, 13), DateTimeFormatter.BASIC_ISO_DATE)
                                .getYear()
                        < 1) throw new java.time.DateTimeException("Năm không hợp lệ.");
            } catch (java.time.DateTimeException error) {
                throw new IllegalArgumentException("Ngày trong mã thẻ không hợp lệ.");
            }
            if (Integer.parseInt(displayId.substring(13)) == 0)
                throw new IllegalArgumentException("Số thứ tự thẻ phải lớn hơn 0.");
            return HexFormat.of()
                    .withUpperCase()
                    .formatHex(displayId.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        }
        if (displayId.matches("[0-9A-F]{16}") && !displayId.equals("0000000000000000"))
            return displayId;
        if (!displayId.matches("KOS[0-9]{13}"))
            throw new IllegalArgumentException(
                    "Mã thẻ mới phải có dạng KIOSKyyyyMMdd và 7 chữ số thứ tự.");
        String date = displayId.substring(3, 9);
        try {
            LocalDate.parse(date, DATE);
        } catch (java.time.DateTimeException e) {
            throw new IllegalArgumentException("Ngày trong mã thẻ không hợp lệ.");
        }
        int serial = Integer.parseInt(displayId.substring(9));
        if (serial < 1 || serial > 9999999)
            throw new IllegalArgumentException("Số thứ tự thẻ không hợp lệ.");
        byte[] id = new byte[8];
        id[0] = 0x4b;
        id[1] = 0x53;
        for (int i = 0; i < 3; i++)
            id[i + 2] = (byte) Integer.parseInt(date.substring(i * 2, i * 2 + 2), 16);
        id[5] = (byte) (serial >>> 16);
        id[6] = (byte) (serial >>> 8);
        id[7] = (byte) serial;
        return HexFormat.of().withUpperCase().formatHex(id);
    }
}
