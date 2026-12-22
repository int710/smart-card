package locker.controller;

import jakarta.servlet.http.HttpServletRequest;
import locker.service.card.VirtualCardLifecycleService;
import locker.service.user.UserAccountService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
public class VirtualCardController {
    private final VirtualCardLifecycleService service;
    private final UserAccountService users;
    public VirtualCardController(VirtualCardLifecycleService service,UserAccountService users) { this.service=service; this.users=users; }

    @GetMapping("/api/admin/virtual-cards")
    public Map<String,Object> listAdmin(@RequestParam(defaultValue="false") boolean includeDeleted) { return Map.of("ok",true,"cards",service.listAllForAdmin(includeDeleted)); }

    @PostMapping("/api/admin/virtual-cards/pre-personalize")
    public Map<String,Object> legacyCreate() { throw new IllegalArgumentException("Tạo hồ sơ và tài khoản trước, sau đó cấp thẻ đang đặt trong đầu đọc. Không tạo thẻ chỉ trong database."); }

    @PostMapping("/api/admin/virtual-cards/{cardId}/issue")
    public Map<String,Object> issue(@PathVariable String cardId,@RequestBody Map<String,Object> body) {
        return Map.of("ok",true,"card",service.issueToUser(cardId,string(body,"username")));
    }
    @PostMapping("/api/admin/virtual-cards/{cardId}/action")
    public Map<String,Object> action(@PathVariable String cardId,@RequestBody Map<String,Object> body) {
        return Map.of("ok",true,"result",service.adminAction(cardId,string(body,"action")));
    }
    @GetMapping({"/api/virtual-cards","/api/user/cards"})
    public Map<String,Object> listUser(HttpServletRequest request) {
        var user=users.authenticate(request.getHeader("Authorization"));
        return Map.of("ok",true,"cards",service.listForProfile(user.profileCode()));
    }
    @PostMapping({"/api/virtual-cards/{cardId}/activate","/api/user/cards/{cardId}/activate"})
    public Map<String,Object> activate(@PathVariable String cardId,@RequestBody Map<String,Object> body,HttpServletRequest request) {
        var user=users.authenticate(request.getHeader("Authorization")); service.requireOwner(cardId,user.profileCode());
        return Map.of("ok",true,"card",service.activateCard(cardId,string(body,"otp"),string(body,"pin")));
    }
    @PutMapping({"/api/virtual-cards/{cardId}/extended","/api/user/cards/{cardId}/extended"})
    public Map<String,Object> extended(@PathVariable String cardId,@RequestBody Map<String,Object> body,HttpServletRequest request) {
        var user=users.authenticate(request.getHeader("Authorization")); service.requireOwner(cardId,user.profileCode());
        return Map.of("ok",true,"card",service.updateExtendedData(cardId,body));
    }
    @PostMapping("/api/user/cards/{cardId}/sync")
    public Map<String,Object> sync(@PathVariable String cardId,@RequestBody Map<String,Object> body,HttpServletRequest request) {
        var user=users.authenticate(request.getHeader("Authorization")); service.requireOwner(cardId,user.profileCode());
        return Map.of("ok",true,"card",service.syncForUser(cardId,body.get("pin")));
    }
    private static String string(Map<String,Object> body,String key) { return body.get(key) instanceof String s?s:""; }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<?> invalid(IllegalArgumentException e) { return ResponseEntity.badRequest().body(Map.of("ok",false,"error",e.getMessage())); }
    @ExceptionHandler(locker.service.user.UserForbiddenException.class)
    public ResponseEntity<?> forbidden(locker.service.user.UserForbiddenException e) { return ResponseEntity.status(403).body(Map.of("ok",false,"error",e.getMessage())); }
    @ExceptionHandler(SecurityException.class)
    public ResponseEntity<?> unauthorized(SecurityException e) { return ResponseEntity.status(401).body(Map.of("ok",false,"error",e.getMessage())); }
    @ExceptionHandler(locker.service.card.SmartCardService.CardException.class)
    public ResponseEntity<?> cardError(locker.service.card.SmartCardService.CardException e) { return ResponseEntity.status(e.status).body(Map.of("ok",false,"error",e.getMessage())); }
}
