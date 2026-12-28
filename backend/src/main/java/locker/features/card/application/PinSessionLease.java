package locker.features.card.application;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;

/** Owned by the synchronized PC/SC session; elapsed time never uses the wall clock. */
final class PinSessionLease {
    private final LongSupplier ticker;
    private long timeoutNanos = Duration.ofMinutes(2).toNanos();
    private long lastActivity;
    private String id;

    PinSessionLease() {
        this(System::nanoTime);
    }

    PinSessionLease(LongSupplier ticker) {
        this.ticker = ticker;
    }

    void configure(long seconds) {
        if (seconds < 1 || seconds > 3600)
            throw new IllegalArgumentException(
                    "PIN idle timeout must be between 1 and 3600 seconds.");
        timeoutNanos = Duration.ofSeconds(seconds).toNanos();
    }

    void start() {
        id = UUID.randomUUID().toString();
        lastActivity = ticker.getAsLong();
    }

    void clear() {
        id = null;
    }

    boolean expired() {
        return id != null && ticker.getAsLong() - lastActivity >= timeoutNanos;
    }

    boolean active() {
        return id != null && !expired();
    }

    boolean matches(String expected) {
        return active() && id.equals(expected);
    }

    boolean touch() {
        if (!active()) return false;
        lastActivity = ticker.getAsLong();
        return true;
    }

    void completeAuthorizedCommand() {
        // The facade holds the PC/SC lock throughout a command authorized before its deadline.
        if (id != null) lastActivity = ticker.getAsLong();
    }

    Map<String, Object> snapshot() {
        return active()
                ? Map.of(
                        "id",
                        id,
                        "idleTimeoutMs",
                        timeoutNanos / 1_000_000,
                        "remainingMs",
                        Math.max(
                                0,
                                (timeoutNanos - (ticker.getAsLong() - lastActivity)) / 1_000_000))
                : null;
    }
}
