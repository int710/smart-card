package locker.shared.config;

import locker.shared.security.PasswordHasher;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Set;

/** Dừng ngay khi bật prod nhưng vẫn dùng cấu hình thiếu hoặc cấu hình demo. */
@Component
public final class ProductionConfigGuard implements InitializingBean {
    private final Environment environment;

    public ProductionConfigGuard(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void afterPropertiesSet() {
        var profiles = Set.copyOf(Arrays.asList(environment.getActiveProfiles()));
        if (!profiles.contains("prod")) return;
        require(
                !profiles.contains("dev") && !profiles.contains("zalopay-sandbox"),
                "Không trộn prod với dev hoặc sandbox.");
        require(
                PasswordHasher.isValidHash(value("locker.admin.password-hash", "")),
                "Prod cần locker.admin.password-hash hợp lệ; chạy scripts/set-admin-password.ps1.");
        require(
                !value("spring.datasource.password", "").isBlank(),
                "Prod cần mật khẩu cơ sở dữ liệu.");
        String registryKey = value("locker.card.registry-signing-key", "");
        require(
                registryKey.getBytes(StandardCharsets.UTF_8).length >= 32
                        && !registryKey.equals("ATBM-SMART-LOCKER-ADMIN-KEY-2026"),
                "Prod cần khóa ký sổ đăng ký riêng, ít nhất 32 byte.");
        if (!value("locker.zalopay.app-id", "").isBlank()) {
            require(
                    !value("locker.zalopay.app-id", "").equals("2554"),
                    "Prod không dùng merchant demo.");
            require(
                    value("locker.zalopay.base-url", "").equals("https://openapi.zalopay.vn/v2"),
                    "Prod cần endpoint thanh toán chính thức.");
            for (String field : new String[] {"key1", "key2", "callback-url", "return-url"}) {
                require(
                        !value("locker.zalopay." + field, "").isBlank(),
                        "Thiếu cấu hình thanh toán prod: " + field);
            }
            require(
                    value("locker.zalopay.callback-url", "").startsWith("https://")
                            && value("locker.zalopay.return-url", "").startsWith("https://"),
                    "URL thanh toán prod cần HTTPS.");
        }
    }

    private String value(String key, String fallback) {
        return environment.getProperty(key, fallback);
    }

    private static void require(boolean valid, String message) {
        if (!valid) throw new IllegalStateException(message);
    }
}
