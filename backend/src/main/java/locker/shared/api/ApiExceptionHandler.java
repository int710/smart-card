package locker.shared.api;

import locker.features.card.domain.CardException;
import locker.features.user.domain.UserForbiddenException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.LinkedHashMap;
import java.util.Map;

/** Một hợp đồng lỗi cho API web và app; lỗi APDU vẫn giữ nhật ký riêng của phiên thẻ. */
@RestControllerAdvice(annotations = RestController.class)
public class ApiExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(CardException.class)
    public ResponseEntity<Map<String, Object>> card(CardException error) {
        var body = body(error.getMessage());
        body.put("sw", error.sw);
        body.put("tries", error.tries);
        return ResponseEntity.status(error.status).body(body);
    }

    @ExceptionHandler(UserForbiddenException.class)
    public ResponseEntity<Map<String, Object>> forbidden(UserForbiddenException error) {
        return failure(403, error.getMessage());
    }

    @ExceptionHandler(SecurityException.class)
    public ResponseEntity<Map<String, Object>> unauthorized(SecurityException error) {
        return failure(401, error.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> invalid(IllegalArgumentException error) {
        return failure(400, error.getMessage());
    }

    @ExceptionHandler({
        HttpMessageNotReadableException.class,
        MethodArgumentTypeMismatchException.class
    })
    public ResponseEntity<Map<String, Object>> malformed(Exception error) {
        return failure(400, "Dữ liệu yêu cầu không hợp lệ.");
    }

    @ExceptionHandler({
        org.springframework.web.bind.ServletRequestBindingException.class,
        org.springframework.web.HttpRequestMethodNotSupportedException.class,
        org.springframework.web.HttpMediaTypeNotSupportedException.class,
        org.springframework.web.HttpMediaTypeNotAcceptableException.class
    })
    public ResponseEntity<Map<String, Object>> invalidHttp(Exception error) {
        var status = ((org.springframework.web.ErrorResponse) error).getStatusCode();
        return ResponseEntity.status(status).body(body("Yêu cầu HTTP không hợp lệ."));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, Object>> unavailable(IllegalStateException error) {
        log.warn("API service unavailable", error);
        return failure(503, "Dịch vụ chưa sẵn sàng. Vui lòng thử lại sau.");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> unexpected(Exception error) {
        log.error("Unhandled API failure", error);
        return failure(500, "Không thể hoàn tất yêu cầu. Vui lòng thử lại sau.");
    }

    private static ResponseEntity<Map<String, Object>> failure(int status, String message) {
        return ResponseEntity.status(status).body(body(message));
    }

    private static Map<String, Object> body(String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", false);
        body.put("error", message == null ? "Không thể hoàn tất yêu cầu." : message);
        return body;
    }
}
