package locker.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/auth")
public class AdminAuthController {
    public static final String AUTHENTICATED = "adminAuthenticated";
    public static final String CSRF_TOKEN = "adminCsrfToken";

    private final String adminPassword;

    public AdminAuthController(
            @Value("${locker.admin.password-file:${locker.admin.password:}}") String adminPassword) {
        this.adminPassword = adminPassword;
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody Map<String, Object> body,
                                                     HttpServletRequest request) {
        if (adminPassword.isBlank())
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("ok", false, "error",
                            "Mật khẩu quản trị chưa được cấu hình trong backend\\application-local.properties."));

        Object submitted = body.get("password");
        byte[] expected = adminPassword.getBytes(StandardCharsets.UTF_8);
        byte[] candidate = String.valueOf(submitted == null ? "" : submitted).getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(expected, candidate))
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("ok", false, "error", "Mật khẩu quản trị không đúng."));

        HttpSession session = request.getSession(true);
        request.changeSessionId();
        String csrfToken = UUID.randomUUID().toString();
        session.setAttribute(AUTHENTICATED, true);
        session.setAttribute(CSRF_TOKEN, csrfToken);
        return ResponseEntity.ok(Map.of("ok", true, "csrfToken", csrfToken));
    }

    @GetMapping("/session")
    public Map<String, Object> session(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        boolean authenticated = session != null && Boolean.TRUE.equals(session.getAttribute(AUTHENTICATED));
        if (!authenticated) return Map.of("ok", true, "authenticated", false);
        return Map.of("ok", true, "authenticated", true,
                "csrfToken", session.getAttribute(CSRF_TOKEN));
    }

    @PostMapping("/logout")
    public Map<String, Object> logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) session.invalidate();
        return Map.of("ok", true);
    }
}
