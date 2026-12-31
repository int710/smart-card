package locker.features.user.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import locker.features.card.application.CardArchiveService;
import locker.features.card.application.CardLifecycleService;
import locker.features.user.application.UserAccountService;

import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
public class UserAccountController {
    private final UserAccountService users;
    private final CardLifecycleService cards;
    private final CardArchiveService archive;

    public UserAccountController(
            UserAccountService users, CardLifecycleService cards, CardArchiveService archive) {
        this.users = users;
        this.cards = cards;
        this.archive = archive;
    }

    @ModelAttribute
    public void preventCredentialCaching(HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
    }

    @GetMapping("/api/admin/profiles")
    public Map<String, Object> profiles(@RequestParam(required = false) String query) {
        return Map.of("ok", true, "profiles", users.listProfiles(query));
    }

    @GetMapping("/api/admin/profiles/{code}")
    public Map<String, Object> profile(@PathVariable String code) {
        var profile = users.getProfile(code);
        return Map.of(
                "ok", true, "profile", profile, "cards", cards.listForProfile(profile.code()));
    }

    @PostMapping("/api/admin/profiles")
    public Map<String, Object> createProfile(@RequestBody Map<String, Object> body) {
        var created = users.createProfile(body);
        return Map.of(
                "ok", true, "profile", created.profile(), "credentials", created.credentials());
    }

    @PutMapping("/api/admin/profiles/{code}")
    public Map<String, Object> updateProfile(
            @PathVariable String code, @RequestBody Map<String, Object> body) {
        return Map.of("ok", true, "profile", users.updateProfile(code, body));
    }

    @DeleteMapping("/api/admin/profiles/{code}")
    public Map<String, Object> deleteProfile(@PathVariable String code) {
        users.deleteProfile(code);
        return Map.of("ok", true);
    }

    @PostMapping("/api/admin/profiles/{code}/account")
    public Map<String, Object> createAccount(@PathVariable String code) {
        var credentials = users.generateAccount(code);
        return Map.of("ok", true, "profile", users.getProfile(code), "credentials", credentials);
    }

    @PostMapping("/api/admin/profiles/{code}/issue-card")
    public Map<String, Object> issue(
            @PathVariable String code, @RequestBody(required = false) Map<String, Object> body) {
        return Map.of(
                "ok",
                true,
                "card",
                cards.provisionForProfile(
                        code, body != null && body.get("reader") instanceof String s ? s : null));
    }

    @PostMapping("/api/admin/profiles/{code}/reset-password")
    public Map<String, Object> resetPassword(
            @PathVariable String code, @RequestBody(required = false) Map<String, Object> body) {
        locker.features.card.domain.CardInput.onlyFields(body == null ? Map.of() : body, Set.of());
        var credentials = users.resetPassword(code);
        return Map.of("ok", true, "profile", users.getProfile(code), "credentials", credentials);
    }

    @PostMapping("/api/user/auth/login")
    public Map<String, Object> login(@RequestBody Map<String, Object> body) {
        return users.login(text(body, "username"), text(body, "password"));
    }

    @GetMapping({"/api/user/auth/session", "/api/user/me"})
    public Map<String, Object> me(HttpServletRequest request) {
        var user = users.authenticateSession(request.getHeader("Authorization"));
        return Map.of("ok", true, "profile", users.getProfile(user.profileCode()));
    }

    @PostMapping("/api/user/auth/change-password")
    public Map<String, Object> changePassword(
            @RequestBody Map<String, Object> body, HttpServletRequest request) {
        return users.changePassword(
                request.getHeader("Authorization"),
                text(body, "currentPassword"),
                text(body, "newPassword"));
    }

    @PostMapping("/api/user/auth/logout")
    public Map<String, Object> logout(HttpServletRequest request) {
        users.logout(request.getHeader("Authorization"));
        return Map.of("ok", true);
    }

    @GetMapping("/api/user/cards/{cardId}/operations")
    public Map<String, Object> operations(
            @PathVariable String cardId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request) {
        var user = users.authenticate(request.getHeader("Authorization"));
        cards.requireOwner(cardId, user.profileCode());
        if (page < 0 || size < 1 || size > 100)
            throw new IllegalArgumentException(
                    "Trang phải không âm; kích thước trang từ 1 đến 100.");
        var result = archive.operations(cardId, PageRequest.of(page, size));
        var content =
                result.getContent().stream()
                        .map(
                                op -> {
                                    Map<String, Object> item = new LinkedHashMap<>();
                                    item.put("id", op.getId());
                                    item.put("type", op.getOperationType());
                                    item.put("status", op.getStatus());
                                    item.put("amount", op.getAmount());
                                    item.put("beforeBalance", op.getBeforeBalance());
                                    item.put("afterBalance", op.getAfterBalance());
                                    item.put("createdAt", op.getCreatedAt());
                                    item.put("completedAt", op.getCompletedAt());
                                    return item;
                                })
                        .toList();
        return Map.of(
                "ok",
                true,
                "content",
                content,
                "page",
                result.getNumber(),
                "totalPages",
                result.getTotalPages(),
                "totalElements",
                result.getTotalElements());
    }

    private static String text(Map<String, Object> body, String key) {
        return body.get(key) instanceof String s ? s : "";
    }
}
