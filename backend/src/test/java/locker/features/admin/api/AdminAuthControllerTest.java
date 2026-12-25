package locker.features.admin.api;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import locker.features.admin.application.AdminLoginService;
import locker.shared.security.AdminSession;
import locker.shared.security.PasswordHasher;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class AdminAuthControllerTest {
    private static final String HASH = PasswordHasher.hash("admin-test-password");

    @Test
    void successfulAuthenticationRotatesSessionAndIssuesCsrf() throws Exception {
        var mvc =
                MockMvcBuilders.standaloneSetup(
                                new AdminAuthController(new AdminLoginService(HASH)))
                        .build();
        var session = new MockHttpSession();
        String previousId = session.getId();
        mvc.perform(
                        post("/api/admin/auth/login")
                                .session(session)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"password\":\"admin-test-password\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.csrfToken").isNotEmpty());
        assertNotEquals(previousId, session.getId());
        assertEquals(true, session.getAttribute(AdminSession.AUTHENTICATED));
        assertNotNull(session.getAttribute(AdminSession.CSRF_TOKEN));
    }

    @Test
    void lockAppliesAcrossSessionsAndReturnsRetryAfterWithoutCreatingAnAuthenticatedSession()
            throws Exception {
        var mvc =
                MockMvcBuilders.standaloneSetup(
                                new AdminAuthController(new AdminLoginService(HASH)))
                        .build();
        for (int i = 0; i < 4; i++) {
            var result =
                    mvc.perform(
                                    post("/api/admin/auth/login")
                                            .contentType(MediaType.APPLICATION_JSON)
                                            .content("{\"password\":\"wrong-password\"}"))
                            .andExpect(status().isUnauthorized())
                            .andReturn();
            assertNull(result.getRequest().getSession(false));
        }
        mvc.perform(
                        post("/api/admin/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"password\":\"wrong-password\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "300"))
                .andExpect(jsonPath("$.retryAfterSeconds").value(300));
        mvc.perform(
                        post("/api/admin/auth/login")
                                .session(new MockHttpSession())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"password\":\"admin-test-password\"}"))
                .andExpect(status().isTooManyRequests());
    }
}
