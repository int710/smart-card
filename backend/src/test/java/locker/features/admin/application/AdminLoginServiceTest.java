package locker.features.admin.application;

import static org.junit.jupiter.api.Assertions.*;

import locker.shared.security.PasswordHasher;

import org.junit.jupiter.api.Test;

import java.time.*;
import java.util.concurrent.*;

class AdminLoginServiceTest {
    private static final String PASSWORD = "admin-test-password";
    private static final String HASH = PasswordHasher.hash(PASSWORD);

    private static final class TestClock extends Clock {
        private Instant now = Instant.parse("2026-12-25T00:00:00Z");

        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        public Clock withZone(ZoneId zone) {
            return this;
        }

        public Instant instant() {
            return now;
        }

        void advance(long seconds) {
            now = now.plusSeconds(seconds);
        }
    }

    @Test
    void fifthFailureLocksEvenTheCorrectPasswordUntilTheDeadline() {
        var clock = new TestClock();
        var service = new AdminLoginService(HASH, clock);
        for (int attempt = 1; attempt < 5; attempt++) {
            var result = service.authenticate("wrong-password");
            assertEquals(AdminLoginService.Status.INVALID, result.status());
            assertEquals(5 - attempt, result.attemptsRemaining());
        }
        assertEquals(300, service.authenticate("wrong-password").retryAfterSeconds());
        clock.advance(1);
        assertEquals(299, service.authenticate(PASSWORD).retryAfterSeconds());
        clock.advance(298);
        assertEquals(1, service.authenticate(PASSWORD).retryAfterSeconds());
        clock.advance(1);
        assertEquals(AdminLoginService.Status.ACCEPTED, service.authenticate(PASSWORD).status());
        assertEquals(4, service.authenticate("wrong-password").attemptsRemaining());
    }

    @Test
    void successfulLoginClearsPreviousFailuresAndInvalidInputCannotAuthenticate() {
        var service = new AdminLoginService(HASH, new TestClock());
        service.authenticate("wrong-password");
        service.authenticate("wrong-password");
        assertEquals(AdminLoginService.Status.ACCEPTED, service.authenticate(PASSWORD).status());
        assertEquals(4, service.authenticate(null).attemptsRemaining());
        assertEquals(3, service.authenticate(12345).attemptsRemaining());
        assertEquals(2, service.authenticate("x".repeat(129)).attemptsRemaining());
    }

    @Test
    void concurrentRequestsShareTheSameAttemptBudget() throws Exception {
        var service = new AdminLoginService(HASH, new TestClock());
        var pool = Executors.newFixedThreadPool(6);
        try {
            var results = new java.util.ArrayList<Future<AdminLoginService.Result>>();
            for (int i = 0; i < 6; i++)
                results.add(pool.submit(() -> service.authenticate("wrong-password")));
            int invalid = 0, locked = 0;
            for (var future : results) {
                var result = future.get(10, TimeUnit.SECONDS);
                if (result.status() == AdminLoginService.Status.INVALID) invalid++;
                if (result.status() == AdminLoginService.Status.LOCKED) locked++;
            }
            assertEquals(4, invalid);
            assertEquals(2, locked);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void missingConfigurationDisablesLoginAndPlaintextConfigurationIsRejected() {
        assertEquals(
                AdminLoginService.Status.UNCONFIGURED,
                new AdminLoginService("", new TestClock()).authenticate(PASSWORD).status());
        assertThrows(
                IllegalStateException.class,
                () -> new AdminLoginService(PASSWORD, new TestClock()));
    }
}
