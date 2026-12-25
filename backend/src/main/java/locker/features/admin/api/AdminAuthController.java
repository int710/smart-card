package locker.features.admin.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import locker.features.admin.application.AdminLoginService;
import locker.shared.security.AdminSession;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/auth")
public class AdminAuthController {
    public static final String AUTHENTICATED = AdminSession.AUTHENTICATED;
    public static final String CSRF_TOKEN = AdminSession.CSRF_TOKEN;

    private final AdminLoginService loginService;

    public AdminAuthController(AdminLoginService loginService) {
        this.loginService = loginService;
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(
            @RequestBody Map<String, Object> body, HttpServletRequest request) {
        var result = loginService.authenticate(body.get("password"));
        if (result.status() == AdminLoginService.Status.UNCONFIGURED)
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(
                            Map.of(
                                    "ok",
                                    false,
                                    "error",
                                    "Chưa cấu hình mật khẩu quản trị dạng băm. Chạy"
                                        + " scripts/set-admin-password.ps1."));
        if (result.status() == AdminLoginService.Status.LOCKED)
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .header("Retry-After", Long.toString(result.retryAfterSeconds()))
                    .body(
                            Map.of(
                                    "ok",
                                    false,
                                    "error",
                                    "Đăng nhập tạm khóa sau 5 lần sai. Vui lòng chờ rồi thử lại.",
                                    "retryAfterSeconds",
                                    result.retryAfterSeconds()));
        if (result.status() == AdminLoginService.Status.INVALID)
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(
                            Map.of(
                                    "ok",
                                    false,
                                    "error",
                                    "Mật khẩu quản trị không đúng. Còn "
                                            + result.attemptsRemaining()
                                            + " lần thử."));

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
        boolean authenticated =
                session != null && Boolean.TRUE.equals(session.getAttribute(AUTHENTICATED));
        if (!authenticated) return Map.of("ok", true, "authenticated", false);
        return Map.of(
                "ok", true, "authenticated", true, "csrfToken", session.getAttribute(CSRF_TOKEN));
    }

    @PostMapping("/logout")
    public Map<String, Object> logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) session.invalidate();
        return Map.of("ok", true);
    }
}
