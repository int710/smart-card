package locker.shared.config;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class DatabaseBootstrapTest {
    @Test
    void disabledBootstrapDoesNotRequireDatabaseOrCredentials() {
        assertDoesNotThrow(
                () -> new DatabaseBootstrap(new MockEnvironment()).postProcessBeanFactory(null));
    }

    @Test
    void maintenanceUrlPreservesHostPortAndConnectionOptions() {
        var target =
                DatabaseBootstrap.target(
                        "jdbc:postgresql://localhost:5433/smart_locker?sslmode=require");
        assertEquals("smart_locker", target.name());
        assertEquals(
                "jdbc:postgresql://localhost:5433/postgres?sslmode=require",
                target.maintenanceUrl());
        assertEquals(
                "my-db", DatabaseBootstrap.target("jdbc:postgresql://[::1]:5432/my-db").name());
        assertEquals(
                "demo\"name",
                DatabaseBootstrap.target("jdbc:postgresql://localhost/demo%22name").name());
        assertEquals(
                "demo+name",
                DatabaseBootstrap.target("jdbc:postgresql://localhost/demo+name").name());
    }

    @Test
    void invalidOrAmbiguousDatabaseNamesAreRejectedWithoutEchoingSecrets() {
        for (String url :
                new String[] {
                    "jdbc:mysql://localhost/db",
                    "jdbc:postgresql://host/",
                    "jdbc:postgresql://user:secret@host/db",
                    "jdbc:postgresql://host/a/b",
                    "jdbc:postgresql://host/db#x",
                    "jdbc:postgresql://host/" + "a".repeat(64)
                }) {
            var error =
                    assertThrows(IllegalStateException.class, () -> DatabaseBootstrap.target(url));
            assertFalse(error.getMessage().contains("secret"));
        }
    }
}
