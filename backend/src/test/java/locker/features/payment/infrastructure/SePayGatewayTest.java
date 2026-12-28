package locker.features.payment.infrastructure;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;

class SePayGatewayTest {
    final ObjectMapper json = new ObjectMapper();
    final SePayGateway gateway =
            new SePayGateway(json, "sandbox", "test-key", "http://192.168.1.10:7816");

    @Test
    void signsCheckoutAndNeverExposesSecret() {
        var f = gateway.fields("INV1", 1000);
        assertEquals("BANK_TRANSFER", f.get("payment_method"));
        String signed = f.remove("signature");
        assertEquals(signed, SePayGateway.signature("test-key", f));
        assertFalse(gateway.form("INV1", 1000).contains("test-key"));
        assertTrue(
                gateway.form("INV1", 1000)
                        .contains("https://pay-sandbox.sepay.vn/v1/checkout/init"));
    }

    @Test
    void onlyCapturedApprovedExactVndPaymentIsAccepted() throws Exception {
        var data =
                json.readTree(
                        "{\"order_invoice_number\":\"INV1\",\"order_status\":\"CAPTURED\",\"order_currency\":\"VND\",\"order_amount\":\"1000.00\",\"transactions\":[{\"id\":\"demo-transaction\",\"transaction_type\":\"PAYMENT\",\"transaction_status\":\"APPROVED\",\"transaction_currency\":\"VND\",\"transaction_amount\":\"1000\"}]}");
        assertEquals("PAID", gateway.normalize(data, "INV1").path("status").asText());
        assertThrows(IllegalStateException.class, () -> gateway.normalize(data, "OTHER"));
        ((com.fasterxml.jackson.databind.node.ObjectNode) data.path("transactions").get(0))
                .put("transaction_amount", "999");
        assertThrows(IllegalStateException.class, () -> gateway.normalize(data, "INV1"));
    }

    @Test
    void missingCredentialsBlockCreation() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new SePayGateway(json, "", "", "").fields("INV", 1000));
    }
}
