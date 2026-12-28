package locker.shared.config;

import static org.junit.jupiter.api.Assertions.*;

import locker.SmartLockerApplication;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.env.MockEnvironment;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.Properties;
import java.util.UUID;

/** Dùng database/role thử nghiệm riêng; không xóa hoặc reset database của người dùng. */
@EnabledIfEnvironmentVariable(named = "LOCKER_RUN_DB_TESTS", matches = "true")
class DatabaseBootstrapIntegrationTest {
    private final Properties local = configuration();
    private final String url =
            System.getenv()
                    .getOrDefault(
                            "DB_URL",
                            local.getProperty(
                                    "spring.datasource.url",
                                    "jdbc:postgresql://localhost:5432/smart_locker"));
    private final String user =
            System.getenv()
                    .getOrDefault(
                            "DB_USER", local.getProperty("spring.datasource.username", "postgres"));
    private final String password =
            System.getenv()
                    .getOrDefault(
                            "DB_PASSWORD", local.getProperty("spring.datasource.password", ""));
    private final String maintenanceUrl = DatabaseBootstrap.target(url).maintenanceUrl();

    private static Properties configuration() {
        var properties = new Properties();
        for (Path path :
                new Path[] {
                    Path.of("application-local.properties"),
                    Path.of("../application-local.properties")
                }) {
            if (!Files.exists(path)) continue;
            try (var reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                properties.load(reader);
            } catch (Exception e) {
                throw new IllegalStateException("Không đọc được cấu hình DB kiểm thử.");
            }
        }
        return properties;
    }

    private String testUrl(String database) {
        return maintenanceUrl.replaceFirst("/postgres(?=\\?|$)", "/" + database);
    }

    private MockEnvironment environment(String database, String username, String secret) {
        return new MockEnvironment()
                .withProperty("locker.database.auto-create", "true")
                .withProperty("spring.datasource.url", testUrl(database))
                .withProperty("spring.datasource.username", username)
                .withProperty("spring.datasource.password", secret);
    }

    private void dropDatabase(String database) throws Exception {
        assertTrue(database.matches("locker_bootstrap_it_[a-f0-9]{12}"));
        try (var connection = DriverManager.getConnection(maintenanceUrl, user, password);
                var statement = connection.createStatement()) {
            statement.executeUpdate("DROP DATABASE IF EXISTS \"" + database + "\" WITH (FORCE)");
        }
    }

    @Test
    void firstBootCreatesDatabaseAndMigrationsAndSecondBootPreservesData() throws Exception {
        String database =
                "locker_bootstrap_it_"
                        + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        try {
            for (int run = 0; run < 2; run++) {
                var application = new SpringApplication(SmartLockerApplication.class);
                application.setWebApplicationType(WebApplicationType.NONE);
                try (var context =
                        application.run(
                                "--spring.profiles.active=dev",
                                "--spring.datasource.url=" + testUrl(database),
                                "--spring.datasource.username=" + user,
                                "--spring.datasource.password=" + password,
                                "--locker.database.auto-create=true",
                                "--locker.sepay.merchant-id=",
                                "--locker.legacy-json-path=target/nonexistent-bootstrap-import.json",
                                "--spring.main.banner-mode=off")) {
                    var db = context.getBean(JdbcTemplate.class);
                    assertEquals(
                            "17",
                            db.queryForObject(
                                    "SELECT version FROM flyway_schema_history WHERE success=TRUE"
                                        + " ORDER BY installed_rank DESC LIMIT 1",
                                    String.class));
                    assertEquals(
                            12, db.queryForObject("SELECT COUNT(*) FROM lockers", Integer.class));
                    if (run == 0)
                        db.update(
                                "INSERT INTO user_profiles(profile_code,full_name) VALUES (?,?)",
                                "UBOOTSTRAP000001",
                                "Preserve existing data");
                    assertEquals(
                            1,
                            db.queryForObject(
                                    "SELECT COUNT(*) FROM user_profiles WHERE"
                                        + " profile_code='UBOOTSTRAP000001'",
                                    Integer.class));
                }
            }
        } finally {
            dropDatabase(database);
        }
    }

    @Test
    void missingCreatedbPermissionFailsClearlyButExistingDatabaseNeedsNoCreatedb()
            throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        String database = "locker_bootstrap_it_" + suffix;
        String role = "locker_bootstrap_role_" + suffix;
        String temporary = UUID.randomUUID().toString();
        try (Connection connection = DriverManager.getConnection(maintenanceUrl, user, password)) {
            try (var permissions =
                    connection
                            .createStatement()
                            .executeQuery(
                                    "SELECT rolsuper OR rolcreaterole FROM pg_roles WHERE"
                                        + " rolname=current_user")) {
                assertTrue(permissions.next());
                org.junit.jupiter.api.Assumptions.assumeTrue(
                        permissions.getBoolean(1),
                        "Test role needs CREATEROLE on the configured test administrator.");
            }
            try (var statement = connection.createStatement()) {
                statement.executeUpdate(
                        "CREATE ROLE \""
                                + role
                                + "\" LOGIN NOCREATEDB PASSWORD '"
                                + temporary
                                + "'");
            }
            try {
                var denied = new DatabaseBootstrap(environment(database, role, temporary));
                var error =
                        assertThrows(
                                IllegalStateException.class,
                                () -> denied.postProcessBeanFactory(null));
                assertTrue(error.getMessage().contains("CREATEDB"));
                assertFalse(error.getMessage().contains(temporary));
                // Database postgres có sẵn; kết nối bằng role NOCREATEDB vẫn được chấp nhận.
                assertDoesNotThrow(
                        () ->
                                new DatabaseBootstrap(environment("postgres", role, temporary))
                                        .postProcessBeanFactory(null));
                var invalid =
                        new DatabaseBootstrap(
                                environment("postgres", role, "wrong-password-secret"));
                var authentication =
                        assertThrows(
                                IllegalStateException.class,
                                () -> invalid.postProcessBeanFactory(null));
                assertFalse(authentication.getMessage().contains("wrong-password-secret"));
                assertTrue(authentication.getMessage().contains("PostgreSQL"));
            } finally {
                assertTrue(role.matches("locker_bootstrap_role_[a-f0-9]{12}"));
                try (var statement = connection.createStatement()) {
                    statement.executeUpdate("DROP ROLE \"" + role + "\"");
                }
                dropDatabase(database);
            }
        }
    }
}
