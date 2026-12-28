package locker.shared.config;

import static org.junit.jupiter.api.Assertions.*;

import locker.shared.security.PasswordHasher;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class ProductionConfigGuardTest {
    private static final String ADMIN_HASH = PasswordHasher.hash("test-admin-password-only");

    private MockEnvironment configured() {
        var env = new MockEnvironment();
        env.setActiveProfiles("prod");
        return env.withProperty("locker.admin.password-hash", ADMIN_HASH)
                .withProperty("spring.datasource.password", "test-db-password-only")
                .withProperty(
                        "locker.card.registry-signing-key",
                        "test-registry-key-with-at-least-32-bytes");
    }

    @Test
    void productionRejectsMissingSecretsAndDemoProfiles() {
        var missing = new MockEnvironment();
        missing.setActiveProfiles("prod");
        assertThrows(
                IllegalStateException.class,
                () -> new ProductionConfigGuard(missing).afterPropertiesSet());
        var mixed = configured();
        mixed.setActiveProfiles("prod", "sepay-sandbox");
        assertThrows(
                IllegalStateException.class,
                () -> new ProductionConfigGuard(mixed).afterPropertiesSet());
    }

    @Test
    void productionAcceptsExplicitSecretsWithPaymentsDisabled() {
        assertDoesNotThrow(() -> new ProductionConfigGuard(configured()).afterPropertiesSet());
    }

    @Test
    void productionRejectsSandboxPayments() {
        var env = configured().withProperty("locker.sepay.merchant-id", "SP-TEST-DEMO");
        assertThrows(
                IllegalStateException.class,
                () -> new ProductionConfigGuard(env).afterPropertiesSet());
    }
}
