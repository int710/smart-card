package locker.service.payment;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ZaloPayGatewayTest {
    private final ObjectMapper json=new ObjectMapper();
    private ZaloPayGateway gateway() {
        return new ZaloPayGateway(json,"123","test-key-1","test-key-2","https://sb-openapi.zalopay.vn/v2",
                "https://merchant.example/api/payments/zalopay/callback","https://merchant.example/payments/zalopay/return");
    }
    @Test void standardHmacVectorMatches() {
        assertEquals("f7bc83f430538424b13298e6aa6fb143ef4d59a14946175997479dbc2d1a3cd8",
                ZaloPayGateway.sign("key","The quick brown fox jumps over the lazy dog"));
    }
    @Test void verifiesOriginalCallbackBytesAndRejectsTamperingAndWrongApp() throws Exception {
        String data="{\"app_id\":123,\"amount\":100000,\"app_trans_id\":\"test\"}";
        var body=json.createObjectNode().put("type",1).put("data",data).put("mac",ZaloPayGateway.sign("test-key-2",data));
        assertEquals(100000,gateway().verifyCallback(body).path("amount").asLong());
        body.put("data",data.replace("100000","500000"));
        assertThrows(IllegalArgumentException.class,()->gateway().verifyCallback(body));
        String other="{\"app_id\":999}";
        body.put("data",other).put("mac",ZaloPayGateway.sign("test-key-2",other));
        assertThrows(IllegalArgumentException.class,()->gateway().verifyCallback(body));
        body.put("mac","bad");
        assertThrows(IllegalArgumentException.class,()->gateway().verifyCallback(body));
    }
    @Test void rejectsUnconfiguredGatewayAndInvalidAmountsAndUrls() {
        var missing=new ZaloPayGateway(json,"","","","https://sb-openapi.zalopay.vn/v2","","");
        assertThrows(IllegalArgumentException.class,missing::requireConfigured);
        for (Object value:new Object[]{0,-1,999,5000001,"1000.0","1e5",1000.5})
            assertThrows(IllegalArgumentException.class,()->TopupService.amount(value));
        assertEquals(1000,TopupService.amount(1000L));
        assertTrue(TopupService.safePaymentUrl("https://sbgateway.zalopay.vn/pay?order=abc"));
        for (String url:new String[]{"http://zalopay.vn","https://zalopay.vn.evil.test","https://evilzalopay.vn","javascript:alert(1)"})
            assertFalse(TopupService.safePaymentUrl(url));
    }
}
