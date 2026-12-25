package locker.features.card.domain;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

class CardInputTest {
    @Test
    void rejectsUnknownTypesFieldsControlsAndInvalidUtf8InputBeforeCardAccess() {
        for (Object value :
                new Object[] {123, true, "Hue\n", "\u200bHue", "\ud800", "ế".repeat(22)}) {
            assertThrows(IllegalArgumentException.class, () -> CardInput.contact(value, "quequan"));
        }
        assertThrows(
                IllegalArgumentException.class,
                () -> CardInput.onlyFields(Map.of("balance", 100000), Set.of("pin", "phone")));
        assertEquals("Huế", CardInput.contact("  Huế  ", "quequan"));
    }

    @Test
    void phoneAndEmailRulesAreExplicitAndOptionalFieldsCanBeCleared() {
        assertEquals("", CardInput.contact("", "phone"));
        for (String value : new String[] {"0912345678", "0123456789"})
            assertEquals(value, CardInput.contact(value, "phone"));
        assertEquals("user@example.com", CardInput.contact("user@example.com", "email"));
        for (String value :
                new String[] {
                    "123456789",
                    "01234567890",
                    "123456789012",
                    "+84912345678",
                    "........",
                    "+",
                    "0912 abc",
                    "09123a5678"
                })
            assertThrows(IllegalArgumentException.class, () -> CardInput.contact(value, "phone"));
        for (String value :
                new String[] {
                    "user@",
                    "a@@b.com",
                    "a b@c.com",
                    "<a>@b.com",
                    "a@b.com\r\n",
                    "a@b..com",
                    "a..b@c.com",
                    "a@-b.com",
                    "a@b-.com"
                })
            assertThrows(IllegalArgumentException.class, () -> CardInput.contact(value, "email"));
    }
}
