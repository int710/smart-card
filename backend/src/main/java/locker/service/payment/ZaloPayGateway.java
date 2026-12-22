package locker.service.payment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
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
import java.util.stream.Collectors;

/** Standard ZaloPay v2 payment gateway; merchant credentials stay on the server. */
@Component
public class ZaloPayGateway {
    private final ObjectMapper json;
    private final String appId, key1, key2, baseUrl, callbackUrl, returnUrl;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER).build();

    public ZaloPayGateway(ObjectMapper json,
            @Value("${locker.zalopay.app-id:}") String appId,
            @Value("${locker.zalopay.key1:}") String key1,
            @Value("${locker.zalopay.key2:}") String key2,
            @Value("${locker.zalopay.base-url:https://sb-openapi.zalopay.vn/v2}") String baseUrl,
            @Value("${locker.zalopay.callback-url:}") String callbackUrl,
            @Value("${locker.zalopay.return-url:}") String returnUrl) {
        this.json=json; this.appId=appId; this.key1=key1; this.key2=key2;
        this.baseUrl=baseUrl; this.callbackUrl=callbackUrl; this.returnUrl=returnUrl;
    }

    public boolean configured() {
        return appId.matches("[1-9][0-9]*") && !key1.isBlank() && !key2.isBlank()
                && callbackUrl.startsWith("https://") && returnUrl.startsWith("https://")
                && (baseUrl.equals("https://sb-openapi.zalopay.vn/v2") || baseUrl.equals("https://openapi.zalopay.vn/v2"));
    }

    public void requireConfigured() {
        if (!configured()) throw new IllegalArgumentException("Chưa cấu hình ZaloPay trên máy chủ. Liên hệ quản trị viên.");
    }

    public JsonNode create(String id, String user, long amount) {
        requireConfigured();
        try {
            String embed=json.writeValueAsString(Map.of("redirecturl",returnUrl));
            String time=Long.toString(System.currentTimeMillis());
            Map<String,String> fields=new LinkedHashMap<>();
            fields.put("app_id",appId); fields.put("app_trans_id",id); fields.put("app_user",user);
            fields.put("amount",Long.toString(amount)); fields.put("app_time",time);
            fields.put("embed_data",embed); fields.put("item","[]"); fields.put("bank_code","");
            fields.put("description","Smart Locker - nap the " + id);
            fields.put("callback_url",callbackUrl); fields.put("expire_duration_seconds","900");
            fields.put("mac",sign(key1,String.join("|",appId,id,user,Long.toString(amount),time,embed,"[]")));
            return post("/create",fields);
        } catch (java.io.IOException e) { throw new IllegalStateException("Không thể tạo dữ liệu thanh toán."); }
    }

    public JsonNode query(String id) {
        requireConfigured();
        return post("/query",Map.of("app_id",appId,"app_trans_id",id,"mac",sign(key1,appId+"|"+id+"|"+key1)));
    }

    public JsonNode verifyCallback(JsonNode body) {
        requireConfigured();
        String data=body.path("data").asText("");
        if (body.path("type").asInt()!=1 || data.length()>16384) throw new IllegalArgumentException("Thông báo không hợp lệ.");
        try {
            byte[] expected=HexFormat.of().parseHex(sign(key2,data));
            byte[] supplied=HexFormat.of().parseHex(body.path("mac").asText(""));
            if (!MessageDigest.isEqual(expected,supplied)) throw new IllegalArgumentException("Thông báo không hợp lệ.");
            JsonNode value=json.readTree(data);
            if (value==null || !value.isObject() || !appId.equals(value.path("app_id").asText())) throw new IllegalArgumentException("Sai ứng dụng thanh toán.");
            return value;
        } catch (java.io.IOException e) { throw new IllegalArgumentException("Thông báo không hợp lệ."); }
    }

    static String sign(String key, String value) {
        try {
            Mac mac=Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) { throw new IllegalStateException("Không thể xác thực thanh toán."); }
    }

    private JsonNode post(String path, Map<String,String> fields) {
        String form=fields.entrySet().stream().map(e->encode(e.getKey())+"="+encode(e.getValue())).collect(Collectors.joining("&"));
        try {
            HttpRequest request=HttpRequest.newBuilder(URI.create(baseUrl+path)).timeout(Duration.ofSeconds(20))
                    .header("Content-Type","application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form)).build();
            var response=http.send(request,HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode()!=200 || response.body().length()>65536) throw new IllegalStateException();
            return json.readTree(response.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); throw new IllegalStateException("Yêu cầu bị gián đoạn; hãy kiểm tra lại đơn.");
        } catch (Exception e) { throw new IllegalStateException("Chưa xác định được kết quả từ ZaloPay. Hãy kiểm tra lại đơn, không thanh toán lặp."); }
    }

    private static String encode(String value) { return URLEncoder.encode(value,StandardCharsets.UTF_8); }
}
