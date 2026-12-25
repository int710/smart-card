package locker.features.payment.infrastructure;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;

import locker.features.payment.domain.PaymentRules;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Properties;
import java.util.UUID;

/** Chỉ chạy khi bật cờ: tạo một đơn thử 1.000đ chưa thanh toán, không ghi lên thẻ. */
@EnabledIfEnvironmentVariable(named = "ZALOPAY_RUN_SANDBOX_TEST", matches = "true")
class ZaloPaySandboxSmokeTest {
    @Test
    void createsAndQueriesAnUnpaidOrderOnTheRealSandbox() throws Exception {
        var config = new Properties();
        try (var in = getClass().getResourceAsStream("/application-zalopay-sandbox.properties")) {
            assertNotNull(in);
            config.load(in);
        }
        String callback = System.getenv("ZALOPAY_CALLBACK_URL");
        String returned = System.getenv("ZALOPAY_RETURN_URL");
        assertNotNull(callback, "Provide the demo tunnel callback URL");
        assertNotNull(returned, "Provide the demo tunnel return URL");
        var json = new ObjectMapper();
        var gateway =
                new ZaloPayGateway(
                        json,
                        config.getProperty("locker.zalopay.app-id"),
                        config.getProperty("locker.zalopay.key1"),
                        config.getProperty("locker.zalopay.key2"),
                        config.getProperty("locker.zalopay.base-url"),
                        callback,
                        returned);
        String id =
                LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))
                                .format(DateTimeFormatter.ofPattern("yyMMdd"))
                        + "_probe"
                        + UUID.randomUUID().toString().replace("-", "").substring(0, 24);
        var created = gateway.create(id, "smart-locker-sandbox-probe", 1000);
        assertEquals(1, created.path("return_code").asInt(), created.toString());
        assertTrue(
                PaymentRules.safePaymentUrl(created.path("order_url").asText()),
                created.toString());
        var queried = gateway.query(id);
        assertEquals(3, queried.path("return_code").asInt(), queried.toString());
        var receipt =
                json.createObjectNode()
                        .put("id", id)
                        .put("amount", 1000)
                        .put(
                                "note",
                                "Unpaid connectivity probe; not linked to a user/card. Do not pay"
                                        + " this order.");
        receipt.set("create", created);
        receipt.set("query", queried);
        Files.writeString(
                Path.of("target/zalopay-sandbox-probe.json"),
                json.writerWithDefaultPrettyPrinter().writeValueAsString(receipt));
    }
}
