package locker.shared.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.context.EnvironmentAware;
import org.springframework.core.Ordered;
import org.springframework.core.PriorityOrdered;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/** Chạy trước DataSource/Flyway: tạo database còn thiếu, không thay đổi database đã có. */
@Component
public final class DatabaseBootstrap
        implements BeanFactoryPostProcessor, PriorityOrdered, EnvironmentAware {
    private static final Logger log = LoggerFactory.getLogger(DatabaseBootstrap.class);
    private Environment environment;

    public DatabaseBootstrap() {}

    public DatabaseBootstrap(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory)
            throws BeansException {
        if (!environment.getProperty("locker.database.auto-create", Boolean.class, false)) return;
        String url = environment.getProperty("spring.datasource.url", "");
        Properties properties = new Properties();
        properties.setProperty("user", environment.getProperty("spring.datasource.username", ""));
        properties.setProperty(
                "password", environment.getProperty("spring.datasource.password", ""));
        properties.setProperty("connectTimeout", "10");
        properties.setProperty("socketTimeout", "15");
        properties.setProperty("ApplicationName", "SmartLocker database bootstrap");
        try (Connection ignored = DriverManager.getConnection(url, properties)) {
            // Tài khoản không có CREATEDB vẫn chạy được với database đã tồn tại.
            return;
        } catch (SQLException error) {
            if (!"3D000".equals(error.getSQLState())) throw unavailable(error);
        }

        Target target = target(url);
        try (Connection maintenance =
                DriverManager.getConnection(target.maintenanceUrl(), properties)) {
            maintenance.setAutoCommit(true); // PostgreSQL cấm CREATE DATABASE trong transaction.
            if (!exists(maintenance, target.name())) {
                try (var statement = maintenance.createStatement()) {
                    statement.executeUpdate(
                            "CREATE DATABASE \"" + target.name().replace("\"", "\"\"") + "\"");
                    log.info(
                            "Đã khởi tạo database PostgreSQL {}; Flyway sẽ tạo schema và bảng.",
                            target.name());
                } catch (SQLException concurrent) {
                    // Một backend khác có thể vừa tạo cùng database; chỉ bỏ qua nếu đã có thật.
                    if (!("42P04".equals(concurrent.getSQLState())
                                    || "23505".equals(concurrent.getSQLState()))
                            || !exists(maintenance, target.name())) throw concurrent;
                }
            }
        } catch (SQLException error) {
            if ("42501".equals(error.getSQLState()))
                throw new IllegalStateException(
                        "Chưa có database và tài khoản PostgreSQL không có quyền CREATEDB. Cấp"
                                + " quyền tạo database hoặc tạo database đích trước rồi chạy lại"
                                + " backend.");
            throw unavailable(error);
        }
        try (Connection ignored = DriverManager.getConnection(url, properties)) {
            // Xác nhận kết nối lại trước khi bàn giao cho pool và migration thông thường.
        } catch (SQLException error) {
            throw unavailable(error);
        }
    }

    private static boolean exists(Connection connection, String name) throws SQLException {
        try (var statement =
                connection.prepareStatement("SELECT 1 FROM pg_database WHERE datname=?")) {
            statement.setString(1, name);
            try (var result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    record Target(String name, String maintenanceUrl) {}

    static Target target(String jdbcUrl) {
        try {
            if (!jdbcUrl.startsWith("jdbc:postgresql://")) throw new IllegalArgumentException();
            URI uri = URI.create(jdbcUrl.substring(5));
            String path = uri.getPath();
            String name = path == null || path.length() < 2 ? "" : path.substring(1);
            if (uri.getHost() == null
                    || uri.getUserInfo() != null
                    || uri.getFragment() != null
                    || name.isBlank()
                    || name.contains("/")
                    || name.codePoints().anyMatch(Character::isISOControl)
                    || name.getBytes(StandardCharsets.UTF_8).length > 63)
                throw new IllegalArgumentException();
            String maintenanceUrl =
                    "jdbc:postgresql://"
                            + uri.getRawAuthority()
                            + "/postgres"
                            + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
            return new Target(name, maintenanceUrl);
        } catch (IllegalArgumentException error) {
            throw new IllegalStateException(
                    "Tự tạo database cần URL jdbc:postgresql://host:port/ten_database hợp lệ. Với"
                            + " URL đặc biệt, tạo database trước hoặc tắt"
                            + " locker.database.auto-create.");
        }
    }

    private static IllegalStateException unavailable(SQLException error) {
        // Không đưa URL có thể chứa mật khẩu vào log hoặc thông báo khởi động.
        return new IllegalStateException(
                "Không thể khởi tạo/kết nối PostgreSQL (SQLSTATE "
                        + error.getSQLState()
                        + "). Kiểm tra dịch vụ PostgreSQL, địa chỉ, tài khoản và mật khẩu trong cấu"
                        + " hình local. Backend tự tạo database/bảng, không tự cài đặt dịch vụ"
                        + " PostgreSQL.");
    }
}
