package locker.integration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import locker.features.admin.api.AdminAuthController;
import locker.features.card.application.SmartCardService;
import locker.features.card.domain.CardException;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.*;

/**
 * Runs migrations and API checks in a unique disposable PostgreSQL schema, never the live schema.
 */
@SpringBootTest(
        properties = {
            "spring.main.banner-mode=off",
            "locker.legacy-json-path=target/nonexistent-test-import.json"
        })
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@EnabledIfEnvironmentVariable(named = "LOCKER_RUN_DB_TESTS", matches = "true")
class UserAccountFlowTest {
    static final String SCHEMA =
            "locker_it_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);

    @DynamicPropertySource
    static void schema(DynamicPropertyRegistry registry) {
        registry.add("spring.flyway.schemas", () -> SCHEMA);
        registry.add("spring.flyway.default-schema", () -> SCHEMA);
        registry.add("spring.datasource.hikari.schema", () -> SCHEMA);
        registry.add("spring.jpa.properties.hibernate.default_schema", () -> SCHEMA);
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate db;
    @Autowired locker.features.card.application.CardArchiveService archive;
    @Autowired locker.features.card.application.CardIdAllocator identifiers;
    @MockBean SmartCardService card;
    MockHttpSession admin;

    @BeforeEach
    void setup() {
        reset(card);
        admin = new MockHttpSession();
        admin.setAttribute(AdminAuthController.AUTHENTICATED, true);
        admin.setAttribute(AdminAuthController.CSRF_TOKEN, "test-csrf");
    }

    @AfterAll
    void cleanup() {
        assertTrue(SCHEMA.matches("locker_it_[a-f0-9]{12}"));
        db.execute("DROP SCHEMA " + SCHEMA + " CASCADE");
    }

    JsonNode adminPost(String url, Map<String, Object> body, int status) throws Exception {
        return adminWrite("POST", url, body, status);
    }

    JsonNode adminWrite(String method, String url, Map<String, Object> body, int status)
            throws Exception {
        var result =
                mvc.perform(
                                request(HttpMethod.valueOf(method), url)
                                        .session(admin)
                                        .header("X-CSRF-Token", "test-csrf")
                                        .contentType("application/json")
                                        .content(json.writeValueAsBytes(body)))
                        .andExpect(status().is(status))
                        .andReturn();
        return json.readTree(result.getResponse().getContentAsByteArray());
    }

    final Map<String, JsonNode> generatedCredentials = new HashMap<>();

    String profile(String name) throws Exception {
        var created =
                adminPost(
                        "/api/admin/profiles",
                        Map.of(
                                "fullName",
                                name,
                                "dateOfBirth",
                                "2000-01-01",
                                "hometown",
                                "Hanoi",
                                "email",
                                "test@example.com"),
                        200);
        String code = created.path("profile").path("code").asText();
        generatedCredentials.put(code, created.path("credentials"));
        return code;
    }

    String account(String profile, String username) throws Exception {
        // Các ca nghiệp vụ dùng tài khoản đã hoàn tất đổi mật khẩu lần đầu.
        db.update(
                "UPDATE user_accounts SET username=?,password_hash=?,password_change_required=FALSE"
                        + " WHERE profile_code=?",
                username,
                locker.shared.security.PasswordHasher.hash("Fixture-Password-2026"),
                profile);
        var result =
                mvc.perform(
                                post("/api/user/auth/login")
                                        .contentType("application/json")
                                        .content(
                                                json.writeValueAsBytes(
                                                        Map.of(
                                                                "username",
                                                                username.toUpperCase(Locale.ROOT),
                                                                "password",
                                                                "Fixture-Password-2026"))))
                        .andExpect(status().isOk())
                        .andReturn();
        return json.readTree(result.getResponse().getContentAsString())
                .path("accessToken")
                .asText();
    }

    JsonNode userPost(String path, String token, Map<String, Object> body, int expected)
            throws Exception {
        return json.readTree(
                mvc.perform(
                                post(path)
                                        .header("Authorization", "Bearer " + token)
                                        .contentType("application/json")
                                        .content(json.writeValueAsBytes(body)))
                        .andExpect(status().is(expected))
                        .andReturn()
                        .getResponse()
                        .getContentAsString());
    }

    @Test
    void adminCanReadAndUpdateProfileWithoutChangingAccountOrIssuedCard() throws Exception {
        String code = profile("CRUD original owner");
        String username = generatedCredentials.get(code).path("username").asText();
        String token = account(code, username);
        when(card.provision(
                        any(),
                        anyString(),
                        anyMap(),
                        anyString(),
                        anyString(),
                        nullable(String.class)))
                .thenReturn(8L);
        String cardId =
                adminPost("/api/admin/profiles/" + code + "/issue-card", Map.of(), 200)
                        .path("card")
                        .path("cardId")
                        .asText();
        var cardBefore = db.queryForMap("SELECT * FROM card_accounts WHERE card_id=?", cardId);
        var accountBefore =
                db.queryForMap("SELECT * FROM user_accounts WHERE profile_code=?", code);
        clearInvocations(card);
        mvc.perform(get("/api/admin/profiles/" + code).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profile.fullName").value("CRUD original owner"))
                .andExpect(jsonPath("$.credentials").doesNotExist())
                .andExpect(jsonPath("$.profile.passwordHash").doesNotExist())
                .andExpect(header().string("Cache-Control", "no-store"));
        var updated =
                adminWrite(
                        "PUT",
                        "/api/admin/profiles/" + code,
                        Map.of(
                                "fullName",
                                "  Nguyễn Văn Mới  ",
                                "dateOfBirth",
                                "1999-05-21",
                                "hometown",
                                "Huế",
                                "phone",
                                "0912345678",
                                "email",
                                "new@example.com"),
                        200);
        assertEquals("Nguyễn Văn Mới", updated.path("profile").path("fullName").asText());
        assertEquals(username, updated.path("profile").path("username").asText());
        assertFalse(updated.has("credentials"));
        mvc.perform(get("/api/user/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profile.dateOfBirth").value("1999-05-21"))
                .andExpect(jsonPath("$.profile.hometown").value("Huế"))
                .andExpect(jsonPath("$.profile.phone").value("0912345678"))
                .andExpect(jsonPath("$.profile.email").value("new@example.com"));
        mvc.perform(get("/api/admin/profiles").session(admin).param("query", "Nguyễn Văn Mới"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profiles[0].code").value(code));
        assertEquals(
                accountBefore,
                db.queryForMap("SELECT * FROM user_accounts WHERE profile_code=?", code));
        assertEquals(
                cardBefore, db.queryForMap("SELECT * FROM card_accounts WHERE card_id=?", cardId));
        verifyNoInteractions(card);
    }

    @Test
    void profileUpdateValidatesFieldsAndLeavesTheOriginalOnFailure() throws Exception {
        String code = profile("CRUD validation owner");
        var before = db.queryForMap("SELECT * FROM user_profiles WHERE profile_code=?", code);
        for (Map<String, Object> body :
                List.<Map<String, Object>>of(
                        Map.of("fullName", " "),
                        Map.of("fullName", "á".repeat(33)),
                        Map.of("fullName", "Valid", "phone", "123"),
                        Map.of("fullName", "Valid", "email", "invalid"),
                        Map.of("fullName", "Valid", "dateOfBirth", "2000-02-30"),
                        Map.of("fullName", "Valid", "dateOfBirth", "9999-01-01"),
                        Map.of("fullName", "Valid", "username", "changed"),
                        Map.of("fullName", "Valid", "passwordChangeRequired", false))) {
            adminWrite("PUT", "/api/admin/profiles/" + code, body, 400);
            assertEquals(
                    before,
                    db.queryForMap("SELECT * FROM user_profiles WHERE profile_code=?", code));
        }
    }

    @Test
    void deletingUnusedProfileHidesItDisablesAccountAndRevokesEverySession() throws Exception {
        String code = profile("CRUD delete owner");
        String username = generatedCredentials.get(code).path("username").asText();
        String token = account(code, username);
        String secondToken = account(code, username);
        UUID accountId =
                db.queryForObject(
                        "SELECT id FROM user_accounts WHERE profile_code=?", UUID.class, code);
        adminWrite("DELETE", "/api/admin/profiles/" + code, Map.of(), 200);
        assertNotNull(
                db.queryForObject(
                        "SELECT deleted_at FROM user_profiles WHERE profile_code=?",
                        java.sql.Timestamp.class,
                        code));
        assertEquals(
                false,
                db.queryForObject(
                        "SELECT enabled FROM user_accounts WHERE id=?", Boolean.class, accountId));
        assertEquals(
                0,
                db.queryForObject(
                        "SELECT COUNT(*) FROM user_access_tokens WHERE account_id=?",
                        Integer.class,
                        accountId));
        for (String sessionToken : List.of(token, secondToken)) {
            mvc.perform(get("/api/user/me").header("Authorization", "Bearer " + sessionToken))
                    .andExpect(status().isUnauthorized());
        }
        userPost(
                "/api/user/auth/login",
                "",
                Map.of("username", username, "password", "Fixture-Password-2026"),
                401);
        mvc.perform(get("/api/admin/profiles/" + code).session(admin))
                .andExpect(status().isNotFound());
        adminWrite("PUT", "/api/admin/profiles/" + code, Map.of("fullName", "Missing"), 404);
        adminWrite("DELETE", "/api/admin/profiles/" + code, Map.of(), 404);

        String legacy = "U" + UUID.randomUUID().toString().replace("-", "").substring(0, 15);
        db.update(
                "INSERT INTO user_profiles(profile_code,full_name) VALUES (?,?)",
                legacy,
                "Unused legacy");
        adminWrite("DELETE", "/api/admin/profiles/" + legacy, Map.of(), 200);
    }

    @Test
    void deletionRequiresEveryCardRevokedAndPreservesCardAndPaymentHistory() throws Exception {
        String code = profile("CRUD linked owner");
        String token = account(code, generatedCredentials.get(code).path("username").asText());
        UUID accountId =
                db.queryForObject(
                        "SELECT id FROM user_accounts WHERE profile_code=?", UUID.class, code);
        when(card.provision(
                        any(),
                        anyString(),
                        anyMap(),
                        anyString(),
                        anyString(),
                        nullable(String.class)))
                .thenReturn(8L);
        String cardId =
                adminPost("/api/admin/profiles/" + code + "/issue-card", Map.of(), 200)
                        .path("card")
                        .path("cardId")
                        .asText();
        for (String state : List.of("ISSUED_INACTIVE", "ACTIVE", "LOCKED", "PERSONALIZING")) {
            db.update("UPDATE card_accounts SET lifecycle_status=? WHERE card_id=?", state, cardId);
            var rejected = adminWrite("DELETE", "/api/admin/profiles/" + code, Map.of(), 409);
            assertEquals(
                    "Phải thu hồi tất cả thẻ của hồ sơ trước khi xóa.",
                    rejected.path("error").asText());
        }
        db.update(
                "UPDATE card_accounts SET lifecycle_status='ACTIVE',deleted_at=CURRENT_TIMESTAMP"
                        + " WHERE card_id=?",
                cardId);
        adminWrite("DELETE", "/api/admin/profiles/" + code, Map.of(), 409);
        mvc.perform(get("/api/user/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        assertNull(
                db.queryForObject(
                        "SELECT deleted_at FROM user_profiles WHERE profile_code=?",
                        java.sql.Timestamp.class,
                        code));

        db.update("UPDATE card_accounts SET deleted_at=NULL WHERE card_id=?", cardId);
        when(card.manageCard(any(), eq(cardId), anyString(), eq("revoke"), isNull()))
                .thenReturn(Map.of("appletState", 4, "revision", 9L));
        adminPost(
                "/api/admin/virtual-cards/" + cardId + "/action", Map.of("action", "revoke"), 200);
        String replacement =
                adminPost("/api/admin/profiles/" + code + "/issue-card", Map.of(), 200)
                        .path("card")
                        .path("cardId")
                        .asText();
        adminWrite("DELETE", "/api/admin/profiles/" + code, Map.of(), 409);
        when(card.manageCard(any(), eq(replacement), anyString(), eq("revoke"), isNull()))
                .thenReturn(Map.of("appletState", 4, "revision", 9L));
        adminPost(
                "/api/admin/virtual-cards/" + replacement + "/action",
                Map.of("action", "revoke"),
                200);

        String orderId = UUID.randomUUID().toString();
        db.update(
                "INSERT INTO payment_orders(id,account_id,card_id,request_key,amount)"
                        + " SELECT ?,id,?,?,1000 FROM user_accounts WHERE profile_code=?",
                orderId,
                cardId,
                UUID.randomUUID(),
                code);
        db.update(
                "INSERT INTO rentals(locker_id,card_id,status,start_at,hourly_rate,paid)"
                        + " VALUES (1,?,'COMPLETED',CURRENT_TIMESTAMP,1000,1000)",
                cardId);
        adminPost(
                "/api/admin/virtual-cards/" + cardId + "/action", Map.of("action", "delete"), 200);
        var cardsBefore =
                db.queryForList(
                        "SELECT * FROM card_accounts WHERE profile_code=? ORDER BY card_id", code);
        clearInvocations(card);
        adminWrite("DELETE", "/api/admin/profiles/" + code, Map.of(), 200);
        assertEquals(
                cardsBefore,
                db.queryForList(
                        "SELECT * FROM card_accounts WHERE profile_code=? ORDER BY card_id", code));
        assertEquals(
                1,
                db.queryForObject(
                        "SELECT COUNT(*) FROM payment_orders WHERE id=?", Integer.class, orderId));
        assertEquals(
                1,
                db.queryForObject(
                        "SELECT COUNT(*) FROM rentals WHERE card_id=?", Integer.class, cardId));
        assertEquals(
                false,
                db.queryForObject(
                        "SELECT enabled FROM user_accounts WHERE id=?", Boolean.class, accountId));
        assertEquals(
                0,
                db.queryForObject(
                        "SELECT COUNT(*) FROM user_access_tokens WHERE account_id=?",
                        Integer.class,
                        accountId));
        mvc.perform(get("/api/user/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/profiles").session(admin).param("query", code))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profiles").isEmpty());
        mvc.perform(get("/api/admin/profiles/" + code).session(admin))
                .andExpect(status().isNotFound());
        adminPost("/api/admin/profiles/" + code + "/account", Map.of(), 404);
        adminPost("/api/admin/profiles/" + code + "/issue-card", Map.of(), 404);
        adminPost(
                "/api/admin/virtual-cards/" + replacement + "/action",
                Map.of("action", "restore"),
                404);
        verifyNoInteractions(card);
    }

    @Test
    void profileCrudRequiresAdminSessionAndCsrfForMutations() throws Exception {
        String code = profile("CRUD authorization owner");
        String url = "/api/admin/profiles/" + code;
        mvc.perform(get(url)).andExpect(status().isUnauthorized());
        for (HttpMethod method : List.of(HttpMethod.PUT, HttpMethod.DELETE)) {
            mvc.perform(
                            request(method, url)
                                    .contentType("application/json")
                                    .content("{\"fullName\":\"Unauthorized\"}"))
                    .andExpect(status().isUnauthorized());
            mvc.perform(
                            request(method, url)
                                    .session(admin)
                                    .contentType("application/json")
                                    .content("{\"fullName\":\"Unauthorized\"}"))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(get(url).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profile.fullName").value("CRUD authorization owner"));
    }

    @Test
    void adminCanReissueAnUnhandedTemporaryPasswordAndForceItsChange() throws Exception {
        String code = profile("Forgotten handoff owner");
        var original = generatedCredentials.get(code);
        String username = original.path("username").asText();
        var response =
                mvc.perform(
                                post("/api/admin/profiles/" + code + "/reset-password")
                                        .session(admin)
                                        .header("X-CSRF-Token", "test-csrf")
                                        .contentType("application/json")
                                        .content("{}"))
                        .andExpect(status().isOk())
                        .andExpect(header().string("Cache-Control", "no-store"))
                        .andReturn()
                        .getResponse();
        var reset = json.readTree(response.getContentAsByteArray());
        String temporary = reset.path("credentials").path("temporaryPassword").asText();
        assertEquals(username, reset.path("credentials").path("username").asText());
        assertNotEquals(original.path("temporaryPassword").asText(), temporary);
        assertTrue(temporary.length() >= 20);
        assertTrue(reset.path("profile").path("passwordChangeRequired").asBoolean());
        String hash =
                db.queryForObject(
                        "SELECT password_hash FROM user_accounts WHERE profile_code=?",
                        String.class,
                        code);
        assertNotEquals(temporary, hash);
        assertTrue(locker.shared.security.PasswordHasher.verify(temporary, hash));
        userPost(
                "/api/user/auth/login",
                "",
                Map.of(
                        "username",
                        username,
                        "password",
                        original.path("temporaryPassword").asText()),
                401);
        var login =
                userPost(
                        "/api/user/auth/login",
                        "",
                        Map.of("username", username, "password", temporary),
                        200);
        String token = login.path("accessToken").asText();
        mvc.perform(get("/api/user/cards").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        var changed =
                userPost(
                        "/api/user/auth/change-password",
                        token,
                        Map.of(
                                "currentPassword",
                                temporary,
                                "newPassword",
                                "Recovered-Password-2026"),
                        200);
        assertFalse(changed.path("profile").path("passwordChangeRequired").asBoolean());
        mvc.perform(
                        get("/api/user/cards")
                                .header(
                                        "Authorization",
                                        "Bearer " + changed.path("accessToken").asText()))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/profiles/" + code).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.credentials").doesNotExist())
                .andExpect(jsonPath("$.profile.temporaryPassword").doesNotExist());
    }

    @Test
    void passwordResetRevokesAllSessionsClearsTemporaryLockAndPreservesIssuedCard()
            throws Exception {
        String code = profile("Reset existing account owner");
        String username = generatedCredentials.get(code).path("username").asText();
        String firstToken = account(code, username), secondToken = account(code, username);
        when(card.provision(
                        any(),
                        anyString(),
                        anyMap(),
                        anyString(),
                        anyString(),
                        nullable(String.class)))
                .thenReturn(8L);
        String cardId =
                adminPost("/api/admin/profiles/" + code + "/issue-card", Map.of(), 200)
                        .path("card")
                        .path("cardId")
                        .asText();
        var profileBefore =
                db.queryForMap("SELECT * FROM user_profiles WHERE profile_code=?", code);
        var cardBefore = db.queryForMap("SELECT * FROM card_accounts WHERE card_id=?", cardId);
        UUID id =
                db.queryForObject(
                        "SELECT id FROM user_accounts WHERE profile_code=?", UUID.class, code);
        db.update(
                "UPDATE user_accounts SET failed_attempts=5,locked_until=CURRENT_TIMESTAMP +"
                        + " INTERVAL '15 minutes' WHERE id=?",
                id);
        clearInvocations(card);
        var reset = adminPost("/api/admin/profiles/" + code + "/reset-password", Map.of(), 200);
        String temporary = reset.path("credentials").path("temporaryPassword").asText();
        var accountAfter = db.queryForMap("SELECT * FROM user_accounts WHERE id=?", id);
        assertEquals(username, accountAfter.get("username"));
        assertEquals(true, accountAfter.get("enabled"));
        assertEquals(true, accountAfter.get("password_change_required"));
        assertEquals(0, accountAfter.get("failed_attempts"));
        assertNull(accountAfter.get("locked_until"));
        assertEquals(
                0,
                db.queryForObject(
                        "SELECT COUNT(*) FROM user_access_tokens WHERE account_id=?",
                        Integer.class,
                        id));
        for (String token : List.of(firstToken, secondToken))
            mvc.perform(get("/api/user/me").header("Authorization", "Bearer " + token))
                    .andExpect(status().isUnauthorized());
        userPost(
                "/api/user/auth/login",
                "",
                Map.of("username", username, "password", "Fixture-Password-2026"),
                401);
        String temporaryToken =
                userPost(
                                "/api/user/auth/login",
                                "",
                                Map.of("username", username, "password", temporary),
                                200)
                        .path("accessToken")
                        .asText();
        var secondReset =
                adminPost("/api/admin/profiles/" + code + "/reset-password", Map.of(), 200);
        String nextTemporary = secondReset.path("credentials").path("temporaryPassword").asText();
        assertNotEquals(temporary, nextTemporary);
        mvc.perform(get("/api/user/me").header("Authorization", "Bearer " + temporaryToken))
                .andExpect(status().isUnauthorized());
        userPost(
                "/api/user/auth/login",
                "",
                Map.of("username", username, "password", temporary),
                401);
        userPost(
                "/api/user/auth/login",
                "",
                Map.of("username", username, "password", nextTemporary),
                200);
        assertEquals(
                profileBefore,
                db.queryForMap("SELECT * FROM user_profiles WHERE profile_code=?", code));
        assertEquals(
                cardBefore, db.queryForMap("SELECT * FROM card_accounts WHERE card_id=?", cardId));
        verifyNoInteractions(card);
    }

    @Test
    void passwordResetRequiresAdminCsrfAndRejectsClientChosenPasswords() throws Exception {
        String code = profile("Reset authorization owner");
        String url = "/api/admin/profiles/" + code + "/reset-password";
        var before = db.queryForMap("SELECT * FROM user_accounts WHERE profile_code=?", code);
        mvc.perform(post(url).contentType("application/json").content("{}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(url).session(admin).contentType("application/json").content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post(url)
                                .session(admin)
                                .header("X-CSRF-Token", "wrong")
                                .contentType("application/json")
                                .content("{}"))
                .andExpect(status().isForbidden());
        adminPost(url, Map.of("password", "Chosen-Password-2026"), 400);
        assertEquals(
                before, db.queryForMap("SELECT * FROM user_accounts WHERE profile_code=?", code));
    }

    @Test
    void passwordResetCannotCreateAccountsOrReactivateDisabledOrDeletedProfiles() throws Exception {
        adminPost("/api/admin/profiles/UMISSING/reset-password", Map.of(), 404);
        String legacy = "U" + UUID.randomUUID().toString().replace("-", "").substring(0, 15);
        db.update(
                "INSERT INTO user_profiles(profile_code,full_name) VALUES (?,?)",
                legacy,
                "No account to reset");
        adminPost("/api/admin/profiles/" + legacy + "/reset-password", Map.of(), 409);
        assertEquals(
                0,
                db.queryForObject(
                        "SELECT COUNT(*) FROM user_accounts WHERE profile_code=?",
                        Integer.class,
                        legacy));
        String code = profile("Disabled reset owner");
        db.update("UPDATE user_accounts SET enabled=FALSE WHERE profile_code=?", code);
        var before = db.queryForMap("SELECT * FROM user_accounts WHERE profile_code=?", code);
        adminPost("/api/admin/profiles/" + code + "/reset-password", Map.of(), 409);
        assertEquals(
                before, db.queryForMap("SELECT * FROM user_accounts WHERE profile_code=?", code));
        adminWrite("DELETE", "/api/admin/profiles/" + code, Map.of(), 200);
        adminPost("/api/admin/profiles/" + code + "/reset-password", Map.of(), 404);
        assertEquals(
                before, db.queryForMap("SELECT * FROM user_accounts WHERE profile_code=?", code));
    }

    @Test
    void generatedAccountRequiresPasswordChangeAndRevokesAllTemporarySessions() throws Exception {
        String code = profile("Auto account owner");
        JsonNode credentials = generatedCredentials.get(code);
        String username = credentials.path("username").asText();
        String temporary = credentials.path("temporaryPassword").asText();
        assertEquals("autoaccountowner", username);
        assertTrue(temporary.length() >= 20);
        String otherCode = profile("Another auto account");
        assertNotEquals(
                temporary, generatedCredentials.get(otherCode).path("temporaryPassword").asText());
        assertNotEquals(
                temporary,
                db.queryForObject(
                        "SELECT password_hash FROM user_accounts WHERE profile_code=?",
                        String.class,
                        code));
        mvc.perform(get("/api/admin/profiles").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.credentials").doesNotExist())
                .andExpect(jsonPath("$.profiles[0].temporaryPassword").doesNotExist())
                .andExpect(header().string("Cache-Control", "no-store"));
        adminPost("/api/admin/profiles/" + code + "/account", Map.of(), 400);

        var login =
                userPost(
                        "/api/user/auth/login",
                        "",
                        Map.of("username", username, "password", temporary),
                        200);
        assertTrue(login.path("profile").path("passwordChangeRequired").asBoolean());
        String token = login.path("accessToken").asText();
        String secondToken =
                userPost(
                                "/api/user/auth/login",
                                "",
                                Map.of("username", username, "password", temporary),
                                200)
                        .path("accessToken")
                        .asText();
        mvc.perform(get("/api/user/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profile.passwordChangeRequired").value(true));
        for (String path :
                List.of("/api/user/cards", "/api/user/topups", "/api/user/cards/ANY/operations"))
            mvc.perform(get(path).header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        userPost(
                "/api/user/topups",
                token,
                Map.of("cardId", "ANY", "amount", 1000, "requestKey", UUID.randomUUID().toString()),
                403);
        userPost(
                "/api/user/auth/change-password",
                token,
                Map.of("currentPassword", "incorrect", "newPassword", "New-Password-2026"),
                400);
        userPost(
                "/api/user/auth/change-password",
                token,
                Map.of("currentPassword", temporary, "newPassword", temporary),
                400);
        userPost(
                "/api/user/auth/change-password",
                token,
                Map.of("currentPassword", temporary, "newPassword", "short"),
                400);
        userPost(
                "/api/user/auth/change-password",
                "",
                Map.of("currentPassword", temporary, "newPassword", "New-Password-2026"),
                401);
        var changed =
                userPost(
                        "/api/user/auth/change-password",
                        token,
                        Map.of("currentPassword", temporary, "newPassword", "New-Password-2026"),
                        200);
        assertFalse(changed.path("profile").path("passwordChangeRequired").asBoolean());
        for (String old : List.of(token, secondToken))
            mvc.perform(get("/api/user/me").header("Authorization", "Bearer " + old))
                    .andExpect(status().isUnauthorized());
        mvc.perform(
                        get("/api/user/cards")
                                .header(
                                        "Authorization",
                                        "Bearer " + changed.path("accessToken").asText()))
                .andExpect(status().isOk());
        userPost(
                "/api/user/auth/login",
                "",
                Map.of("username", username, "password", temporary),
                401);
        var nextLogin =
                userPost(
                        "/api/user/auth/login",
                        "",
                        Map.of("username", username, "password", "New-Password-2026"),
                        200);
        assertFalse(nextLogin.path("profile").path("passwordChangeRequired").asBoolean());
    }

    @Test
    void generatedUsernamesUseNormalizedProfileNamesAndNumberCollisions() throws Exception {
        String first = profile("  Nguyễn   Đặng Ánh  ");
        String second = profile("NGUYEN DANG ANH");
        String third = profile("Nguye\u0302\u0303n Đa\u0323\u0306ng A\u0301nh");
        assertEquals("nguyendanganh", generatedCredentials.get(first).path("username").asText());
        assertEquals("nguyendanganh2", generatedCredentials.get(second).path("username").asText());
        assertEquals("nguyendanganh3", generatedCredentials.get(third).path("username").asText());
        for (String code : List.of(first, second, third)) {
            var credentials = generatedCredentials.get(code);
            var login =
                    userPost(
                            "/api/user/auth/login",
                            "",
                            Map.of(
                                    "username",
                                            credentials
                                                    .path("username")
                                                    .asText()
                                                    .toUpperCase(Locale.ROOT),
                                    "password", credentials.path("temporaryPassword").asText()),
                            200);
            assertEquals(code, login.path("profile").path("code").asText());
        }
    }

    @Test
    void generatedUsernameSuffixFitsTheDatabaseLimit() throws Exception {
        String name = "a".repeat(64);
        String first = profile(name);
        String second = profile(name);
        assertEquals(name, generatedCredentials.get(first).path("username").asText());
        assertEquals(
                "a".repeat(63) + "2", generatedCredentials.get(second).path("username").asText());
    }

    @Test
    void profileWithoutLatinLettersStillGetsANonemptyUsername() throws Exception {
        String code = profile("王明");
        assertTrue(generatedCredentials.get(code).path("username").asText().matches("user[0-9]*"));
    }

    @Test
    void legacyProfileWithoutAccountCanGenerateCredentialsWithoutManualEntry() throws Exception {
        String code = "U" + UUID.randomUUID().toString().replace("-", "").substring(0, 15);
        db.update(
                "INSERT INTO user_profiles(profile_code,full_name) VALUES (?,?)",
                code,
                "Legacy profile");
        var result = adminPost("/api/admin/profiles/" + code + "/account", Map.of(), 200);
        assertEquals("legacyprofile", result.path("credentials").path("username").asText());
        assertTrue(result.path("profile").path("passwordChangeRequired").asBoolean());
        assertFalse(result.path("credentials").path("temporaryPassword").asText().isBlank());
    }

    @Test
    void profileAccountIssuanceLoginAndOwnerScopedStatements() throws Exception {
        mvc.perform(get("/api/admin/profiles")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/virtual-cards").param("username", "anyone"))
                .andExpect(status().isUnauthorized());
        String code = profile("API Test Owner");
        assertNotNull(
                db.queryForObject(
                        "SELECT username FROM user_accounts WHERE profile_code=?",
                        String.class,
                        code));
        String token = account(code, "owner_" + code.toLowerCase(Locale.ROOT));
        when(card.provision(
                        any(),
                        anyString(),
                        anyMap(),
                        anyString(),
                        anyString(),
                        nullable(String.class)))
                .thenAnswer(
                        invocation -> {
                            String id = invocation.getArgument(1);
                            assertEquals(
                                    "PERSONALIZING",
                                    db.queryForObject(
                                            "SELECT lifecycle_status FROM card_accounts WHERE"
                                                    + " card_id=?",
                                            String.class,
                                            id));
                            return 7L;
                        });
        var issued =
                adminPost("/api/admin/profiles/" + code + "/issue-card", Map.of(), 200)
                        .path("card");
        String id = issued.path("cardId").asText();
        assertTrue(id.matches("KIOSK[0-9]{15}"));
        assertEquals("ISSUED_INACTIVE", issued.path("lifecycleStatus").asText());
        mvc.perform(get("/api/user/cards").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cards[0].cardId").value(id))
                .andExpect(jsonPath("$.cards[0].defaultPin").doesNotExist());
        String other = profile("Other API Owner"),
                otherToken = account(other, "owner_" + other.toLowerCase(Locale.ROOT));
        mvc.perform(get("/api/user/cards").header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cards.length()").value(0));
        mvc.perform(
                        get("/api/user/cards/" + id + "/operations")
                                .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post("/api/user/cards/" + id + "/activate")
                                .header("Authorization", "Bearer " + otherToken)
                                .contentType("application/json")
                                .content("{\"otp\":\"123456\",\"pin\":\"567890\"}"))
                .andExpect(status().isForbidden());
        UUID operation = archive.beginOperation(id, "TOPUP", 5000L, 10000L, 7L, "isolated fixture");
        archive.completeOperation(operation, 15000L, 8L);
        mvc.perform(
                        get("/api/user/cards/" + id + "/operations")
                                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].beforeBalance").value(10000))
                .andExpect(jsonPath("$.content[0].afterBalance").value(15000))
                .andExpect(jsonPath("$.content[0].status").value("SUCCEEDED"));
        mvc.perform(
                        post("/api/user/auth/login")
                                .contentType("application/json")
                                .content(
                                        json.writeValueAsBytes(
                                                Map.of(
                                                        "username",
                                                        "owner_" + code.toLowerCase(Locale.ROOT),
                                                        "password",
                                                        "bad-password"))))
                .andExpect(status().isUnauthorized());
        assertEquals(
                1,
                db.queryForObject(
                        "SELECT failed_attempts FROM user_accounts WHERE profile_code=?",
                        Integer.class,
                        code));
        assertNotEquals(
                "Fixture-Password-2026",
                db.queryForObject(
                        "SELECT password_hash FROM user_accounts WHERE profile_code=?",
                        String.class,
                        code));
        assertEquals(
                0,
                db.queryForObject(
                        "SELECT COUNT(*) FROM card_accounts WHERE pin_hash IS NOT NULL",
                        Integer.class));
        mvc.perform(post("/api/user/auth/logout").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(get("/api/user/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void interruptedIssuanceKeepsReservationAndResumesTheSameCardId() throws Exception {
        String code = profile("Interrupted Issuance");
        account(code, "resume_" + code.toLowerCase(Locale.ROOT));
        when(card.provision(
                        any(),
                        anyString(),
                        anyMap(),
                        anyString(),
                        anyString(),
                        nullable(String.class)))
                .thenThrow(new CardException("Test disconnect", 409, null, null))
                .thenReturn(7L);
        adminPost("/api/admin/profiles/" + code + "/issue-card", Map.of(), 409);
        String reserved =
                db.queryForObject(
                        "SELECT card_id FROM card_accounts WHERE profile_code=?",
                        String.class,
                        code);
        assertEquals(
                "PERSONALIZING",
                db.queryForObject(
                        "SELECT lifecycle_status FROM card_accounts WHERE profile_code=?",
                        String.class,
                        code));
        var result = adminPost("/api/admin/profiles/" + code + "/issue-card", Map.of(), 200);
        assertEquals(reserved, result.path("card").path("cardId").asText());
        assertEquals(
                1,
                db.queryForObject(
                        "SELECT COUNT(*) FROM card_accounts WHERE profile_code=?",
                        Integer.class,
                        code));
    }

    @Test
    void cardManagementReturnsRealAppletStateAndSoftDeleteKeepsHistory() throws Exception {
        String code = profile("Card Management Owner");
        account(code, "manage_" + code.toLowerCase(Locale.ROOT));
        when(card.provision(
                        any(),
                        anyString(),
                        anyMap(),
                        anyString(),
                        anyString(),
                        nullable(String.class)))
                .thenReturn(8L);
        var issued =
                adminPost("/api/admin/profiles/" + code + "/issue-card", Map.of(), 200)
                        .path("card");
        String id = issued.path("cardId").asText();
        assertTrue(issued.path("supportsManagement").asBoolean());
        assertFalse(issued.has("managementKey"));
        when(card.manageCard(any(), eq(id), anyString(), eq("reset-pin"), anyString()))
                .thenReturn(Map.of("appletState", 1, "revision", 9L));
        var reset =
                adminPost(
                                "/api/admin/virtual-cards/" + id + "/action",
                                Map.of("action", "reset-pin"),
                                200)
                        .path("result");
        assertTrue(reset.path("defaultPin").asText().matches("[0-9]{6}"));
        String resetOtp = reset.path("defaultPin").asText();
        when(card.manageCard(any(), eq(id), anyString(), eq("lock"), isNull()))
                .thenReturn(Map.of("appletState", 3, "revision", 10L));
        assertEquals(
                "LOCKED",
                adminPost(
                                "/api/admin/virtual-cards/" + id + "/action",
                                Map.of("action", "lock"),
                                200)
                        .path("result")
                        .path("lifecycleStatus")
                        .asText());
        when(card.manageCard(any(), eq(id), anyString(), eq("unlock"), isNull()))
                .thenReturn(Map.of("appletState", 1, "revision", 11L));
        assertEquals(
                "ISSUED_INACTIVE",
                adminPost(
                                "/api/admin/virtual-cards/" + id + "/action",
                                Map.of("action", "unlock"),
                                200)
                        .path("result")
                        .path("lifecycleStatus")
                        .asText());
        when(card.manageCard(any(), eq(id), anyString(), eq("revoke"), isNull()))
                .thenReturn(Map.of("appletState", 4, "revision", 12L));
        adminPost("/api/admin/virtual-cards/" + id + "/action", Map.of("action", "revoke"), 200);
        when(card.manageCard(any(), eq(id), anyString(), eq("restore"), isNull()))
                .thenReturn(Map.of("appletState", 1, "revision", 13L));
        assertEquals(
                resetOtp,
                adminPost(
                                "/api/admin/virtual-cards/" + id + "/action",
                                Map.of("action", "restore"),
                                200)
                        .path("result")
                        .path("defaultPin")
                        .asText());
        UUID operation =
                archive.beginOperation(id, "TOPUP", 5000L, 10000L, 13L, "isolated history");
        archive.completeOperation(operation, 15000L, 14L);
        adminPost("/api/admin/virtual-cards/" + id + "/action", Map.of("action", "revoke"), 200);
        adminPost("/api/admin/virtual-cards/" + id + "/action", Map.of("action", "delete"), 200);
        assertNotNull(
                db.queryForObject(
                        "SELECT deleted_at FROM card_accounts WHERE card_id=?",
                        java.sql.Timestamp.class,
                        id));
        assertEquals(
                1,
                db.queryForObject(
                        "SELECT COUNT(*) FROM card_operations WHERE card_id=?", Integer.class, id));
        var visible =
                mvc.perform(get("/api/admin/virtual-cards").session(admin))
                        .andExpect(status().isOk())
                        .andReturn();
        assertFalse(visible.getResponse().getContentAsString().contains(id));
        var deleted =
                mvc.perform(
                                get("/api/admin/virtual-cards")
                                        .param("includeDeleted", "true")
                                        .session(admin))
                        .andExpect(status().isOk())
                        .andReturn();
        assertTrue(deleted.getResponse().getContentAsString().contains(id));
        adminPost("/api/admin/virtual-cards/" + id + "/action", Map.of("action", "unarchive"), 200);
    }

    @Test
    void concurrentKosReservationsNeverReuseIdsEvenWhenNoCardIsIssued() throws Exception {
        var pool = java.util.concurrent.Executors.newFixedThreadPool(8);
        try {
            var tasks =
                    new ArrayList<
                            java.util.concurrent.Callable<
                                    locker.features.card.application.CardIdAllocator.ReservedId>>();
            for (int i = 0; i < 160; i++) tasks.add(() -> identifiers.reserve());
            var ids = new HashSet<String>();
            var chips = new HashSet<String>();
            for (var future : pool.invokeAll(tasks)) {
                var reserved = future.get();
                assertTrue(reserved.cardId().matches("KIOSK[0-9]{15}"));
                assertTrue(ids.add(reserved.cardId()));
                assertTrue(chips.add(reserved.chipId()));
                assertEquals(
                        locker.features.card.domain.CardIdCodec.chipId(reserved.cardId()),
                        reserved.chipId());
            }
            assertEquals(160, ids.size());
            var later = identifiers.reserve();
            assertFalse(ids.contains(later.cardId()));
            long last = Long.parseLong(later.cardId().substring(13));
            db.execute("SELECT setval('kiosk_card_serial',9999999,true)");
            try {
                assertThrows(
                        org.springframework.dao.DataAccessException.class,
                        () -> identifiers.reserve());
            } finally {
                db.execute("SELECT setval('kiosk_card_serial'," + last + ",true)");
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void everyAdministrativeWriteRequiresSessionAndCsrfIncludingLegacySimulatorRoutes()
            throws Exception {
        String[][] writes = {
            {"POST", "/api/admin/auth/logout"},
            {"PUT", "/api/admin/lockers/1"},
            {"POST", "/api/admin/cards/sync-connected"},
            {"POST", "/api/admin/cards/diagnose-reader"},
            {"POST", "/api/admin/profiles"},
            {"POST", "/api/admin/profiles/UNKNOWN/account"},
            {"POST", "/api/admin/profiles/UNKNOWN/issue-card"},
            {"POST", "/api/admin/virtual-cards/pre-personalize"},
            {"POST", "/api/admin/virtual-cards/UNKNOWN/issue"},
            {"POST", "/api/admin/virtual-cards/UNKNOWN/action"},
            {"POST", "/api/admin/kiosk/clock"},
            {"POST", "/api/admin/kiosk/reset"},
            {"POST", "/api/kiosk/clock"},
            {"POST", "/api/kiosk/reset"}
        };
        for (var route : writes) {
            mvc.perform(
                            (route[0].equals("PUT") ? put(route[1]) : post(route[1]))
                                    .contentType("application/json")
                                    .content("{}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.ok").value(false));
            mvc.perform(
                            (route[0].equals("PUT") ? put(route[1]) : post(route[1]))
                                    .session(admin)
                                    .contentType("application/json")
                                    .content("{}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.ok").value(false));
            mvc.perform(
                            (route[0].equals("PUT") ? put(route[1]) : post(route[1]))
                                    .session(admin)
                                    .header("X-CSRF-Token", "wrong")
                                    .contentType("application/json")
                                    .content("{}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.ok").value(false));
        }
        for (String path :
                new String[] {
                    "/api/admin/summary",
                    "/api/admin/lockers",
                    "/api/admin/rentals",
                    "/api/admin/cards",
                    "/api/admin/cards/UNKNOWN",
                    "/api/admin/profiles",
                    "/api/admin/virtual-cards"
                })
            mvc.perform(get(path))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.ok").value(false));
        verifyNoInteractions(card);
    }

    @Test
    void originalAdminReadConfigurationAndSimulatorFunctionsRemainAvailable() throws Exception {
        mvc.perform(get("/api/admin/summary").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lockers").value(12));
        mvc.perform(get("/api/admin/lockers").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(12));
        mvc.perform(
                        put("/api/admin/lockers/1")
                                .session(admin)
                                .header("X-CSRF-Token", "test-csrf")
                                .contentType("application/json")
                                .content("{\"size\":\"M\",\"rate\":8000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rate").value(8000));
        mvc.perform(
                        put("/api/admin/lockers/1")
                                .session(admin)
                                .header("X-CSRF-Token", "test-csrf")
                                .contentType("application/json")
                                .content("{\"size\":\"XL\",\"rate\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.ok").value(false));
        mvc.perform(get("/api/admin/rentals").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
        mvc.perform(get("/api/admin/rentals").param("status", "INVALID").session(admin))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/cards").param("size", "0").session(admin))
                .andExpect(status().isBadRequest());
        adminPost("/api/admin/virtual-cards/pre-personalize", Map.of("hoTen", "Legacy test"), 400);
        adminPost("/api/admin/kiosk/clock", Map.of("minutes", 60), 200);
        adminPost("/api/kiosk/clock", Map.of("minutes", 60), 200);
        adminPost("/api/admin/kiosk/reset", Map.of(), 200);
        adminPost("/api/kiosk/reset", Map.of(), 200);
        mvc.perform(get("/api/kiosk"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.offsetMinutes").value(0));
    }

    @Test
    void userContactEditingAndSyncHaveAuthenticatedCanonicalAndLegacyRoutes() throws Exception {
        String code = profile("Contact API Owner"),
                token = account(code, "contact_" + code.toLowerCase(Locale.ROOT));
        when(card.provision(
                        any(),
                        anyString(),
                        anyMap(),
                        anyString(),
                        anyString(),
                        nullable(String.class)))
                .thenReturn(8L);
        String id =
                adminPost("/api/admin/profiles/" + code + "/issue-card", Map.of(), 200)
                        .path("card")
                        .path("cardId")
                        .asText();
        when(card.ensureCard(any())).thenReturn(id);
        when(card.updateExtended(any(), anyMap()))
                .thenAnswer(
                        invocation -> {
                            Map<String, Object> body = invocation.getArgument(1);
                            archive.syncProfile(
                                    id,
                                    Map.of(
                                            "maND",
                                            code,
                                            "hoten",
                                            "Contact API Owner",
                                            "ngaysinh",
                                            "2000-01-01",
                                            "quequan",
                                            body.get("quequan"),
                                            "phone",
                                            body.get("phone"),
                                            "email",
                                            body.get("email"),
                                            "anh",
                                            "/9j/2Q=="),
                                    9L);
                            return Map.of("updated", true);
                        });
        String body =
                json.writeValueAsString(
                        Map.of(
                                "phone",
                                "0912345678",
                                "email",
                                "owner@example.com",
                                "quequan",
                                "Hue"));
        for (String route :
                new String[] {
                    "/api/user/cards/" + id + "/extended", "/api/virtual-cards/" + id + "/extended"
                }) {
            mvc.perform(put(route).contentType("application/json").content(body))
                    .andExpect(status().isUnauthorized());
            mvc.perform(
                            put(route)
                                    .header("Authorization", "Bearer " + token)
                                    .contentType("application/json")
                                    .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.card.phone").value("0912345678"))
                    .andExpect(jsonPath("$.card.queQuan").value("Hue"))
                    .andExpect(jsonPath("$.card.integrityValid").value(true))
                    .andExpect(jsonPath("$.card.tempAddress").doesNotExist())
                    .andExpect(jsonPath("$.card.emergencyContact").doesNotExist())
                    .andExpect(jsonPath("$.card.pin").doesNotExist());
        }
        mvc.perform(get("/api/user/cards").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.cards[0].anh").value("/9j/2Q=="))
                .andExpect(jsonPath("$.cards[0].queQuan").value("Hue"))
                .andExpect(jsonPath("$.cards[0].phone").value("0912345678"))
                .andExpect(jsonPath("$.cards[0].email").value("owner@example.com"));
        mvc.perform(get("/api/admin/cards/" + id).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.card.anh").value("/9j/2Q=="))
                .andExpect(jsonPath("$.card.quequan").value("Hue"))
                .andExpect(jsonPath("$.card.phone").value("0912345678"))
                .andExpect(jsonPath("$.card.email").value("owner@example.com"));
        mvc.perform(get("/api/admin/profiles/" + code).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profile.hometown").value("Hanoi"))
                .andExpect(jsonPath("$.cards[0].cardId").value(id))
                .andExpect(jsonPath("$.cards[0].anh").value("/9j/2Q=="))
                .andExpect(jsonPath("$.cards[0].queQuan").value("Hue"))
                .andExpect(jsonPath("$.cards[0].defaultPin").doesNotExist());
        mvc.perform(
                        put("/api/user/cards/" + id + "/extended")
                                .header("Authorization", "Bearer " + token)
                                .contentType("application/json")
                                .content("{\"hoTen\":\"Not allowed\",\"pin\":\"567890\"}"))
                .andExpect(status().isBadRequest());
        String other = profile("Other Contact Owner"),
                otherToken = account(other, "other_" + other.toLowerCase(Locale.ROOT));
        mvc.perform(get("/api/user/cards").header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cards.length()").value(0));
        mvc.perform(
                        put("/api/user/cards/" + id + "/extended")
                                .header("Authorization", "Bearer " + otherToken)
                                .contentType("application/json")
                                .content(body))
                .andExpect(status().isForbidden());
        when(card.syncArchive(any()))
                .thenAnswer(
                        invocation -> {
                            archive.syncBalance(id, 15000, 9L);
                            return Map.of("balance", 15000);
                        });
        mvc.perform(
                        post("/api/user/cards/" + id + "/sync")
                                .header("Authorization", "Bearer " + token)
                                .contentType("application/json")
                                .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.card.balance").value(15000));
        mvc.perform(
                        post("/api/user/cards/" + id + "/sync")
                                .header("Authorization", "Bearer " + otherToken)
                                .contentType("application/json")
                                .content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(
                        get("/api/user/cards/" + id + "/operations")
                                .header("Authorization", "Bearer " + token)
                                .param("page", "-1"))
                .andExpect(status().isBadRequest());
        verify(card, times(2)).updateExtended(any(), anyMap());
        verify(card, times(1)).syncArchive(any());
    }

    @Test
    void legacyIssueRouteCannotAccidentallyIssueAnotherCardForAnAlreadyIssuedId() throws Exception {
        String code = profile("Legacy Issue Owner"),
                username = "legacy_" + code.toLowerCase(Locale.ROOT);
        account(code, username);
        when(card.provision(
                        any(),
                        anyString(),
                        anyMap(),
                        anyString(),
                        anyString(),
                        nullable(String.class)))
                .thenReturn(8L);
        String id =
                adminPost("/api/admin/profiles/" + code + "/issue-card", Map.of(), 200)
                        .path("card")
                        .path("cardId")
                        .asText();
        adminPost("/api/admin/virtual-cards/" + id + "/issue", Map.of("username", username), 400);
        verify(card, times(1))
                .provision(
                        any(),
                        anyString(),
                        anyMap(),
                        anyString(),
                        anyString(),
                        nullable(String.class));
    }

    @Test
    void adminPinStateUsesOnlyObservedChipStateAndDoesNotOverwriteAdministrativeLifecycle()
            throws Exception {
        String code = profile("PIN state owner");
        account(code, "pinstate_" + code.toLowerCase(Locale.ROOT));
        when(card.provision(
                        any(),
                        anyString(),
                        anyMap(),
                        anyString(),
                        anyString(),
                        nullable(String.class)))
                .thenReturn(8L);
        String id =
                adminPost("/api/admin/profiles/" + code + "/issue-card", Map.of(), 200)
                        .path("card")
                        .path("cardId")
                        .asText();
        db.update("UPDATE card_accounts SET failed_pin_attempts=3 WHERE card_id=?", id);
        mvc.perform(get("/api/admin/cards/" + id).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.card.pinStatus").value("UNKNOWN"))
                .andExpect(jsonPath("$.card.pinBlocked").isEmpty());
        archive.observePinState(id, 0, true);
        mvc.perform(get("/api/admin/cards/" + id).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.card.pinStatus").value("BLOCKED"))
                .andExpect(jsonPath("$.card.pinTriesRemaining").value(0))
                .andExpect(jsonPath("$.card.pinBlocked").value(true))
                .andExpect(jsonPath("$.card.pinCheckedAt").isNotEmpty());
        var list =
                json.readTree(
                                mvc.perform(get("/api/admin/virtual-cards").session(admin))
                                        .andReturn()
                                        .getResponse()
                                        .getContentAsString())
                        .path("cards");
        JsonNode found = null;
        for (JsonNode item : list) if (id.equals(item.path("cardId").asText())) found = item;
        assertNotNull(found);
        assertEquals("BLOCKED", found.path("pinStatus").asText());
        assertFalse(found.has("pin"));
        db.update("UPDATE card_accounts SET lifecycle_status='LOCKED' WHERE card_id=?", id);
        archive.observePinState(id, 2, true, false);
        mvc.perform(get("/api/admin/cards/" + id).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.card.pinStatus").value("READY"))
                .andExpect(jsonPath("$.card.pinTriesRemaining").value(2));
        assertEquals(
                "LOCKED",
                db.queryForObject(
                        "SELECT lifecycle_status FROM card_accounts WHERE card_id=?",
                        String.class,
                        id));
        archive.observePinState(id, 3, false);
        mvc.perform(get("/api/admin/cards/" + id).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.card.pinStatus").value("NOT_CREATED"));
        archive.observePinState("UNREGISTERED", 0, true);
        assertEquals(
                0,
                db.queryForObject(
                        "SELECT COUNT(*) FROM card_accounts WHERE card_id='UNREGISTERED'",
                        Integer.class));
    }

    @Test
    void issuanceKeepsPinStateObservedDuringAppletPersonalization() throws Exception {
        String code = profile("Observed PIN during issuance");
        account(code, "observe_" + code.toLowerCase(Locale.ROOT));
        when(card.provision(
                        any(),
                        anyString(),
                        anyMap(),
                        anyString(),
                        anyString(),
                        nullable(String.class)))
                .thenAnswer(
                        call -> {
                            archive.observePinState(call.getArgument(1), 3, false);
                            return 8L;
                        });
        var issued =
                adminPost("/api/admin/profiles/" + code + "/issue-card", Map.of(), 200)
                        .path("card");
        assertEquals("NOT_CREATED", issued.path("pinStatus").asText());
        assertEquals(3, issued.path("pinTriesRemaining").asInt());
        assertFalse(issued.path("pinCheckedAt").isNull());
    }

    @Test
    void unusableCardCanBeRevokedAtServerAndReplacedWithoutClaimingChipFunds() throws Exception {
        String code = profile("Lost card owner");
        account(code, "lost_" + code.toLowerCase(Locale.ROOT));
        when(card.provision(
                        any(),
                        anyString(),
                        anyMap(),
                        anyString(),
                        anyString(),
                        nullable(String.class)))
                .thenReturn(8L);
        String previous =
                adminPost("/api/admin/profiles/" + code + "/issue-card", Map.of(), 200)
                        .path("card")
                        .path("cardId")
                        .asText();
        db.update("UPDATE card_accounts SET balance=50000 WHERE card_id=?", previous);
        var reported =
                adminPost(
                                "/api/admin/virtual-cards/" + previous + "/action",
                                Map.of("action", "report-unusable"),
                                200)
                        .path("result");
        assertEquals("REVOKED", reported.path("lifecycleStatus").asText());
        assertFalse(reported.path("reportedUnusableAt").isNull());
        assertEquals(50000, reported.path("balance").asLong());
        verify(card, never())
                .manageCard(any(), anyString(), anyString(), anyString(), nullable(String.class));
        var replacement =
                adminPost("/api/admin/profiles/" + code + "/issue-card", Map.of(), 200)
                        .path("card");
        assertNotEquals(previous, replacement.path("cardId").asText());
        assertTrue(replacement.path("defaultPin").asText().matches("[0-9]{6}"));
        assertTrue(replacement.path("balance").isNull());
        adminPost(
                "/api/admin/virtual-cards/" + previous + "/action",
                Map.of("action", "restore"),
                400);
    }

    @Test
    void reportingAnUnusableCardWithOpenRentalRequiresReconciliationFirst() throws Exception {
        String code = profile("Unusable card with rental");
        account(code, "lost_rental_" + code.toLowerCase(Locale.ROOT));
        when(card.provision(
                        any(),
                        anyString(),
                        anyMap(),
                        anyString(),
                        anyString(),
                        nullable(String.class)))
                .thenReturn(8L);
        String id =
                adminPost("/api/admin/profiles/" + code + "/issue-card", Map.of(), 200)
                        .path("card")
                        .path("cardId")
                        .asText();
        db.update(
                "INSERT INTO rentals(locker_id,card_id,status,start_at,hourly_rate,paid) VALUES"
                        + " (1,?,'ACTIVE',CURRENT_TIMESTAMP,1000,0)",
                id);
        adminPost(
                "/api/admin/virtual-cards/" + id + "/action",
                Map.of("action", "report-unusable"),
                400);
        assertEquals(
                "ISSUED_INACTIVE",
                db.queryForObject(
                        "SELECT lifecycle_status FROM card_accounts WHERE card_id=?",
                        String.class,
                        id));
    }
}
