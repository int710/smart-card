package locker.integration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.ObjectMapper;

import locker.features.admin.api.AdminAuthController;
import locker.features.card.application.CardContext;
import locker.features.card.application.SmartCardService;
import locker.features.card.domain.CardException;
import locker.features.payment.application.TopupService;
import locker.features.payment.infrastructure.SePayGateway;
import locker.features.user.application.UserAccountService;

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

/**
 * Real PostgreSQL in a disposable schema, mocked provider and PC/SC; never charges or writes a real
 * card.
 */
@SpringBootTest(
        properties = {
            "spring.main.banner-mode=off",
            "locker.legacy-json-path=target/nonexistent-topup-import.json"
        })
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@EnabledIfEnvironmentVariable(named = "LOCKER_RUN_DB_TESTS", matches = "true")
class TopupFlowTest {
    static final String SCHEMA =
            "locker_it_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);

    @DynamicPropertySource
    static void schema(DynamicPropertyRegistry r) {
        r.add("spring.flyway.schemas", () -> SCHEMA);
        r.add("spring.flyway.default-schema", () -> SCHEMA);
        r.add("spring.datasource.hikari.schema", () -> SCHEMA);
        r.add("spring.jpa.properties.hibernate.default_schema", () -> SCHEMA);
    }

    @Autowired JdbcTemplate db;
    @Autowired TopupService topups;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockBean SePayGateway gateway;
    @MockBean SmartCardService card;
    UserAccountService.Identity user;
    String cardId, token;

    @BeforeEach
    void fixture() {
        reset(gateway, card);
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        String profile = "U" + suffix;
        cardId = "KOS" + suffix;
        UUID account = UUID.randomUUID();
        user = new UserAccountService.Identity(account, profile, "user_" + suffix);
        db.update(
                "INSERT INTO user_profiles(profile_code,full_name) VALUES (?,?)", profile, "Demo");
        db.update(
                "INSERT INTO user_accounts(id,profile_code,username,password_hash) VALUES"
                        + " (?,?,?,?)",
                account,
                profile,
                user.username(),
                "unused-test-hash");
        db.update(
                "INSERT INTO"
                    + " card_accounts(card_id,profile_code,assigned_username,lifecycle_status,balance,card_revision)"
                    + " VALUES (?,?,?,'ACTIVE',50000,1)",
                cardId,
                profile,
                user.username());
        token = UUID.randomUUID().toString();
        db.update(
                "INSERT INTO user_access_tokens(token_hash,account_id,expires_at) VALUES"
                        + " (?,?,CURRENT_TIMESTAMP+INTERVAL '1 hour')",
                UserAccountService.tokenHash(token),
                account);
        when(card.ensureCard(any())).thenReturn(cardId);
        when(card.isConnected()).thenReturn(true);
        when(gateway.checkoutUrl(anyString()))
                .thenAnswer(
                        a -> "http://localhost:7816/payments/sepay/checkout/" + a.getArgument(0));
        when(gateway.form(anyString(), anyLong())).thenReturn("<form>SePay</form>");
        when(gateway.query(anyString()))
                .thenReturn(json.createObjectNode().put("status", "PENDING"));
    }

    @AfterAll
    void cleanup() {
        assertTrue(SCHEMA.matches("locker_it_[a-f0-9]{12}"));
        db.execute("DROP SCHEMA " + SCHEMA + " CASCADE");
    }

    Map<String, Object> create() {
        return topups.create(user, cardId, 100000L, UUID.randomUUID());
    }

    String paidOrder() {
        String id = (String) create().get("id");
        when(gateway.query(id))
                .thenReturn(
                        json.createObjectNode()
                                .put("status", "PAID")
                                .put("amount", 100000)
                                .put("transactionId", "txn-" + System.nanoTime()));
        topups.refresh(user, id);
        return id;
    }

    String credit(String id) {
        return db.queryForObject(
                "SELECT credit_status FROM payment_orders WHERE id=?", String.class, id);
    }

    @Test
    void checkoutIsIdempotentAndOnlyAuthenticatedQueryCanConfirm() {
        var key = UUID.randomUUID();
        var order = topups.create(user, cardId, 100000, key);
        String id = (String) order.get("id");
        assertEquals("SEPAY", order.get("provider"));
        assertEquals(id, topups.create(user, cardId, 100000, key).get("id"));
        String token =
                db.queryForObject(
                        "SELECT checkout_token::text FROM payment_orders WHERE id=?",
                        String.class,
                        id);
        assertTrue(topups.checkout(token).contains("SePay"));
        when(gateway.query(id))
                .thenReturn(
                        json.createObjectNode()
                                .put("status", "PAID")
                                .put("amount", 100000)
                                .put("transactionId", "sepay-test-uuid"));
        assertEquals("PAID", topups.refresh(user, id).get("paymentStatus"));
        assertThrows(IllegalArgumentException.class, () -> topups.checkout(token));
        assertEquals("WAITING", credit(id));
        verifyNoInteractions(card);
    }

    @Test
    void expiryHidesCheckoutWithoutAssumingPaymentFailure() {
        var order = create();
        String id = (String) order.get("id");
        assertNotNull(order.get("checkoutPath"));
        db.update(
                "UPDATE payment_orders SET created_at=now()-interval '16 minutes' WHERE id=?", id);
        var expired = topups.refresh(user, id);
        assertEquals("PENDING", expired.get("paymentStatus"));
        assertEquals(0L, expired.get("paymentRemainingMs"));
        assertNull(expired.get("checkoutPath"));
        assertNull(expired.get("orderUrl"));
        verifyNoInteractions(card);
    }

    @Test
    void createIsIdempotentAndDoesNotChangeChipSnapshot() {
        UUID key = UUID.randomUUID();
        var first = topups.create(user, cardId, 100000, key);
        var second = topups.create(user, cardId, 100000, key);
        assertEquals(first.get("id"), second.get("id"));
        verify(gateway, times(1)).checkoutUrl(anyString());
        assertThrows(
                IllegalArgumentException.class, () -> topups.create(user, cardId, 200000, key));
        assertEquals(
                50000,
                db.queryForObject(
                        "SELECT balance FROM card_accounts WHERE card_id=?", Long.class, cardId));
        verifyNoInteractions(card);
    }

    @Test
    void duplicateConfirmationDoesNotGrantTwoClaims() {
        String id = paidOrder();
        topups.refresh(user, id);
        assertEquals("WAITING", credit(id));
        when(card.topupFromPayment(any(), any(), any(), eq("TOPUP:" + id)))
                .thenReturn(Map.of("balance", 150000));
        topups.claim(new CardContext(), id, cardId, "123456");
        assertEquals("CREDITED", credit(id));
        assertThrows(
                IllegalArgumentException.class,
                () -> topups.claim(new CardContext(), id, cardId, "123456"));
        verify(card, times(1)).topupFromPayment(any(), any(), any(), anyString());
    }

    @Test
    void pendingUsesExistingSessionAndClaimRetainsItAfterSuccess() {
        String id = paidOrder();
        var pending = topups.pending(new CardContext(), cardId);
        assertEquals(1, ((List<?>) pending.get("orders")).size());
        verify(card).requireVerifiedSession(any());
        verify(card, never()).verifyPin(any(), any());
        verify(card, never()).logout(any());
        when(card.topupFromPayment(any(), any(), any(), eq("TOPUP:" + id)))
                .thenReturn(Map.of("balance", 150000));
        topups.claim(new CardContext(), id, cardId, "123456");
        verify(card).verifyPin(any(), eq("123456"));
        verify(card, never()).logout(any());
    }

    @Test
    void pendingRequiresVerifiedSessionAndCorrectCard() {
        paidOrder();
        doThrow(new CardException("Chưa xác minh", 403, "6982", null))
                .when(card)
                .requireVerifiedSession(any());
        assertThrows(CardException.class, () -> topups.pending(new CardContext(), cardId));
        assertThrows(
                IllegalArgumentException.class,
                () -> topups.pending(new CardContext(), "OTHER-CARD"));
        verify(card, never()).topupFromPayment(any(), any(), any(), anyString());
    }

    @Test
    void rejectedClaimStillClosesTheVerifiedPinSession() {
        String id = paidOrder();
        db.update("UPDATE payment_orders SET credit_status='REVIEW' WHERE id=?", id);

        assertThrows(
                IllegalArgumentException.class,
                () -> topups.claim(new CardContext(), id, cardId, "123456"));

        verify(card).verifyPin(any(), eq("123456"));
        verify(card).logout(any());
        verify(card, never()).topupFromPayment(any(), any(), any(), anyString());
        assertEquals("REVIEW", credit(id));
    }

    @Test
    void listingReconcilesOnlyTheCurrentAccount() {
        String previousId = paidOrder();
        String previousCard = cardId;
        var previousUser = user;
        db.update("UPDATE payment_orders SET credit_status='REVIEW' WHERE id=?", previousId);
        db.update(
                "INSERT INTO"
                    + " card_operations(id,card_id,operation_type,status,amount,details,created_at)"
                    + " VALUES (?,?,'TOPUP','SUCCEEDED',100000,?,CURRENT_TIMESTAMP)",
                UUID.randomUUID(),
                previousCard,
                "TOPUP:" + previousId);

        fixture();
        topups.list(user);
        assertEquals("REVIEW", credit(previousId));

        topups.list(previousUser);
        assertEquals("CREDITED", credit(previousId));
    }

    @Test
    void pollingPrioritizesUnqueriedOrdersAndContinuesTheNextBatch() {
        // Các fixture khác cùng schema không tham gia kịch bản hàng đợi này.
        db.update("UPDATE payment_orders SET checked_at=created_at+INTERVAL '17 minutes'");
        when(gateway.configured()).thenReturn(true);
        for (int index = 0; index < 10; index++) {
            String id = (String) create().get("id");
            db.update(
                    "UPDATE payment_orders SET created_at=CURRENT_TIMESTAMP-INTERVAL '2"
                        + " minutes',checked_at=CURRENT_TIMESTAMP-INTERVAL '61 seconds' WHERE id=?",
                    id);
        }
        String newestId = (String) create().get("id");

        topups.poll();
        verify(gateway).query(newestId);
        verify(gateway, times(10)).query(anyString());

        topups.poll();
        verify(gateway, times(11)).query(anyString());
        verify(gateway, times(1)).query(newestId);
    }

    @Test
    void wrongCardAndWrongPinNeverConsumePaidOrder() {
        String id = paidOrder();
        assertThrows(
                IllegalArgumentException.class,
                () -> topups.claim(new CardContext(), id, "OTHER", "123456"));
        doThrow(new CardException("Sai PIN", 400, "63C2", 2)).when(card).verifyPin(any(), any());
        assertThrows(
                CardException.class, () -> topups.claim(new CardContext(), id, cardId, "000000"));
        assertEquals("WAITING", credit(id));
        verify(card, never()).topupFromPayment(any(), any(), any(), anyString());
    }

    @Test
    void lostConnectionBlocksRetryAndJournalCanConfirmSuccess() {
        String id = paidOrder();
        when(card.topupFromPayment(any(), any(), any(), anyString()))
                .thenThrow(new CardException("Mất kết nối", 409, null, null));
        assertThrows(
                CardException.class, () -> topups.claim(new CardContext(), id, cardId, "123456"));
        assertEquals("REVIEW", credit(id));
        assertThrows(
                IllegalArgumentException.class,
                () -> topups.claim(new CardContext(), id, cardId, "123456"));
        db.update(
                "INSERT INTO"
                    + " card_operations(id,card_id,operation_type,status,amount,details,created_at)"
                    + " VALUES (?,?,'TOPUP','SUCCEEDED',100000,?,CURRENT_TIMESTAMP)",
                UUID.randomUUID(),
                cardId,
                "TOPUP:" + id);
        topups.list(user);
        assertEquals("CREDITED", credit(id));
        verify(card, times(1)).topupFromPayment(any(), any(), any(), anyString());
    }

    @Test
    void queryTransportErrorsKeepOrderPendingAndAllowRetry() {
        String id = (String) create().get("id");
        when(gateway.query(id)).thenThrow(new IllegalStateException("timeout"));
        assertThrows(IllegalStateException.class, () -> topups.refresh(user, id));
        assertEquals("PENDING", topups.list(user).get(0).get("paymentStatus"));
        assertNull(
                db.queryForObject(
                        "SELECT checked_at FROM payment_orders WHERE id=?",
                        java.sql.Timestamp.class,
                        id));
        verifyNoInteractions(card);
    }

    @Test
    void queryConfirmsPaymentAndRejectsAmountMismatch() {
        String id = (String) create().get("id");
        when(gateway.query(id))
                .thenReturn(
                        json.createObjectNode()
                                .put("status", "PAID")
                                .put("amount", 999)
                                .put("transactionId", "123"));
        assertThrows(IllegalArgumentException.class, () -> topups.refresh(user, id));
        assertEquals(
                "PENDING",
                db.queryForObject(
                        "SELECT payment_status FROM payment_orders WHERE id=?", String.class, id));
        db.update("UPDATE payment_orders SET checked_at=NULL WHERE id=?", id);
        when(gateway.query(id))
                .thenReturn(
                        json.createObjectNode()
                                .put("status", "PAID")
                                .put("amount", 100000)
                                .put("transactionId", "987654321"));
        assertEquals("PAID", topups.refresh(user, id).get("paymentStatus"));
    }

    @Test
    void ownerLifecycleAndAdminPermissionsAreEnforced() throws Exception {
        String id = (String) create().get("id");
        var other = new UserAccountService.Identity(UUID.randomUUID(), "OTHER", "other");
        assertThrows(
                locker.features.user.domain.UserForbiddenException.class,
                () -> topups.refresh(other, id));
        assertThrows(
                locker.features.user.domain.UserForbiddenException.class,
                () -> topups.create(other, cardId, 100000, UUID.randomUUID()));
        db.update("UPDATE card_accounts SET lifecycle_status='LOCKED' WHERE card_id=?", cardId);
        assertThrows(
                CardException.class, () -> topups.create(user, cardId, 100000, UUID.randomUUID()));
        mvc.perform(get("/api/user/topups")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/topups")).andExpect(status().isUnauthorized());
        MockHttpSession admin = new MockHttpSession();
        admin.setAttribute(AdminAuthController.AUTHENTICATED, true);
        admin.setAttribute(AdminAuthController.CSRF_TOKEN, "csrf");
        mvc.perform(post("/api/admin/topups/" + id + "/refresh").session(admin))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/user/topups").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orders[0].id").value(id));
    }

    @Test
    void concurrentClaimOnlyCallsChipOnce() throws Exception {
        String id = paidOrder();
        when(card.topupFromPayment(any(), any(), any(), anyString()))
                .thenReturn(Map.of("balance", 150000));
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            var calls =
                    executor.invokeAll(
                            List.<Callable<Boolean>>of(
                                    () -> {
                                        try {
                                            topups.claim(new CardContext(), id, cardId, "123456");
                                            return true;
                                        } catch (IllegalArgumentException e) {
                                            return false;
                                        }
                                    },
                                    () -> {
                                        try {
                                            topups.claim(new CardContext(), id, cardId, "123456");
                                            return true;
                                        } catch (IllegalArgumentException e) {
                                            return false;
                                        }
                                    }));
            assertNotEquals(calls.get(0).get(), calls.get(1).get());
        } finally {
            executor.shutdownNow();
        }
        verify(card, times(1)).topupFromPayment(any(), any(), any(), anyString());
    }

    @Test
    void providerCancellationStopsCheckout() {
        String id = (String) create().get("id");
        when(gateway.query(id)).thenReturn(json.createObjectNode().put("status", "FAILED"));
        var order = topups.refresh(user, id);
        assertEquals("FAILED", order.get("paymentStatus"));
        assertNull(order.get("orderUrl"));
        assertEquals("WAITING", credit(id));
    }

    @Test
    void mobileCreateQueryAndKioskClaimHttpRoundTrip() throws Exception {
        String response =
                mvc.perform(
                                post("/api/user/topups")
                                        .header("Authorization", "Bearer " + token)
                                        .contentType("application/json")
                                        .content(
                                                json.writeValueAsString(
                                                        Map.of(
                                                                "cardId",
                                                                cardId,
                                                                "amount",
                                                                100000,
                                                                "requestKey",
                                                                UUID.randomUUID().toString()))))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.order.paymentStatus").value("PENDING"))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        String id = json.readTree(response).path("order").path("id").asText();
        when(gateway.query(id))
                .thenReturn(
                        json.createObjectNode()
                                .put("status", "PAID")
                                .put("amount", 100000)
                                .put("transactionId", "http-test-txn"));
        mvc.perform(
                        post("/api/user/topups/" + id + "/refresh")
                                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.order.paymentStatus").value("PAID"));
        mvc.perform(
                        post("/api/wallet/topups/pending")
                                .contentType("application/json")
                                .content(json.writeValueAsString(Map.of("cardId", cardId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orders[0].id").value(id));
        verify(card).requireVerifiedSession(any());
        verify(card, never()).verifyPin(any(), any());
        when(card.topupFromPayment(any(), any(), any(), anyString()))
                .thenReturn(Map.of("balance", 150000));
        mvc.perform(
                        post("/api/wallet/topups/" + id + "/claim")
                                .contentType("application/json")
                                .content(
                                        json.writeValueAsString(
                                                Map.of("cardId", cardId, "pin", "123456"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(150000));
        assertEquals("CREDITED", credit(id));
    }

    @Test
    void upgradeFromV10PreservesLegacyCardIdentityAndFunds() {
        String upgradeSchema =
                "locker_upgrade_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        try {
            org.flywaydb.core.Flyway.configure()
                    .dataSource(db.getDataSource())
                    .schemas(upgradeSchema)
                    .defaultSchema(upgradeSchema)
                    .target("10")
                    .load()
                    .migrate();
            String legacy = "KOS2612110000001";
            db.update(
                    "INSERT INTO "
                            + upgradeSchema
                            + ".card_accounts(card_id,chip_id,balance,lifecycle_status) VALUES"
                            + " (?,?,50000,'ACTIVE')",
                    legacy,
                    locker.features.card.domain.CardIdCodec.chipId(legacy));
            db.update(
                    "INSERT INTO "
                            + upgradeSchema
                            + ".card_id_reservations(card_id,chip_id,date_key,serial_number) VALUES"
                            + " (?,?,?,1)",
                    legacy,
                    locker.features.card.domain.CardIdCodec.chipId(legacy),
                    "261211");
            org.flywaydb.core.Flyway.configure()
                    .dataSource(db.getDataSource())
                    .schemas(upgradeSchema)
                    .defaultSchema(upgradeSchema)
                    .target("12")
                    .load()
                    .migrate();
            assertEquals(
                    50000,
                    db.queryForObject(
                            "SELECT balance FROM "
                                    + upgradeSchema
                                    + ".card_accounts WHERE card_id=?",
                            Long.class,
                            legacy));
            assertEquals(
                    2,
                    db.queryForObject(
                            "SELECT nextval('" + upgradeSchema + ".kiosk_card_serial')",
                            Long.class));
            db.update(
                    "INSERT INTO "
                            + upgradeSchema
                            + ".card_accounts(card_id,chip_id,balance,lifecycle_status,pin_change_required)"
                            + " VALUES (?,?,0,'ISSUED_INACTIVE',TRUE)",
                    "KIOSK202612240000002",
                    locker.features.card.domain.CardIdCodec.chipId("KIOSK202612240000002"));
            assertEquals(
                    2,
                    db.queryForObject(
                            "SELECT COUNT(*) FROM " + upgradeSchema + ".card_accounts",
                            Integer.class));
        } finally {
            assertTrue(upgradeSchema.matches("locker_upgrade_[a-f0-9]{12}"));
            db.execute("DROP SCHEMA IF EXISTS " + upgradeSchema + " CASCADE");
        }
    }

    @Test
    void upgradePreservesLegacyPaidOrderAndJournalForReconciliation() {
        String schema =
                "locker_upgrade_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        try {
            var flyway =
                    org.flywaydb.core.Flyway.configure()
                            .dataSource(db.getDataSource())
                            .schemas(schema)
                            .defaultSchema(schema);
            flyway.target("16").load().migrate();
            UUID account = UUID.randomUUID();
            db.update(
                    "INSERT INTO "
                            + schema
                            + ".user_profiles(profile_code,full_name) VALUES ('TEST','Demo')");
            db.update(
                    "INSERT INTO "
                            + schema
                            + ".user_accounts(id,profile_code,username,password_hash) VALUES"
                            + " (?,'TEST','demo','test')",
                    account);
            db.update(
                    "INSERT INTO "
                            + schema
                            + ".card_accounts(card_id,profile_code,balance,lifecycle_status) VALUES"
                            + " ('CARD','TEST',150000,'ACTIVE')");
            db.update(
                    "INSERT INTO "
                            + schema
                            + ".payment_orders(id,account_id,card_id,request_key,amount,payment_status,credit_status,provider_transaction)"
                            + " VALUES ('old-order',?,'CARD',?,100000,'PAID','REVIEW','old-txn')",
                    account,
                    UUID.randomUUID());
            db.update(
                    "INSERT INTO "
                            + schema
                            + ".card_operations(id,card_id,operation_type,status,amount,details,created_at)"
                            + " VALUES (?,'CARD','TOPUP','SUCCEEDED',100000,?,CURRENT_TIMESTAMP)",
                    UUID.randomUUID(),
                    "ZALOPAY:old-order");
            flyway.target("17").load().migrate();
            assertEquals(
                    "LEGACY",
                    db.queryForObject(
                            "SELECT provider FROM "
                                    + schema
                                    + ".payment_orders WHERE id='old-order'",
                            String.class));
            assertEquals(
                    "PAID",
                    db.queryForObject(
                            "SELECT payment_status FROM "
                                    + schema
                                    + ".payment_orders WHERE id='old-order'",
                            String.class));
            assertEquals(
                    "TOPUP:old-order",
                    db.queryForObject(
                            "SELECT details FROM " + schema + ".card_operations", String.class));
            assertEquals(
                    150000L,
                    db.queryForObject(
                            "SELECT balance FROM " + schema + ".card_accounts", Long.class));
        } finally {
            assertTrue(schema.matches("locker_upgrade_[a-f0-9]{12}"));
            db.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
        }
    }
}
