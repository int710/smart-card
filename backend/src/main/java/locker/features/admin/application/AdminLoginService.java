package locker.features.admin.application;

import locker.shared.security.PasswordHasher;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Service
public final class AdminLoginService {
    private static final int ATTEMPT_LIMIT = 5;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(5);

    public enum Status {
        ACCEPTED,
        INVALID,
        LOCKED,
        UNCONFIGURED
    }

    public record Result(Status status, int attemptsRemaining, long retryAfterSeconds) {}

    private final String passwordHash;
    private final Clock clock;
    private int failures;
    private Instant lockedUntil;

    @Autowired
    public AdminLoginService(@Value("${locker.admin.password-hash:}") String passwordHash) {
        this(passwordHash, Clock.systemUTC());
    }

    AdminLoginService(String passwordHash, Clock clock) {
        if (!passwordHash.isBlank() && !PasswordHasher.isValidHash(passwordHash))
            throw new IllegalStateException(
                    "locker.admin.password-hash không hợp lệ. Chạy"
                        + " scripts/set-admin-password.ps1.");
        this.passwordHash = passwordHash;
        this.clock = clock;
    }

    // Một admin dùng chung bộ đếm ở server; đồng bộ để request song song không vượt lượt.
    public synchronized Result authenticate(Object submitted) {
        if (passwordHash.isBlank()) return new Result(Status.UNCONFIGURED, 0, 0);
        Instant now = clock.instant();
        if (lockedUntil != null) {
            if (now.isBefore(lockedUntil)) {
                long millis = Duration.between(now, lockedUntil).toMillis();
                return new Result(Status.LOCKED, 0, Math.max(1, (millis + 999) / 1000));
            }
            clearFailures();
        }
        if (submitted instanceof String password && PasswordHasher.verify(password, passwordHash)) {
            clearFailures();
            return new Result(Status.ACCEPTED, ATTEMPT_LIMIT, 0);
        }
        failures++;
        if (failures == ATTEMPT_LIMIT) {
            lockedUntil = clock.instant().plus(LOCK_DURATION);
            return new Result(Status.LOCKED, 0, LOCK_DURATION.toSeconds());
        }
        return new Result(Status.INVALID, ATTEMPT_LIMIT - failures, 0);
    }

    private void clearFailures() {
        failures = 0;
        lockedUntil = null;
    }
}
