package locker.features.card.domain;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class CardIdCodecTest {
    @org.junit.jupiter.api.Test
    void kioskIdIsStoredAsFullAsciiWithoutTruncation() {
        String id = "KIOSK202612240000001";
        assertEquals(40, CardIdCodec.chipId(id).length());
        assertEquals(
                id,
                new String(
                        java.util.HexFormat.of().parseHex(CardIdCodec.chipId(id)),
                        java.nio.charset.StandardCharsets.US_ASCII));
        for (String invalid :
                new String[] {"KIOSK202602300000001", "KIOSK202612240000000", "KIOSK202612241"})
            assertThrows(IllegalArgumentException.class, () -> CardIdCodec.chipId(invalid));
    }

    @Test
    void kosIdsHaveStableDistinctEightByteRepresentations() {
        assertEquals("4B53261211000001", CardIdCodec.chipId("KOS2612110000001"));
        assertNotEquals(
                CardIdCodec.chipId("KOS2612110000001"), CardIdCodec.chipId("KOS2612110000002"));
        assertNotEquals(
                CardIdCodec.chipId("KOS2612110000001"), CardIdCodec.chipId("KOS2612120000001"));
        assertEquals(16, CardIdCodec.chipId("KOS2612119999999").length());
        assertEquals("88939417E02744E3", CardIdCodec.chipId("88939417E02744E3"));
    }

    @Test
    void malformedOrUnissuedIdsAreRejected() {
        for (String value :
                new String[] {
                    "KOS2612310000000",
                    "KOS2602300000001",
                    "KOS2612111",
                    "0000000000000000",
                    "KOS26121110000000"
                }) assertThrows(IllegalArgumentException.class, () -> CardIdCodec.chipId(value));
    }
}
