package locker.features.kiosk.api;

import locker.features.kiosk.application.KioskService;
import locker.shared.api.ApiResponseService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/kiosk")
public class AdminKioskController {
    private final KioskService kiosk;
    private final ApiResponseService api;

    public AdminKioskController(KioskService kiosk, ApiResponseService api) {
        this.kiosk = kiosk;
        this.api = api;
    }

    @PostMapping("/clock")
    public ResponseEntity<Map<String, Object>> advance(@RequestBody Map<String, Object> body) {
        return api.run(false, ctx -> kiosk.advance(body.get("minutes")));
    }

    @PostMapping("/reset")
    public ResponseEntity<Map<String, Object>> reset() {
        return api.run(false, ctx -> kiosk.reset());
    }
}
