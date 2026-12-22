package locker.service.user;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.DuplicateKeyException;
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
    public record Profile(String code, String fullName, String dateOfBirth, String hometown, String phone, String email, String username) {}
    public record Identity(UUID accountId, String profileCode, String username) {}
    private final JdbcTemplate db;
    private final SecureRandom random = new SecureRandom();
    private final String dummyHash = PasswordHasher.hash("unused-account-password");
    public UserAccountService(JdbcTemplate db) { this.db = db; }

    private static final String PROFILE_SQL = "SELECT p.*, a.username FROM user_profiles p LEFT JOIN user_accounts a ON a.profile_code=p.profile_code";
    public List<Profile> listProfiles(String query) {
        String q = "%" + (query == null ? "" : query.trim().toLowerCase(Locale.ROOT)) + "%";
        return db.query(PROFILE_SQL + " WHERE LOWER(p.full_name) LIKE ? OR LOWER(p.profile_code) LIKE ? OR LOWER(a.username) LIKE ? ORDER BY p.created_at DESC LIMIT 500",
            (r,n) -> new Profile(r.getString("profile_code"),r.getString("full_name"),r.getString("date_of_birth"),r.getString("hometown"),r.getString("phone"),r.getString("email"),r.getString("username")), q,q,q);
    }
    public Profile getProfile(String code) {
        return db.query(PROFILE_SQL + " WHERE p.profile_code=?",
            (r,n) -> new Profile(r.getString("profile_code"),r.getString("full_name"),r.getString("date_of_birth"),r.getString("hometown"),r.getString("phone"),r.getString("email"),r.getString("username")), code)
            .stream().findFirst().orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hồ sơ người dùng."));
    }
    public Profile createProfile(Map<String,Object> body) {
        String name = text(body,"fullName",64,true), dob = text(body,"dateOfBirth",10,false);
        if (!dob.isEmpty()) {
            try { if (java.time.LocalDate.parse(dob).isAfter(java.time.LocalDate.now())) throw new IllegalArgumentException(); }
            catch (RuntimeException e) { throw new IllegalArgumentException("Ngày sinh phải hợp lệ, theo định dạng yyyy-MM-dd và không ở tương lai."); }
        }
        String hometown = text(body,"hometown",64,false), phone = text(body,"phone",32,false), email = text(body,"email",64,false);
        if (!email.isEmpty() && !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) throw new IllegalArgumentException("Email không hợp lệ.");
        String code = "U" + UUID.randomUUID().toString().replace("-", "").substring(0,15).toUpperCase(Locale.ROOT);
        db.update("INSERT INTO user_profiles(profile_code,full_name,date_of_birth,hometown,phone,email) VALUES (?,?,?,?,?,?)",code,name,dob,hometown,phone,email);
        return getProfile(code);
    }
    public Profile createAccount(String profileCode, Map<String,Object> body) {
        Profile profile = getProfile(profileCode);
        if (profile.username() != null) throw new IllegalArgumentException("Hồ sơ đã có tài khoản đăng nhập.");
        String username = text(body,"username",64,true).toLowerCase(Locale.ROOT);
        if (!username.matches("[a-z0-9][a-z0-9._-]{2,63}")) throw new IllegalArgumentException("Tên tài khoản gồm 3–64 ký tự: chữ không dấu, số, dấu chấm, gạch dưới hoặc gạch ngang.");
        String password = body.get("password") instanceof String s ? s : "";
        String hash = PasswordHasher.hash(password);
        try { db.update("INSERT INTO user_accounts(id,profile_code,username,password_hash) VALUES (?,?,?,?)",UUID.randomUUID(),profileCode,username,hash); }
        catch (DuplicateKeyException e) { throw new IllegalArgumentException("Tên tài khoản hoặc hồ sơ đã được sử dụng."); }
        return getProfile(profileCode);
    }
    @Transactional(noRollbackFor = SecurityException.class)
    public Map<String,Object> login(String username, String password) {
        String normalized = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        var rows = db.queryForList("SELECT * FROM user_accounts WHERE username=? FOR UPDATE", normalized);
        if (rows.isEmpty()) { PasswordHasher.verify(password,dummyHash); throw new SecurityException("Tên tài khoản hoặc mật khẩu không đúng."); }
        var account = rows.get(0);
        Instant now = Instant.now();
        Timestamp locked = (Timestamp) account.get("locked_until");
        if (!Boolean.TRUE.equals(account.get("enabled")) || locked != null && locked.toInstant().isAfter(now))
            throw new SecurityException("Tài khoản tạm khóa. Vui lòng thử lại sau.");
        UUID id = (UUID) account.get("id");
        if (!PasswordHasher.verify(password,(String)account.get("password_hash"))) {
            int attempts = locked != null ? 1 : ((Number)account.get("failed_attempts")).intValue() + 1;
            db.update("UPDATE user_accounts SET failed_attempts=?,locked_until=? WHERE id=?",attempts,attempts>=5?Timestamp.from(now.plusSeconds(900)):null,id);
            throw new SecurityException("Tên tài khoản hoặc mật khẩu không đúng.");
        }
        db.update("UPDATE user_accounts SET failed_attempts=0,locked_until=NULL WHERE id=?", id);
        db.update("DELETE FROM user_access_tokens WHERE expires_at <= ?", Timestamp.from(now));
        byte[] bytes = new byte[32]; random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant expires = now.plusSeconds(43200);
        db.update("INSERT INTO user_access_tokens(token_hash,account_id,expires_at) VALUES (?,?,?)",tokenHash(token),id,Timestamp.from(expires));
        return Map.of("ok",true,"accessToken",token,"tokenType","Bearer","expiresAt",expires,"profile",getProfile((String)account.get("profile_code")));
    }
    public Identity authenticate(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ") || authorization.length()>256)
            throw new SecurityException("Vui lòng đăng nhập tài khoản người dùng.");
        var rows = db.query("SELECT a.id,a.profile_code,a.username FROM user_access_tokens t JOIN user_accounts a ON a.id=t.account_id WHERE t.token_hash=? AND t.expires_at>CURRENT_TIMESTAMP AND a.enabled=TRUE",
            (r,n)->new Identity(r.getObject("id",UUID.class),r.getString("profile_code"),r.getString("username")),tokenHash(authorization.substring(7)));
        return rows.stream().findFirst().orElseThrow(()->new SecurityException("Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại."));
    }
    public void logout(String authorization) {
        if (authorization != null && authorization.startsWith("Bearer ")) db.update("DELETE FROM user_access_tokens WHERE token_hash=?",tokenHash(authorization.substring(7)));
    }
    public static String tokenHash(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }
    private static String text(Map<String,Object> body,String key,int max,boolean required) {
        String value = body.get(key) instanceof String s ? s.trim() : "";
        if (required && value.isEmpty()) throw new IllegalArgumentException("Vui lòng nhập " + key + ".");
        if (value.length()>max || (key.equals("fullName") || key.equals("hometown")) && value.getBytes(StandardCharsets.UTF_8).length>max)
            throw new IllegalArgumentException(key + " vượt giới hạn " + max + " byte/ký tự của thẻ.");
        return value;
    }
}
