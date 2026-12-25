package locker.shared.security;

/** Tên thuộc tính phiên dùng chung giữa bộ lọc truy cập và API đăng nhập. */
public final class AdminSession {
    public static final String AUTHENTICATED = "adminAuthenticated";
    public static final String CSRF_TOKEN = "adminCsrfToken";

    private AdminSession() {}
}
