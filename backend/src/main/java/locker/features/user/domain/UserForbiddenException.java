package locker.features.user.domain;

public class UserForbiddenException extends SecurityException {
    public UserForbiddenException(String message) {
        super(message);
    }
}
