package locker.features.user.application;

import locker.shared.security.PasswordHasher;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

@Service
public class UserAccountService {
    public record Profile(
            String code,
            String fullName,
            String dateOfBirth,
            String hometown,
            String phone,
            String email,
            String username,
            boolean passwordChangeRequired) {}

    public record TemporaryCredentials(String username, String temporaryPassword) {}

    public record CreatedProfile(Profile profile, TemporaryCredentials credentials) {}

    public record Identity(UUID accountId, String profileCode, String username) {}

    private final JdbcTemplate db;
    private final SecureRandom random = new SecureRandom();
    private final String dummyHash = PasswordHasher.hash("unused-account-password");

    public UserAccountService(JdbcTemplate db) {
        this.db = db;
    }

    private static final String PROFILE_SQL =
            "SELECT p.*, a.username, COALESCE(a.password_change_required,FALSE) AS"
                + " password_change_required FROM user_profiles p LEFT JOIN user_accounts a ON"
                + " a.profile_code=p.profile_code";

    public List<Profile> listProfiles(String query) {
        String q = "%" + (query == null ? "" : query.trim().toLowerCase(Locale.ROOT)) + "%";
        return db.query(
                PROFILE_SQL
                        + " WHERE LOWER(p.full_name) LIKE ? OR LOWER(p.profile_code) LIKE ? OR"
                        + " LOWER(a.username) LIKE ? ORDER BY p.created_at DESC LIMIT 500",
                (r, n) ->
                        new Profile(
                                r.getString("profile_code"),
                                r.getString("full_name"),
                                r.getString("date_of_birth"),
                                r.getString("hometown"),
                                r.getString("phone"),
                                r.getString("email"),
                                r.getString("username"),
                                r.getBoolean("password_change_required")),
                q,
                q,
                q);
    }

    public Profile getProfile(String code) {
        return db
                .query(
                        PROFILE_SQL + " WHERE p.profile_code=?",
                        (r, n) ->
                                new Profile(
                                        r.getString("profile_code"),
                                        r.getString("full_name"),
                                        r.getString("date_of_birth"),
                                        r.getString("hometown"),
                                        r.getString("phone"),
                                        r.getString("email"),
                                        r.getString("username"),
                                        r.getBoolean("password_change_required")),
                        code)
                .stream()
                .findFirst()
                .orElseThrow(
                        () -> new IllegalArgumentException("Không tìm thấy hồ sơ người dùng."));
    }

    @Transactional
    public CreatedProfile createProfile(Map<String, Object> body) {
        locker.features.card.domain.CardInput.onlyFields(
                body, Set.of("fullName", "dateOfBirth", "hometown", "phone", "email"));
        String name = text(body, "fullName", 64, true);
        String dob =
                locker.features.card.domain.CardInput.dateOfBirth(
                        body.getOrDefault("dateOfBirth", ""));
        String hometown = text(body, "hometown", 64, false),
                phone = text(body, "phone", 32, false),
                email = text(body, "email", 64, false);
        phone = locker.features.card.domain.CardInput.contact(phone, "phone");
        email = locker.features.card.domain.CardInput.contact(email, "email");
        String code =
                "U"
                        + UUID.randomUUID()
                                .toString()
                                .replace("-", "")
                                .substring(0, 15)
                                .toUpperCase(Locale.ROOT);
        db.update(
                "INSERT INTO"
                    + " user_profiles(profile_code,full_name,date_of_birth,hometown,phone,email)"
                    + " VALUES (?,?,?,?,?,?)",
                code,
                name,
                dob,
                hometown,
                phone,
                email);
        TemporaryCredentials credentials = generateAccount(code);
        return new CreatedProfile(getProfile(code), credentials);
    }

    /** Chỉ trả mật khẩu tạm khi tạo, không lưu hoặc trả lại qua API đọc hồ sơ. */
    @Transactional
    public TemporaryCredentials generateAccount(String profileCode) {
        if (getProfile(profileCode).username() != null)
            throw new IllegalArgumentException("Hồ sơ đã có tài khoản đăng nhập.");
        String username = profileCode.toLowerCase(Locale.ROOT);
        byte[] bytes = new byte[18];
        random.nextBytes(bytes);
        String password = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        try {
            db.update(
                    "INSERT INTO"
                        + " user_accounts(id,profile_code,username,password_hash,password_change_required)"
                        + " VALUES (?,?,?,?,TRUE)",
                    UUID.randomUUID(),
                    profileCode,
                    username,
                    PasswordHasher.hash(password));
        } catch (DuplicateKeyException e) {
            throw new IllegalArgumentException(
                    "Hồ sơ đã có tài khoản hoặc tên đăng nhập bị trùng.");
        }
        return new TemporaryCredentials(username, password);
    }

    @Transactional(noRollbackFor = SecurityException.class)
    public Map<String, Object> login(String username, String password) {
        String normalized = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        var rows =
                db.queryForList(
                        "SELECT * FROM user_accounts WHERE username=? FOR UPDATE", normalized);
        if (rows.isEmpty()) {
            PasswordHasher.verify(password, dummyHash);
            throw new SecurityException("Tên tài khoản hoặc mật khẩu không đúng.");
        }
        var account = rows.get(0);
        Instant now = Instant.now();
        Timestamp locked = (Timestamp) account.get("locked_until");
        if (!Boolean.TRUE.equals(account.get("enabled"))
                || locked != null && locked.toInstant().isAfter(now))
            throw new SecurityException("Tài khoản tạm khóa. Vui lòng thử lại sau.");
        UUID id = (UUID) account.get("id");
        if (!PasswordHasher.verify(password, (String) account.get("password_hash"))) {
            int attempts =
                    locked != null ? 1 : ((Number) account.get("failed_attempts")).intValue() + 1;
            db.update(
                    "UPDATE user_accounts SET failed_attempts=?,locked_until=? WHERE id=?",
                    attempts,
                    attempts >= 5 ? Timestamp.from(now.plusSeconds(900)) : null,
                    id);
            throw new SecurityException("Tên tài khoản hoặc mật khẩu không đúng.");
        }
        db.update("UPDATE user_accounts SET failed_attempts=0,locked_until=NULL WHERE id=?", id);
        db.update("DELETE FROM user_access_tokens WHERE expires_at <= ?", Timestamp.from(now));
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant expires = now.plusSeconds(43200);
        db.update(
                "INSERT INTO user_access_tokens(token_hash,account_id,expires_at) VALUES (?,?,?)",
                tokenHash(token),
                id,
                Timestamp.from(expires));
        return Map.of(
                "ok",
                true,
                "accessToken",
                token,
                "tokenType",
                "Bearer",
                "expiresAt",
                expires,
                "profile",
                getProfile((String) account.get("profile_code")));
    }

    public Identity authenticate(String authorization) {
        return authenticate(authorization, false);
    }

    public Identity authenticateSession(String authorization) {
        return authenticate(authorization, true);
    }

    private Identity authenticate(String authorization, boolean allowPasswordChange) {
        if (authorization == null
                || !authorization.startsWith("Bearer ")
                || authorization.length() > 256)
            throw new SecurityException("Vui lòng đăng nhập tài khoản người dùng.");
        var rows =
                db.query(
                        "SELECT a.id,a.profile_code,a.username,a.password_change_required FROM"
                            + " user_access_tokens t JOIN user_accounts a ON a.id=t.account_id"
                            + " WHERE t.token_hash=? AND t.expires_at>CURRENT_TIMESTAMP AND"
                            + " a.enabled=TRUE",
                        (r, n) -> {
                            if (!allowPasswordChange && r.getBoolean("password_change_required"))
                                throw new locker.features.user.domain.UserForbiddenException(
                                        "Bạn cần đổi mật khẩu tạm trước khi sử dụng tài khoản.");
                            return new Identity(
                                    r.getObject("id", UUID.class),
                                    r.getString("profile_code"),
                                    r.getString("username"));
                        },
                        tokenHash(authorization.substring(7)));
        return rows.stream()
                .findFirst()
                .orElseThrow(
                        () ->
                                new SecurityException(
                                        "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại."));
    }

    @Transactional
    public Map<String, Object> changePassword(
            String authorization, String currentPassword, String newPassword) {
        Identity identity = authenticateSession(authorization);
        var account =
                db.queryForMap(
                        "SELECT * FROM user_accounts WHERE id=? FOR UPDATE", identity.accountId());
        if (!PasswordHasher.verify(currentPassword, (String) account.get("password_hash")))
            throw new IllegalArgumentException("Mật khẩu hiện tại không đúng.");
        if (currentPassword.equals(newPassword))
            throw new IllegalArgumentException("Mật khẩu mới phải khác mật khẩu hiện tại.");
        String hash = PasswordHasher.hash(newPassword);
        db.update(
                "UPDATE user_accounts SET"
                    + " password_hash=?,password_change_required=FALSE,failed_attempts=0,locked_until=NULL"
                    + " WHERE id=?",
                hash,
                identity.accountId());
        // Thu hồi mọi phiên cũ, trả phiên mới cho thiết bị vừa đổi thành công.
        db.update("DELETE FROM user_access_tokens WHERE account_id=?", identity.accountId());
        return login(identity.username(), newPassword);
    }

    public void logout(String authorization) {
        if (authorization != null && authorization.startsWith("Bearer "))
            db.update(
                    "DELETE FROM user_access_tokens WHERE token_hash=?",
                    tokenHash(authorization.substring(7)));
    }

    public static String tokenHash(String value) {
        try {
            return HexFormat.of()
                    .formatHex(
                            MessageDigest.getInstance("SHA-256")
                                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String text(Map<String, Object> body, String key, int max, boolean required) {
        Object input = body.getOrDefault(key, "");
        String value = locker.features.card.domain.CardInput.text(input, key, max, required);
        if (required && value.isEmpty())
            throw new IllegalArgumentException("Vui lòng nhập " + key + ".");
        if (value.length() > max
                || (key.equals("fullName") || key.equals("hometown"))
                        && value.getBytes(StandardCharsets.UTF_8).length > max)
            throw new IllegalArgumentException(
                    key + " vượt giới hạn " + max + " byte/ký tự của thẻ.");
        return value;
    }
}
