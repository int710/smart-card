package locker.shared.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import locker.features.card.domain.CardException;
import locker.features.user.domain.UserForbiddenException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

class ApiExceptionHandlerTest {
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc =
                MockMvcBuilders.standaloneSetup(new ExampleController())
                        .setControllerAdvice(new ApiExceptionHandler())
                        .build();
    }

    @Test
    void malformedJsonHasTheSameErrorEnvelope() throws Exception {
        mvc.perform(post("/example").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.ok").value(false))
                .andExpect(jsonPath("$.error").isString());
    }

    @Test
    void authorizationDistinguishesMissingSessionAndWrongOwner() throws Exception {
        mvc.perform(get("/example/session")).andExpect(status().isUnauthorized());
        mvc.perform(get("/example/owner")).andExpect(status().isForbidden());
    }

    @Test
    void unsupportedMethodsKeepTheHttpStatus() throws Exception {
        mvc.perform(delete("/example")).andExpect(status().isMethodNotAllowed());
    }

    @Test
    void pinErrorsPreserveCardStatusAndAttempts() throws Exception {
        mvc.perform(get("/example/pin"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.sw").value("63C2"))
                .andExpect(jsonPath("$.tries").value(2));
    }

    @Test
    void unexpectedFailuresDoNotExposeInternalDetails() throws Exception {
        mvc.perform(get("/example/failure"))
                .andExpect(status().isInternalServerError())
                .andExpect(
                        jsonPath("$.error")
                                .value("Không thể hoàn tất yêu cầu. Vui lòng thử lại sau."));
    }

    @RestController
    static class ExampleController {
        @PostMapping("/example")
        Map<String, Object> create(@RequestBody Map<String, Object> body) {
            return body;
        }

        @GetMapping("/example/{kind}")
        Map<String, Object> fail(@PathVariable String kind) {
            throw switch (kind) {
                case "session" -> new SecurityException("Cần đăng nhập.");
                case "owner" -> new UserForbiddenException("Sai chủ thẻ.");
                case "pin" -> new CardException("Sai PIN.", 403, "63C2", 2);
                default -> new RuntimeException("internal-database-host-and-secret");
            };
        }
    }
}
