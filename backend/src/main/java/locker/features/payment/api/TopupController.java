package locker.features.payment.api;

import jakarta.servlet.http.HttpServletRequest;

import locker.features.payment.application.TopupService;
import locker.features.user.application.UserAccountService;
import locker.shared.api.ApiResponseService;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
public class TopupController {
    private final TopupService topups;
    private final UserAccountService users;
    private final ApiResponseService api;

    public TopupController(TopupService topups, UserAccountService users, ApiResponseService api) {
        this.topups = topups;
        this.users = users;
        this.api = api;
    }

    @GetMapping("/api/user/topups")
    public Map<String, Object> list(HttpServletRequest request) {
        return Map.of(
                "ok",
                true,
                "orders",
                topups.list(users.authenticate(request.getHeader("Authorization"))));
    }

    @GetMapping("/api/admin/topups")
    public Map<String, Object> adminList() {
        return Map.of("ok", true, "orders", topups.adminList());
    }

    @PostMapping("/api/admin/topups/{id}/refresh")
    public Map<String, Object> adminRefresh(@PathVariable String id) {
        topups.adminRefresh(id);
        return Map.of("ok", true);
    }

    @PostMapping("/api/user/topups")
    public Map<String, Object> create(
            @RequestBody Map<String, Object> body, HttpServletRequest request) {
        var user = users.authenticate(request.getHeader("Authorization"));
        return Map.of(
                "ok",
                true,
                "order",
                topups.create(
                        user,
                        text(body, "cardId"),
                        body.get("amount"),
                        UUID.fromString(text(body, "requestKey"))));
    }

    @PostMapping("/api/user/topups/{id}/refresh")
    public Map<String, Object> refresh(@PathVariable String id, HttpServletRequest request) {
        return Map.of(
                "ok",
                true,
                "order",
                topups.refresh(users.authenticate(request.getHeader("Authorization")), id));
    }

    @GetMapping(value = "/payments/sepay/checkout/{token}", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> sepayCheckout(@PathVariable String token) {
        return ResponseEntity.ok()
                .header("Cache-Control", "no-store")
                .header("Referrer-Policy", "no-referrer")
                .header(
                        "Content-Security-Policy",
                        "default-src 'none'; form-action https://pay-sandbox.sepay.vn; base-uri"
                            + " 'none'; frame-ancestors 'none'")
                .body(topups.checkout(token));
    }

    @GetMapping(value = "/payments/sepay/return", produces = MediaType.TEXT_HTML_VALUE)
    public String returned() {
        return "<!doctype html><html lang='vi'><meta charset='utf-8'><meta name='viewport'"
                + " content='width=device-width,initial-scale=1'><title>Smart"
                + " Locker</title><body><h1>Quay lại Smart Locker</h1><p>Đóng trang này, quay"
                + " lại ứng dụng và bấm Kiểm tra đơn. Kết quả được xác nhận từ máy"
                + " chủ.</p><p>Sau khi thanh toán thành công, mang đúng thẻ đến trạm để nhận"
                + " tiền bằng PIN.</p></body></html>";
    }

    @PostMapping("/api/wallet/topups/pending")
    public ResponseEntity<?> pending(@RequestBody Map<String, Object> body) {
        locker.features.card.domain.CardInput.onlyFields(body, java.util.Set.of("cardId"));
        // Dùng phiên của đúng thẻ đã xác minh; chỉ nhận tiền mới yêu cầu nhập lại PIN.
        return api.run(true, ctx -> topups.pending(ctx, text(body, "cardId")));
    }

    @PostMapping("/api/wallet/topups/{id}/claim")
    public ResponseEntity<?> claim(@PathVariable String id, @RequestBody Map<String, Object> body) {
        return api.run(true, ctx -> topups.claim(ctx, id, text(body, "cardId"), body.get("pin")));
    }

    private static String text(Map<String, Object> body, String key) {
        return body.get(key) instanceof String s ? s : "";
    }
}
