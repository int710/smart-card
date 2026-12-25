package locker.shared.security;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PasswordHasherTest {
    @Test
    void saltedHashesVerifyOnlyTheOriginalPassword() {
        String first = PasswordHasher.hash("my-long-password");
        assertTrue(PasswordHasher.verify("my-long-password", first));
        assertFalse(PasswordHasher.verify("wrong-password", first));
        assertNotEquals(first, PasswordHasher.hash("my-long-password"));
        assertFalse(PasswordHasher.verify("my-long-password", "malformed"));
        assertThrows(IllegalArgumentException.class, () -> PasswordHasher.hash("1234"));
    }

    @Test
    void configurationRejectsPlaintextAndMalformedHashes() {
        assertFalse(PasswordHasher.isValidHash("plain-admin-password"));
        assertFalse(PasswordHasher.isValidHash("1000001$c2FsdA==$aGFzaA=="));
        assertFalse(PasswordHasher.isValidHash("210000$c2FsdA==$aGFzaA=="));
        assertTrue(PasswordHasher.isValidHash(PasswordHasher.hash("admin-test-password")));
    }
}
