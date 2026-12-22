package locker.service.user;
public class UserForbiddenException extends SecurityException {
    public UserForbiddenException(String message) { super(message); }
}
