package locker.shared.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Component
public class AdminSessionInterceptor implements HandlerInterceptor {
    @Override
    public boolean preHandle(
            HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        String path = request.getRequestURI();
        if (path.equals("/api/admin/auth/login") || path.equals("/api/admin/auth/session"))
            return true;

        HttpSession session = request.getSession(false);
        if (session == null
                || !Boolean.TRUE.equals(session.getAttribute(AdminSession.AUTHENTICATED))) {
            reject(
                    response,
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "Đăng nhập quản trị để tiếp tục.");
            return false;
        }

        String method = request.getMethod();
        if (!method.equals("GET") && !method.equals("HEAD") && !method.equals("OPTIONS")) {
            Object stored = session.getAttribute(AdminSession.CSRF_TOKEN);
            String supplied = request.getHeader("X-CSRF-Token");
            if (!(stored instanceof String token)
                    || supplied == null
                    || !MessageDigest.isEqual(
                            token.getBytes(StandardCharsets.UTF_8),
                            supplied.getBytes(StandardCharsets.UTF_8))) {
                reject(response, HttpServletResponse.SC_FORBIDDEN, "CSRF token không hợp lệ.");
                return false;
            }
        }
        return true;
    }

    private static void reject(HttpServletResponse response, int status, String message)
            throws java.io.IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"ok\":false,\"error\":\"" + message + "\"}");
    }
}
