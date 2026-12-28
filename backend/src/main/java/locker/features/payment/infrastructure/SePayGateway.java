package locker.features.payment.infrastructure;

import com.fasterxml.jackson.databind.*;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

@Component
public class SePayGateway {
    private final ObjectMapper json;
    private final String merchant, secret, publicUrl;
    private final HttpClient http =
            HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(10))
                    .followRedirects(HttpClient.Redirect.NEVER)
                    .build();

    public SePayGateway(
            ObjectMapper json,
            @Value("${locker.sepay.merchant-id:}") String merchant,
            @Value("${locker.sepay.secret-key:}") String secret,
            @Value("${locker.sepay.public-url:}") String publicUrl) {
        this.json = json;
        this.merchant = merchant;
        this.secret = secret;
        this.publicUrl = publicUrl.replaceAll("/+$", "");
    }

    public boolean configured() {
        return !merchant.isBlank() && !secret.isBlank() && validBase(publicUrl);
    }

    private static boolean validBase(String value) {
        try {
            var u = URI.create(value);
            return u.getHost() != null
                    && u.getUserInfo() == null
                    && u.getQuery() == null
                    && u.getFragment() == null
                    && Set.of("http", "https").contains(u.getScheme());
        } catch (Exception e) {
            return false;
        }
    }

    public void requireConfigured() {
        if (!configured())
            throw new IllegalArgumentException(
                    "Cần cấu hình SEPAY_MERCHANT_ID, SEPAY_SECRET_KEY và SEPAY_PUBLIC_URL của"
                        + " Sandbox.");
    }

    public String checkoutUrl(String token) {
        requireConfigured();
        return publicUrl + "/payments/sepay/checkout/" + token;
    }

    public Map<String, String> fields(String id, long amount) {
        requireConfigured();
        var f = new LinkedHashMap<String, String>();
        f.put("merchant", merchant);
        f.put("operation", "PURCHASE");
        f.put("payment_method", "BANK_TRANSFER");
        f.put("order_invoice_number", id);
        f.put("order_amount", Long.toString(amount));
        f.put("currency", "VND");
        f.put("order_description", "Smart Locker " + id);
        f.put("success_url", publicUrl + "/payments/sepay/return");
        f.put("error_url", publicUrl + "/payments/sepay/return");
        f.put("cancel_url", publicUrl + "/payments/sepay/return");
        f.put("signature", signature(secret, f));
        return f;
    }

    static String signature(String secret, Map<String, String> fields) {
        try {
            var mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String data =
                    fields.entrySet().stream()
                            .map(e -> e.getKey() + "=" + e.getValue())
                            .collect(java.util.stream.Collectors.joining(","));
            return Base64.getEncoder()
                    .encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("Không ký được đơn SePay.", e);
        }
    }

    public String form(String id, long amount) {
        var html =
                new StringBuilder(
                        "<!doctype html><html lang='vi'><meta charset='utf-8'><meta name='viewport'"
                            + " content='width=device-width'><title>SePay Sandbox</title><h1>Thanh"
                            + " toán SePay Sandbox</h1><p>Đơn thử nghiệm Smart Locker</p><form"
                            + " method='post'"
                            + " action='https://pay-sandbox.sepay.vn/v1/checkout/init'>");
        fields(id, amount)
                .forEach(
                        (k, v) ->
                                html.append("<input type='hidden' name='")
                                        .append(k)
                                        .append("' value='")
                                        .append(HtmlUtils.htmlEscape(v))
                                        .append("'>"));
        return html.append("<button type='submit'>Tiếp tục đến SePay</button></form></html>")
                .toString();
    }

    public JsonNode query(String id) {
        requireConfigured();
        try {
            var req =
                    HttpRequest.newBuilder(
                                    URI.create(
                                            "https://pgapi-sandbox.sepay.vn/v1/order/detail/"
                                                    + URLEncoder.encode(
                                                            id, StandardCharsets.UTF_8)))
                            .timeout(Duration.ofSeconds(20))
                            .header(
                                    "Authorization",
                                    "Basic "
                                            + Base64.getEncoder()
                                                    .encodeToString(
                                                            (merchant + ":" + secret)
                                                                    .getBytes(
                                                                            StandardCharsets
                                                                                    .UTF_8)))
                            .GET()
                            .build();
            var res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() == 404) return json.createObjectNode().put("status", "PENDING");
            if (res.statusCode() != 200 || res.body().length() > 65536)
                throw new IllegalStateException(
                        "Không truy vấn được SePay (HTTP " + res.statusCode() + ").");
            return normalize(json.readTree(res.body()).path("data"), id);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Truy vấn bị gián đoạn.", e);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(
                    "Chưa xác định được kết quả SePay. Hãy kiểm tra lại đơn.", e);
        }
    }

    JsonNode normalize(JsonNode data, String id) {
        var out = json.createObjectNode().put("status", "PENDING");
        if (!id.equals(data.path("order_invoice_number").asText()))
            throw new IllegalStateException("Mã đơn SePay không khớp.");
        if ("CANCELLED".equals(data.path("order_status").asText()))
            return out.put("status", "FAILED");
        if (!"CAPTURED".equals(data.path("order_status").asText())) return out;
        if (!"VND".equals(data.path("order_currency").asText()))
            throw new IllegalStateException("Sai tiền tệ.");
        for (var t : data.path("transactions")) {
            if ("PAYMENT".equals(t.path("transaction_type").asText())
                    && "APPROVED".equals(t.path("transaction_status").asText())
                    && "VND".equals(t.path("transaction_currency").asText())
                    && new java.math.BigDecimal(t.path("transaction_amount").asText())
                                    .compareTo(
                                            new java.math.BigDecimal(
                                                    data.path("order_amount").asText()))
                            == 0) {
                String txn = t.path("id").asText();
                if (!txn.matches("[A-Za-z0-9-]{1,64}"))
                    throw new IllegalStateException("Mã giao dịch SePay không hợp lệ.");
                return out.put("status", "PAID")
                        .put(
                                "amount",
                                new java.math.BigDecimal(data.path("order_amount").asText())
                                        .longValueExact())
                        .put("transactionId", txn);
            }
        }
        throw new IllegalStateException("SePay chưa có giao dịch được duyệt khớp số tiền.");
    }
}
