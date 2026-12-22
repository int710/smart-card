package locker;

import com.fasterxml.jackson.databind.ObjectMapper;
import locker.controller.AdminAuthController;
import locker.service.card.SmartCardService;
import locker.service.payment.TopupService;
import locker.service.payment.ZaloPayGateway;
import locker.service.user.UserAccountService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real PostgreSQL in a disposable schema, mocked provider and PC/SC; never charges or writes a real card. */
@SpringBootTest(properties={"spring.main.banner-mode=off","locker.legacy-json-path=target/nonexistent-topup-import.json"})
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@EnabledIfEnvironmentVariable(named="LOCKER_RUN_DB_TESTS",matches="true")
class TopupFlowTest {
    static final String SCHEMA="locker_it_"+UUID.randomUUID().toString().replace("-","").substring(0,12);
    @DynamicPropertySource static void schema(DynamicPropertyRegistry r) {
        r.add("spring.flyway.schemas",()->SCHEMA); r.add("spring.flyway.default-schema",()->SCHEMA);
        r.add("spring.datasource.hikari.schema",()->SCHEMA); r.add("spring.jpa.properties.hibernate.default_schema",()->SCHEMA);
    }
    @Autowired JdbcTemplate db;
    @Autowired TopupService topups;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockBean ZaloPayGateway gateway;
    @MockBean SmartCardService card;
    UserAccountService.Identity user;
    String cardId,token;

    @BeforeEach void fixture() {
        reset(gateway,card);
        String suffix=UUID.randomUUID().toString().replace("-","").substring(0,10);
        String profile="U"+suffix; cardId="KOS"+suffix;
        UUID account=UUID.randomUUID();
        user=new UserAccountService.Identity(account,profile,"user_"+suffix);
        db.update("INSERT INTO user_profiles(profile_code,full_name) VALUES (?,?)",profile,"Demo");
        db.update("INSERT INTO user_accounts(id,profile_code,username,password_hash) VALUES (?,?,?,?)",account,profile,user.username(),"unused-test-hash");
        db.update("INSERT INTO card_accounts(card_id,profile_code,assigned_username,lifecycle_status,balance,card_revision) VALUES (?,?,?,'ACTIVE',50000,1)",cardId,profile,user.username());
        token=UUID.randomUUID().toString();
        db.update("INSERT INTO user_access_tokens(token_hash,account_id,expires_at) VALUES (?,?,CURRENT_TIMESTAMP+INTERVAL '1 hour')",UserAccountService.tokenHash(token),account);
        when(card.ensureCard(any())).thenReturn(cardId);
        when(card.isConnected()).thenReturn(true);
        when(gateway.create(anyString(),anyString(),anyLong())).thenReturn(json.createObjectNode().put("return_code",1).put("order_url","https://sbgateway.zalopay.vn/pay"));
        when(gateway.query(anyString())).thenReturn(json.createObjectNode().put("return_code",3));
    }
    @AfterAll void cleanup() {
        assertTrue(SCHEMA.matches("locker_it_[a-f0-9]{12}")); db.execute("DROP SCHEMA "+SCHEMA+" CASCADE");
    }
    Map<String,Object> create() { return topups.create(user,cardId,100000L,UUID.randomUUID()); }
    String paidOrder() {
        String id=(String)create().get("id");
        when(gateway.verifyCallback(any())).thenReturn(json.createObjectNode().put("app_trans_id",id).put("app_user",user.accountId().toString()).put("amount",100000).put("zp_trans_id","123456"+System.nanoTime()));
        topups.callback(json.createObjectNode()); return id;
    }
    String credit(String id) { return db.queryForObject("SELECT credit_status FROM payment_orders WHERE id=?",String.class,id); }

    @Test void createIsIdempotentAndDoesNotChangeChipSnapshot() {
        UUID key=UUID.randomUUID();
        var first=topups.create(user,cardId,100000,key);
        var second=topups.create(user,cardId,100000,key);
        assertEquals(first.get("id"),second.get("id"));
        verify(gateway,times(1)).create(anyString(),eq(user.accountId().toString()),eq(100000L));
        assertThrows(IllegalArgumentException.class,()->topups.create(user,cardId,200000,key));
        assertEquals(50000,db.queryForObject("SELECT balance FROM card_accounts WHERE card_id=?",Long.class,cardId));
        verifyNoInteractions(card);
    }
    @Test void duplicateCallbackDoesNotGrantTwoClaims() {
        String id=paidOrder(); topups.callback(json.createObjectNode());
        assertEquals("WAITING",credit(id));
        when(card.topupFromPayment(any(),any(),any(),eq("ZALOPAY:"+id))).thenReturn(Map.of("balance",150000));
        topups.claim(new SmartCardService.Ctx(),id,cardId,"123456");
        assertEquals("CREDITED",credit(id));
        assertThrows(IllegalArgumentException.class,()->topups.claim(new SmartCardService.Ctx(),id,cardId,"123456"));
        verify(card,times(1)).topupFromPayment(any(),any(),any(),anyString());
    }
    @Test void wrongCardAndWrongPinNeverConsumePaidOrder() {
        String id=paidOrder();
        assertThrows(IllegalArgumentException.class,()->topups.claim(new SmartCardService.Ctx(),id,"OTHER","123456"));
        doThrow(new SmartCardService.CardException("Sai PIN",400,"63C2",2)).when(card).verifyPin(any(),any());
        assertThrows(SmartCardService.CardException.class,()->topups.claim(new SmartCardService.Ctx(),id,cardId,"000000"));
        assertEquals("WAITING",credit(id)); verify(card,never()).topupFromPayment(any(),any(),any(),anyString());
    }
    @Test void lostConnectionBlocksRetryAndJournalCanConfirmSuccess() {
        String id=paidOrder();
        when(card.topupFromPayment(any(),any(),any(),anyString())).thenThrow(new SmartCardService.CardException("Mất kết nối",409,null,null));
        assertThrows(SmartCardService.CardException.class,()->topups.claim(new SmartCardService.Ctx(),id,cardId,"123456"));
        assertEquals("REVIEW",credit(id));
        assertThrows(IllegalArgumentException.class,()->topups.claim(new SmartCardService.Ctx(),id,cardId,"123456"));
        db.update("INSERT INTO card_operations(id,card_id,operation_type,status,amount,details,created_at) VALUES (?,?,'TOPUP','SUCCEEDED',100000,?,CURRENT_TIMESTAMP)",UUID.randomUUID(),cardId,"ZALOPAY:"+id);
        topups.list(user); assertEquals("CREDITED",credit(id));
        verify(card,times(1)).topupFromPayment(any(),any(),any(),anyString());
    }
    @Test void timeoutKeepsOrderAndSameRequestDoesNotResubmit() {
        UUID key=UUID.randomUUID();
        when(gateway.create(anyString(),anyString(),anyLong())).thenThrow(new IllegalStateException("timeout"));
        assertThrows(IllegalStateException.class,()->topups.create(user,cardId,100000,key));
        var existing=topups.create(user,cardId,100000,key);
        assertEquals("PENDING",existing.get("paymentStatus")); assertNull(existing.get("orderUrl"));
        verify(gateway,times(1)).create(anyString(),anyString(),anyLong());
    }
    @Test void missingCallbackCanBeRecoveredByQueryAndAmountMismatchRejected() {
        String id=(String)create().get("id");
        when(gateway.query(id)).thenReturn(json.createObjectNode().put("return_code",1).put("amount",999).put("zp_trans_id","123"));
        assertThrows(IllegalArgumentException.class,()->topups.refresh(user,id));
        assertEquals("PENDING",db.queryForObject("SELECT payment_status FROM payment_orders WHERE id=?",String.class,id));
        db.update("UPDATE payment_orders SET checked_at=NULL WHERE id=?",id);
        when(gateway.query(id)).thenReturn(json.createObjectNode().put("return_code",1).put("amount",100000).put("zp_trans_id","987654321"));
        assertEquals("PAID",topups.refresh(user,id).get("paymentStatus"));
    }
    @Test void ownerLifecycleAndAdminPermissionsAreEnforced() throws Exception {
        String id=(String)create().get("id");
        var other=new UserAccountService.Identity(UUID.randomUUID(),"OTHER","other");
        assertThrows(locker.service.user.UserForbiddenException.class,()->topups.refresh(other,id));
        assertThrows(locker.service.user.UserForbiddenException.class,()->topups.create(other,cardId,100000,UUID.randomUUID()));
        db.update("UPDATE card_accounts SET lifecycle_status='LOCKED' WHERE card_id=?",cardId);
        assertThrows(SmartCardService.CardException.class,()->topups.create(user,cardId,100000,UUID.randomUUID()));
        mvc.perform(get("/api/user/topups")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/topups")).andExpect(status().isUnauthorized());
        MockHttpSession admin=new MockHttpSession(); admin.setAttribute(AdminAuthController.AUTHENTICATED,true); admin.setAttribute(AdminAuthController.CSRF_TOKEN,"csrf");
        mvc.perform(post("/api/admin/topups/"+id+"/refresh").session(admin)).andExpect(status().isForbidden());
        mvc.perform(get("/api/user/topups").header("Authorization","Bearer "+token)).andExpect(status().isOk()).andExpect(jsonPath("$.orders[0].id").value(id));
    }
    @Test void concurrentClaimOnlyCallsChipOnce() throws Exception {
        String id=paidOrder();
        when(card.topupFromPayment(any(),any(),any(),anyString())).thenReturn(Map.of("balance",150000));
        ExecutorService executor=Executors.newFixedThreadPool(2);
        try {
            var calls=executor.invokeAll(List.<Callable<Boolean>>of(
                    ()->{ try { topups.claim(new SmartCardService.Ctx(),id,cardId,"123456"); return true; } catch(IllegalArgumentException e) { return false; } },
                    ()->{ try { topups.claim(new SmartCardService.Ctx(),id,cardId,"123456"); return true; } catch(IllegalArgumentException e) { return false; } }));
            assertNotEquals(calls.get(0).get(),calls.get(1).get());
        } finally { executor.shutdownNow(); }
        verify(card,times(1)).topupFromPayment(any(),any(),any(),anyString());
    }

    @Test void providerExpiryIsFinalButQueryConfigurationErrorsAreNotPaymentFailures() {
        String expired=(String)create().get("id");
        when(gateway.query(expired)).thenReturn(json.createObjectNode().put("return_code",2).put("sub_return_code",-54));
        assertEquals("FAILED",topups.refresh(user,expired).get("paymentStatus"));
        String unknown=(String)create().get("id");
        when(gateway.query(unknown)).thenReturn(json.createObjectNode().put("return_code",2).put("sub_return_code",-402));
        assertEquals("PENDING",topups.refresh(user,unknown).get("paymentStatus"));
    }

    @Test void mobileCreateCallbackAndKioskClaimHttpRoundTrip() throws Exception {
        String response=mvc.perform(post("/api/user/topups").header("Authorization","Bearer "+token)
                .contentType("application/json").content(json.writeValueAsString(Map.of("cardId",cardId,"amount",100000,"requestKey",UUID.randomUUID().toString()))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.order.paymentStatus").value("PENDING")).andReturn().getResponse().getContentAsString();
        String id=json.readTree(response).path("order").path("id").asText();
        when(gateway.verifyCallback(any())).thenReturn(json.createObjectNode().put("app_trans_id",id).put("app_user",user.accountId().toString()).put("amount",100000).put("zp_trans_id","555"+System.nanoTime()));
        mvc.perform(post("/api/payments/zalopay/callback").contentType("application/json").content("{}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.return_code").value(1));
        mvc.perform(post("/api/wallet/zalopay/pending").contentType("application/json").content(json.writeValueAsString(Map.of("cardId",cardId,"pin","123456"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.orders[0].id").value(id));
        when(card.topupFromPayment(any(),any(),any(),anyString())).thenReturn(Map.of("balance",150000));
        mvc.perform(post("/api/wallet/zalopay/"+id+"/claim").contentType("application/json").content(json.writeValueAsString(Map.of("cardId",cardId,"pin","123456"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.balance").value(150000));
        assertEquals("CREDITED",credit(id));
    }
}
