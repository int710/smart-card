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
                !profiles.contains("dev") && !profiles.contains("sepay-sandbox"),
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
        require(
                value("locker.sepay.merchant-id", "").isBlank()
                        && value("locker.sepay.secret-key", "").isBlank(),
                "SePay hiện chỉ hỗ trợ Sandbox; không bật thanh toán Sandbox trong prod.");
    }

    private String value(String key, String fallback) {
        return environment.getProperty(key, fallback);
    }

    private static void require(boolean valid, String message) {
        if (!valid) throw new IllegalStateException(message);
    }
}
