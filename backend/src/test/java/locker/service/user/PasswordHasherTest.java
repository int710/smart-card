package locker.service.user;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class PasswordHasherTest {
    @Test void saltedHashesVerifyOnlyTheOriginalPassword() {
        String first=PasswordHasher.hash("my-long-password");
        assertTrue(PasswordHasher.verify("my-long-password",first));
        assertFalse(PasswordHasher.verify("wrong-password",first));
        assertNotEquals(first,PasswordHasher.hash("my-long-password"));
        assertFalse(PasswordHasher.verify("my-long-password","malformed"));
        assertThrows(IllegalArgumentException.class,()->PasswordHasher.hash("1234"));
    }
}
