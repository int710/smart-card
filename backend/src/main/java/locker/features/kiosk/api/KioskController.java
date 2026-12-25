package locker.features.kiosk.api;

import locker.features.kiosk.application.KioskService;
import locker.shared.api.ApiResponseService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/kiosk")
public class KioskController {

    private final KioskService kiosk;
    private final ApiResponseService api;

    public KioskController(KioskService kiosk, ApiResponseService api) {
        this.kiosk = kiosk;
        this.api = api;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> view() {
        return api.run(false, c -> kiosk.view());
    }

    @PostMapping("/clock")
    public ResponseEntity<Map<String, Object>> clock(@RequestBody Map<String, Object> body) {
        return api.run(false, c -> kiosk.advance(body.get("minutes")));
    }

    @PostMapping("/reset")
    public ResponseEntity<Map<String, Object>> reset() {
        return api.run(false, c -> kiosk.reset());
    }

    @PostMapping("/rent")
    public ResponseEntity<Map<String, Object>> rent(@RequestBody Map<String, Object> body) {
        return api.run(false, c -> kiosk.rent(c, body.get("lockerId"), body.get("pin")));
    }

    @PostMapping("/retrieve")
    public ResponseEntity<Map<String, Object>> retrieve(@RequestBody Map<String, Object> body) {
        return api.run(false, c -> kiosk.retrieve(c, body.get("lockerId"), body.get("pin")));
    }
}
