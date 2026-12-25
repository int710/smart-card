package locker.features.card.domain;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Quy tắc dữ liệu dùng chung khi cấp thẻ và cập nhật, tính giới hạn theo byte UTF-8. */
public final class CardInput {
    private static final Pattern PHONE = Pattern.compile("[0-9]{10}");
    private static final String EMAIL_PART = "[A-Za-z0-9!#$%&'*+/=?^_`{|}~-]+";
    private static final String DOMAIN_LABEL = "[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?";
    private static final Pattern EMAIL =
            Pattern.compile(
                    EMAIL_PART
                            + "(?:\\."
                            + EMAIL_PART
                            + ")*@"
                            + DOMAIN_LABEL
                            + "(?:\\."
                            + DOMAIN_LABEL
                            + ")+");

    private CardInput() {}

    public static void onlyFields(Map<String, ?> body, Set<String> allowed) {
        if (!allowed.containsAll(body.keySet())) {
            throw new IllegalArgumentException("Yêu cầu chứa trường không được phép cập nhật.");
        }
    }

    public static String text(Object input, String label, int maxBytes, boolean required) {
        if (!(input instanceof String)) {
            throw new IllegalArgumentException(label + " phải là chuỗi.");
        }
        if (((String) input).length() > maxBytes * 4)
            throw new IllegalArgumentException(label + " quá dài.");
        String value = Normalizer.normalize((String) input, Normalizer.Form.NFC);
        for (int offset = 0; offset < value.length(); ) {
            int codepoint = value.codePointAt(offset);
            if (Character.isISOControl(codepoint)
                    || Character.getType(codepoint) == Character.FORMAT
                    || codepoint >= 0xD800 && codepoint <= 0xDFFF) {
                throw new IllegalArgumentException(label + " có ký tự không hợp lệ.");
            }
            offset += Character.charCount(codepoint);
        }
        value = value.strip();
        if (required && value.isEmpty()
                || value.getBytes(StandardCharsets.UTF_8).length > maxBytes) {
            throw new IllegalArgumentException(
                    label + " bắt buộc có giá trị hợp lệ, tối đa " + maxBytes + " byte UTF-8.");
        }
        return value;
    }

    public static String contact(Object input, String field) {
        String value = text(input, field, field.equals("phone") ? 32 : 64, false);
        if (!value.isEmpty()
                && (field.equals("phone") && !PHONE.matcher(value).matches()
                        || field.equals("email") && !EMAIL.matcher(value).matches())) {
            throw new IllegalArgumentException(
                    field.equals("phone")
                            ? "Số điện thoại cần đúng 10 chữ số."
                            : "Email không hợp lệ; tối đa 64 byte, không có khoảng trắng.");
        }
        return value;
    }

    public static String dateOfBirth(Object input) {
        String value = text(input, "Ngày sinh", 10, false);
        if (!value.isEmpty()) {
            try {
                java.time.LocalDate date = java.time.LocalDate.parse(value);
                if (date.getYear() < 1
                        || date.isAfter(
                                java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"))))
                    throw new IllegalArgumentException();
            } catch (RuntimeException error) {
                throw new IllegalArgumentException(
                        "Ngày sinh phải hợp lệ theo yyyy-MM-dd và không ở tương lai.");
            }
        }
        return value;
    }
}
