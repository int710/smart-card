package locker.controller;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpServletRequest;
import locker.service.ApiResponseService;
import locker.service.payment.TopupService;
import locker.service.user.UserAccountService;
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
    public TopupController(TopupService topups,UserAccountService users,ApiResponseService api) {
        this.topups=topups; this.users=users; this.api=api;
    }

    @GetMapping("/api/user/topups")
    public Map<String,Object> list(HttpServletRequest request) {
        return Map.of("ok",true,"orders",topups.list(users.authenticate(request.getHeader("Authorization"))));
    }

    @GetMapping("/api/admin/topups")
    public Map<String,Object> adminList() { return Map.of("ok",true,"orders",topups.adminList()); }

    @PostMapping("/api/admin/topups/{id}/refresh")
    public Map<String,Object> adminRefresh(@PathVariable String id) {
        topups.adminRefresh(id); return Map.of("ok",true);
    }

    @PostMapping("/api/user/topups")
    public Map<String,Object> create(@RequestBody Map<String,Object> body,HttpServletRequest request) {
        var user=users.authenticate(request.getHeader("Authorization"));
        return Map.of("ok",true,"order",topups.create(user,text(body,"cardId"),body.get("amount"),UUID.fromString(text(body,"requestKey"))));
    }

    @PostMapping("/api/user/topups/{id}/refresh")
    public Map<String,Object> refresh(@PathVariable String id,HttpServletRequest request) {
        return Map.of("ok",true,"order",topups.refresh(users.authenticate(request.getHeader("Authorization")),id));
    }

    @PostMapping("/api/payments/zalopay/callback")
    public Map<String,Object> callback(@RequestBody JsonNode body) {
        try { topups.callback(body); return Map.of("return_code",1,"return_message","Success"); }
        catch (IllegalArgumentException e) { return Map.of("return_code",2,"return_message","Invalid"); }
        // Server/database failures deliberately propagate as HTTP 500, so they are not acknowledged as success.
    }

    @GetMapping(value="/payments/zalopay/return",produces=MediaType.TEXT_HTML_VALUE)
    public String returned() {
        return "<!doctype html><html lang='vi'><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'><title>Smart Locker</title>"
                +"<body><h1>Quay lại Smart Locker</h1><p>Đóng trang này, quay lại ứng dụng và bấm Kiểm tra đơn. Kết quả được xác nhận từ máy chủ.</p>"
                +"<p>Sau khi thanh toán thành công, mang đúng thẻ đến trạm để nhận tiền bằng PIN.</p></body></html>";
    }

    @PostMapping("/api/wallet/zalopay/pending")
    public ResponseEntity<?> pending(@RequestBody Map<String,Object> body) {
        return api.run(true,ctx->{
            // PIN is verified by the claim route. Listing requires explicit PIN as it exposes financial data.
            return topups.pending(ctx,text(body,"cardId"),body.get("pin"));
        });
    }

    @PostMapping("/api/wallet/zalopay/{id}/claim")
    public ResponseEntity<?> claim(@PathVariable String id,@RequestBody Map<String,Object> body) {
        return api.run(true,ctx->topups.claim(ctx,id,text(body,"cardId"),body.get("pin")));
    }

    private static String text(Map<String,Object> body,String key) { return body.get(key) instanceof String s?s:""; }
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<?> invalid(IllegalArgumentException e) { return ResponseEntity.badRequest().body(Map.of("ok",false,"error",e.getMessage())); }
    @ExceptionHandler(locker.service.user.UserForbiddenException.class)
    public ResponseEntity<?> forbidden(RuntimeException e) { return ResponseEntity.status(403).body(Map.of("ok",false,"error",e.getMessage())); }
    @ExceptionHandler(SecurityException.class)
    public ResponseEntity<?> unauthorized(SecurityException e) { return ResponseEntity.status(401).body(Map.of("ok",false,"error",e.getMessage())); }
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<?> unavailable(IllegalStateException e) { return ResponseEntity.status(503).body(Map.of("ok",false,"error",e.getMessage())); }
    @ExceptionHandler(locker.service.card.SmartCardService.CardException.class)
    public ResponseEntity<?> cardError(locker.service.card.SmartCardService.CardException e) { return ResponseEntity.status(e.status).body(Map.of("ok",false,"error",e.getMessage())); }
}
