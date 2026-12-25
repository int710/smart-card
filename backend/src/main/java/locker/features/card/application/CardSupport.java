package locker.features.card.application;

import locker.features.card.domain.CardException;
import locker.features.card.domain.CardInput;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/** Chỉ được gọi khi facade đang giữ khóa phiên PC/SC. */
final class CardSupport {
    static final String[] KEYS = {"maND", "hoten", "ngaysinh", "quequan"};
    static final int[] MAX = {16, 64, 10, 64};
    static final int PHOTO_CHUNK = 128;
    static final int PHOTO_MAX = 4096;
    static final int INS_CARD_REVISION = 0x07;
    static final Map<Integer, String> SW_MSG =
            Map.of(
                    0x6983, "Thẻ đã bị khóa do nhập sai PIN hoặc mã kích hoạt quá số lần cho phép.",
                    0x6982, "Chưa xác thực PIN.",
                    0x6901, "Số dư không đủ để thanh toán.",
                    0x6984,
                            "Dữ liệu mật mã hoặc chữ ký trên thẻ không hợp lệ; chưa chấp nhận thao tác.",
                    0x6985,
                            "Applet chưa được cấp phát / kích hoạt hoặc không đúng trạng thái thao tác.",
                    0x6700, "Độ dài dữ liệu không hợp lệ.",
                    0x6A80, "Dữ liệu không hợp lệ (độ dài PIN 4–8, hoặc số dư bị tràn).",
                    0x6A86, "Tham số P1/P2 không hợp lệ.",
                    0x6D00,
                            "Applet không hỗ trợ lệnh này (applet cũ? hãy nạp bản applet mới trong jcide-applet).",
                    0x6E00, "Sai CLA: kiểm tra locker.pcsc.cla khớp CLA trong applet.");

    private CardSupport() {}

    static String hex(byte[] bytes) {
        return java.util.HexFormat.ofDelimiter(" ").withUpperCase().formatHex(bytes);
    }

    static byte[] fromHex(String text) {
        return java.util.HexFormat.of().parseHex(text);
    }

    static CardException bad(String msg) {
        return new CardException(msg, 400, null, null);
    }

    static String contactInput(Object value, String field) {
        try {
            return CardInput.contact(value, field);
        } catch (IllegalArgumentException error) {
            throw bad(error.getMessage());
        }
    }

    static byte[] pinBytes(Object p, String name) {
        if (!(p instanceof String)) throw bad(name + " phải là chuỗi 4–8 chữ số.");
        String s = (String) p;
        if (!s.matches("\\d{4,8}")) {
            throw bad(name + " phải gồm 4–8 chữ số.");
        }
        return s.getBytes(StandardCharsets.US_ASCII);
    }

    static byte[] amountBytes(Object v) {
        long n;
        try {
            n = Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw bad("Số tiền phải là số nguyên dương.");
        }
        if (n < 1 || n > 0xFFFFFFFFL) {
            throw bad("Số tiền phải là số nguyên dương.");
        }
        return ByteBuffer.allocate(4).putInt((int) n).array();
    }

    static Map<String, Object> m(Object... kv) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            map.put((String) kv[i], kv[i + 1]);
        }
        return map;
    }
}
