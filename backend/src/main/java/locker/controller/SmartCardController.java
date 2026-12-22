package locker.controller;

import locker.service.ApiResponseService;
import locker.service.card.SmartCardService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class SmartCardController {

    private final SmartCardService card;
    private final ApiResponseService api;

    public SmartCardController(SmartCardService card, ApiResponseService api) {
        this.card = card;
        this.api = api;
    }

    // Đầu đọc PC/SC
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> status() {
        return api.run(false, card::status);
    }

    @GetMapping("/readers")
    public ResponseEntity<Map<String, Object>> readers() {
        return api.run(false, c -> card.readers());
    }

    @PostMapping("/reader/connect")
    public ResponseEntity<Map<String, Object>> connect(
            @RequestBody(required = false) Map<String, Object> body) {
        return api.run(false,
                c -> card.connect(c, body == null ? null : (String) body.get("reader")));
    }

    @PostMapping("/reader/disconnect")
    public ResponseEntity<Map<String, Object>> disconnect() {
        return api.run(false, c -> card.disconnect());
    }

    @PostMapping("/admin/cards/diagnose-reader")
    public ResponseEntity<Map<String,Object>> diagnose(@RequestBody(required=false) Map<String,Object> body) {
        return api.run(false,c->card.diagnose(c,body!=null && body.get("reader") instanceof String s?s:null));
    }

    // PIN
    @PostMapping("/pin/create")
    public ResponseEntity<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        return api.run(true, c -> card.createPin(c, body.get("pin"), body.get("otp")));
    }

    @PostMapping("/pin/verify")
    public ResponseEntity<Map<String, Object>> verify(@RequestBody Map<String, Object> body) {
        return api.run(true, c -> card.verifyPin(c, body.get("pin")));
    }

    @PostMapping("/pin/change")
    public ResponseEntity<Map<String, Object>> change(@RequestBody Map<String, Object> body) {
        return api.run(true, c -> card.changePin(c, body.get("oldPin"), body.get("newPin")));
    }

    @PostMapping("/pin/logout")
    public ResponseEntity<Map<String, Object>> logout() {
        return api.run(true, card::logout);
    }

    @GetMapping("/pin/state")
    public ResponseEntity<Map<String, Object>> pinState() {
        return api.run(true, card::pin);
    }

    // Hồ sơ
    @GetMapping("/profile")
    public ResponseEntity<Map<String, Object>> readProfile() {
        return api.run(true, card::readProfile);
    }

    @PutMapping("/profile")
    public ResponseEntity<Map<String, Object>> writeProfile(@RequestBody Map<String, Object> body) {
        return api.run(true, c -> card.writeProfile(c, body));
    }

    @PutMapping("/profile/photo")
    public ResponseEntity<Map<String,Object>> writePhoto(@RequestBody Map<String,Object> body) {
        return api.run(true,c->card.updatePhoto(c,body));
    }

    // Ví
    @GetMapping("/wallet/balance")
    public ResponseEntity<Map<String, Object>> balance() {
        return api.run(true, card::balance);
    }

    @PostMapping("/wallet/topup")
    public ResponseEntity<Map<String, Object>> topup(@RequestBody Map<String, Object> body) {
        return api.run(true, c -> card.topup(c, body.get("amount"), body.get("pin")));
    }

    @PostMapping("/wallet/pay")
    public ResponseEntity<Map<String, Object>> pay(@RequestBody Map<String, Object> body) {
        return api.run(true, c -> card.pay(c, body.get("amount"), body.get("pin")));
    }
}
