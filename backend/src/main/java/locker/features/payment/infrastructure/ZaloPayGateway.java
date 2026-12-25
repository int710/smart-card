package locker.features.payment.infrastructure;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Giao tiếp API ZaloPay v2; khóa thanh toán chỉ được giữ tại backend. */
@Component
public class ZaloPayGateway {
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final String EMPTY_ITEMS = "[]";
    private static final int MAX_CALLBACK_LENGTH = 16_384;
    private static final int MAX_RESPONSE_LENGTH = 65_536;
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(20);
    private static final Set<String> API_URLS =
            Set.of("https://sb-openapi.zalopay.vn/v2", "https://openapi.zalopay.vn/v2");
    private final ObjectMapper json;
    private final String appId, key1, key2, baseUrl, callbackUrl;
    private final boolean configured;
    private final String embedData;
    private final HttpClient http =
            HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(10))
                    .followRedirects(HttpClient.Redirect.NEVER)
                    .build();

    public ZaloPayGateway(
            ObjectMapper json,
            @Value("${locker.zalopay.app-id:}") String appId,
            @Value("${locker.zalopay.key1:}") String key1,
            @Value("${locker.zalopay.key2:}") String key2,
            @Value("${locker.zalopay.base-url:https://sb-openapi.zalopay.vn/v2}") String baseUrl,
            @Value("${locker.zalopay.callback-url:}") String callbackUrl,
            @Value("${locker.zalopay.return-url:}") String returnUrl) {
        this.json = json;
        this.appId = appId;
        this.key1 = key1;
        this.key2 = key2;
        this.baseUrl = baseUrl;
        this.callbackUrl = callbackUrl;
        // Cấu hình bất biến: chỉ kiểm tra và tạo JSON dùng chung một lần.
        this.configured =
                appId.matches("[1-9][0-9]*")
                        && !key1.isBlank()
                        && !key2.isBlank()
                        && isHttpsUrl(callbackUrl)
                        && isHttpsUrl(returnUrl)
                        && API_URLS.contains(baseUrl);
        this.embedData = json.createObjectNode().put("redirecturl", returnUrl).toString();
    }

    public boolean configured() {
        return configured;
    }

    public void requireConfigured() {
        if (!configured())
            throw new IllegalArgumentException(
                    "ZaloPay chưa sẵn sàng: máy chủ cần AppID, Key1, Key2 và URL callback/"
                            + "quay về HTTPS. Với bản demo chưa có merchant, chạy "
                            + "scripts/start-zalopay-sandbox.ps1.");
    }

    public JsonNode create(String id, String user, long amount) {
        requireConfigured();
        String time = Long.toString(System.currentTimeMillis());
        String amountText = Long.toString(amount);
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("app_id", appId);
        fields.put("app_trans_id", id);
        fields.put("app_user", user);
        fields.put("amount", amountText);
        fields.put("app_time", time);
        fields.put("embed_data", embedData);
        fields.put("item", EMPTY_ITEMS);
        fields.put("bank_code", "");
        fields.put("description", "Smart Locker - nap the " + id);
        fields.put("callback_url", callbackUrl);
        fields.put("expire_duration_seconds", "900");
        fields.put(
                "mac",
                sign(
                        key1,
                        String.join(
                                "|", appId, id, user, amountText, time, embedData, EMPTY_ITEMS)));
        return post("/create", fields);
    }

    public JsonNode query(String id) {
        requireConfigured();
        return post(
                "/query",
                Map.of(
                        "app_id",
                        appId,
                        "app_trans_id",
                        id,
                        "mac",
                        sign(key1, appId + "|" + id + "|" + key1)));
    }

    public JsonNode verifyCallback(JsonNode body) {
        requireConfigured();
        String data = body.path("data").asText("");
        if (body.path("type").asInt() != 1 || data.length() > MAX_CALLBACK_LENGTH)
            throw new IllegalArgumentException("Thông báo không hợp lệ.");
        try {
            byte[] expected = HexFormat.of().parseHex(sign(key2, data));
            byte[] supplied = HexFormat.of().parseHex(body.path("mac").asText(""));
            if (!MessageDigest.isEqual(expected, supplied))
                throw new IllegalArgumentException("Thông báo không hợp lệ.");
            JsonNode value = json.readTree(data);
            if (value == null || !value.isObject() || !appId.equals(value.path("app_id").asText()))
                throw new IllegalArgumentException("Sai ứng dụng thanh toán.");
            return value;
        } catch (IOException e) {
            throw new IllegalArgumentException("Thông báo không hợp lệ.");
        }
    }

    static String sign(String key, String value) {
        try {
            // Mac có trạng thái nội bộ, không chia sẻ giữa các yêu cầu đồng thời.
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("Không thể xác thực thanh toán.");
        }
    }

    private JsonNode post(String path, Map<String, String> fields) {
        String form =
                fields.entrySet().stream()
                        .map(e -> encode(e.getKey()) + "=" + encode(e.getValue()))
                        .collect(Collectors.joining("&"));
        try {
            HttpRequest request =
                    HttpRequest.newBuilder(URI.create(baseUrl + path))
                            .timeout(REQUEST_TIMEOUT)
                            .header("Content-Type", "application/x-www-form-urlencoded")
                            .POST(HttpRequest.BodyPublishers.ofString(form))
                            .build();
            var response =
                    http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200 || response.body().length() > MAX_RESPONSE_LENGTH) {
                throw new IOException("Phản hồi cổng thanh toán không hợp lệ.");
            }
            JsonNode result = json.readTree(response.body());
            if (result == null || !result.isObject()) {
                throw new IOException("Phản hồi cổng thanh toán không phải đối tượng JSON.");
            }
            return result;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Yêu cầu bị gián đoạn; hãy kiểm tra lại đơn.", e);
        } catch (IOException e) {
            throw new IllegalStateException(
                    "Chưa xác định được kết quả từ ZaloPay. Hãy kiểm tra lại đơn, không thanh toán"
                            + " lặp.",
                    e);
        }
    }

    private static boolean isHttpsUrl(String value) {
        try {
            URI uri = URI.create(value);
            return "https".equals(uri.getScheme())
                    && uri.getHost() != null
                    && uri.getUserInfo() == null
                    && uri.getFragment() == null;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
