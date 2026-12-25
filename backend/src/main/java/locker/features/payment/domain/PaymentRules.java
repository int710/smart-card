package locker.features.payment.domain;

import java.util.Objects;
import java.util.regex.Pattern;

/** Quy tắc đầu vào dùng chung cho đơn nạp tiền. */
public final class PaymentRules {
    private PaymentRules() {}

    private static final Pattern AMOUNT = Pattern.compile("[0-9]{1,7}");

    public static long amount(Object raw) {
        String text = Objects.toString(raw, "");
        if (!AMOUNT.matcher(text).matches())
            throw new IllegalArgumentException(
                    "Số tiền phải là số nguyên từ 1.000 đến 5.000.000đ.");
        long value = Long.parseLong(text);
        if (value < 1000 || value > 5000000)
            throw new IllegalArgumentException("Số tiền phải từ 1.000 đến 5.000.000đ.");
        return value;
    }

    public static boolean safePaymentUrl(String value) {
        try {
            var uri = java.net.URI.create(value);
            String host = uri.getHost();
            return "https".equals(uri.getScheme())
                    && uri.getUserInfo() == null
                    && host != null
                    && (host.equals("zalopay.vn") || host.endsWith(".zalopay.vn"));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
