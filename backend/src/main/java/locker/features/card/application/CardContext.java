package locker.features.card.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Trace của một yêu cầu; dữ liệu nhạy cảm được che tại biên APDU. */
public final class CardContext {
    public record ApduLog(String label, String cmd, String rsp, String sw, double durationMs) {}

    private final long startedNanos = System.nanoTime();
    public final List<ApduLog> log = new ArrayList<>();

    static double elapsedMillis(long startedNanos) {
        return (System.nanoTime() - startedNanos) / 1_000_000.0;
    }

    public Map<String, Object> timings() {
        return Map.of(
                "totalMs", elapsedMillis(startedNanos),
                "apduMs", log.stream().mapToDouble(ApduLog::durationMs).sum(),
                "apduCount", log.size());
    }
}
