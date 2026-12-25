package locker;

import static org.junit.jupiter.api.Assertions.*;

import com.licel.jcardsim.base.Simulator;

import javacard.framework.AID;

import org.junit.jupiter.api.*;

import java.lang.reflect.Field;
import java.math.BigInteger;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.*;
import java.util.*;

import javax.smartcardio.*;

class CardProtocolTest {
    @Test
    void phoneAcceptsOnlyTenAsciiDigits() {
        for (String phone : new String[] {"", "0912345678", "0123456789"}) {
            byte[] value = bytes(phone);
            assertDoesNotThrow(
                    () ->
                            CardProtocol.validateContact(
                                    (byte) 5, value, (short) 0, (short) value.length));
        }
        for (String phone :
                new String[] {
                    "123456789", "01234567890", "123456789012", "+84912345678", "09123a5678"
                }) {
            byte[] value = bytes(phone);
            var failure =
                    assertThrows(
                            javacard.framework.ISOException.class,
                            () ->
                                    CardProtocol.validateContact(
                                            (byte) 5, value, (short) 0, (short) value.length));
            assertEquals((short) 0x6A80, failure.getReason());
        }
    }

    static class Runtime extends com.licel.jcardsim.base.SimulatorRuntime {
        LockerCardApplet instance(AID id) {
            return (LockerCardApplet) getApplet(id);
        }
    }

    Runtime runtime;
    Simulator sim;
    AID aid;
    LockerCardApplet applet;
    final byte[] id = "KIOSK202612240000001".getBytes(StandardCharsets.US_ASCII),
            key = HexFormat.of().parseHex("00112233445566778899AABBCCDDEEFF");

    ResponseAPDU send(int ins, int p1, int p2, byte[] data) {
        CommandAPDU cmd =
                data == null
                        ? new CommandAPDU(0x80, ins, p1, p2, 256)
                        : (ins == 14
                                ? new CommandAPDU(0x80, ins, p1, p2, data, 256)
                                : new CommandAPDU(0x80, ins, p1, p2, data));
        return new ResponseAPDU(sim.transmitCommand(cmd.getBytes()));
    }

    byte[] ok(int ins, int p1, int p2, byte[] data) {
        var r = send(ins, p1, p2, data);
        assertEquals(0x9000, r.getSW(), String.format("INS %02x P1 %02x", ins, p1));
        return r.getData();
    }

    byte[] bytes(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }

    @BeforeEach
    void setup() throws Exception {
        runtime = new Runtime();
        sim = new Simulator(runtime);
        aid = new AID(HexFormat.of().parseHex("1122334455667788"), (short) 0, (byte) 8);
        sim.installApplet(
                aid,
                LockerCardApplet.class,
                new byte[] {8, 0x11, 0x22, 0x33, 0x44, 0x55, 0x66, 0x77, (byte) 0x88},
                (short) 0,
                (byte) 9);
        assertTrue(sim.selectApplet(aid));
        applet = runtime.instance(aid);
        assertEquals(5, ok(13, 0, 0, null)[0]);
        ok(8, 0, 0, id);
        ok(8, 1, 0, bytes("U000000000000001"));
        ok(8, 2, 0, bytes("Nguyen Van A"));
        ok(8, 3, 0, bytes("2000-01-01"));
        ok(8, 4, 0, bytes("Hue"));
        ok(8, 253, 0, key);
        ok(8, 254, 0, bytes("123456"));
        ok(8, 255, 0, null);
        ok(1, 0, 0, bytes("1234561234"));
        verify("1234");
    }

    void verify(String pin) {
        ok(2, 0, 0, bytes(pin));
    }

    void photo(byte[] image) throws Exception {
        ok(18, 255, 0, ByteBuffer.allocate(2).putShort((short) image.length).array());
        for (int offset = 0; offset < image.length; offset += 128)
            ok(
                    18,
                    offset >> 8,
                    offset & 255,
                    Arrays.copyOfRange(image, offset, Math.min(offset + 128, image.length)));
        ok(18, 255, 1, MessageDigest.getInstance("SHA-256").digest(image));
    }

    byte[] readPhoto() {
        var out = new java.io.ByteArrayOutputStream();
        for (int o = 0; o < 4096; o += 128) {
            byte[] b = ok(19, o >> 8, o & 255, null);
            out.writeBytes(b);
            if (b.length < 128) break;
        }
        return out.toByteArray();
    }

    Object field(Object object, String name) throws Exception {
        Field f;
        try {
            f = object.getClass().getDeclaredField(name);
        } catch (NoSuchFieldException missing) {
            return field(field(object, "data"), name);
        }
        f.setAccessible(true);
        return f.get(object);
    }

    @Test
    void hmacMatchesRfc4231AndPinEnvelopeMatchesJcePbkdf2() throws Exception {
        Object vault = field(applet, "vault");
        CardHmac hmac = (CardHmac) field(vault, "prf");
        byte[] key = new byte[20], out = new byte[32];
        Arrays.fill(key, (byte) 0x0b);
        hmac.setKey(key, (short) 0, (short) 20);
        hmac.sign(bytes("Hi There"), (short) 0, (short) 8, out, (short) 0);
        assertEquals(
                "b0344c61d8db38535ca8afceaf0bf12b881dc200c9833da726e9376c2e32cff7",
                HexFormat.of().formatHex(out));
        byte[] salt = (byte[]) field(vault, "salt");
        byte[] kek =
                javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                        .generateSecret(
                                new javax.crypto.spec.PBEKeySpec(
                                        "1234".toCharArray(), salt, 2048, 128))
                        .getEncoded();
        var cipher = javax.crypto.Cipher.getInstance("AES/CBC/NoPadding");
        cipher.init(
                javax.crypto.Cipher.DECRYPT_MODE,
                new javax.crypto.spec.SecretKeySpec(kek, "AES"),
                new javax.crypto.spec.IvParameterSpec(new byte[16]));
        byte[] dek = cipher.doFinal((byte[]) field(vault, "pinWrap"));
        var digest = MessageDigest.getInstance("SHA-256");
        digest.update(dek);
        byte[] expected = Arrays.copyOf(digest.digest(new byte[] {0x45}), 16),
                actual = new byte[16];
        ((javacard.security.AESKey) field(vault, "enc")).getKey(actual, (short) 0);
        assertArrayEquals(expected, actual);
    }

    @Test
    void aesRecordsAreEncryptedAuthenticatedAndUseFreshIv() throws Exception {
        assertEquals("Nguyen Van A", new String(ok(17, 2, 0, null), StandardCharsets.UTF_8));
        byte[] store = (byte[]) field(applet, "profileStore");
        assertFalse(new String(store, StandardCharsets.ISO_8859_1).contains("Nguyen Van A"));
        byte[] before = store.clone();
        byte[] payload = bytes("Hue");
        ok(16, 4, 0, payload);
        ok(16, 4, 0, payload);
        assertFalse(Arrays.equals(before, store));
        int active = ((Byte) field(applet, "profileBank")) * 320;
        store[active + 20] ^= 1;
        assertEquals(0x6984, send(17, 2, 0, null).getSW());
    }

    @Test
    void photo4096BytesSurvivesPinChangeResetAndReselect() throws Exception {
        byte[] image = new byte[4096];
        new SecureRandom().nextBytes(image);
        photo(image);
        assertArrayEquals(image, readPhoto());
        byte[] stored = (byte[]) field(applet, "photo");
        assertFalse(Arrays.equals(Arrays.copyOf(stored, image.length), image));
        ok(3, 0, 0, bytes("\u00041234567890"));
        ok(5, 0, 0, null);
        assertEquals(0x6982, send(19, 0, 0, null).getSW());
        verify("567890");
        assertArrayEquals(image, readPhoto());
        ok(10, 0, 0, key);
        ok(11, 1, 0, bytes("654321"));
        ok(1, 0, 0, bytes("6543219988"));
        sim.reset();
        assertTrue(sim.selectApplet(aid));
        verify("9988");
        assertArrayEquals(image, readPhoto());
        assertEquals("Nguyen Van A", new String(ok(17, 2, 0, null), StandardCharsets.UTF_8));
    }

    @Test
    void incompleteAndWrongHashPhotoNeverReplaceActiveImage() throws Exception {
        byte[] old = bytes("old photo content");
        photo(old);
        ok(18, 255, 0, new byte[] {0, (byte) 132});
        ok(18, 0, 0, new byte[128]);
        assertEquals(0x6985, send(18, 255, 1, new byte[32]).getSW());
        assertArrayEquals(old, readPhoto());
        ok(18, 255, 0, new byte[] {0, 1});
        ok(18, 0, 0, new byte[] {42});
        assertEquals(0x6a80, send(18, 255, 1, new byte[32]).getSW());
        assertArrayEquals(old, readPhoto());
        ok(18, 255, 0, new byte[] {0, 1});
        ok(5, 0, 0, null);
        verify("1234");
        assertEquals(0x6a80, send(18, 0, 0, new byte[] {42}).getSW());
    }

    @Test
    void rsaProofMatchesSha256withRsaAndBindsNonceAmountRevision() throws Exception {
        byte[] mod = ok(12, 0, 0, null), exp = ok(12, 1, 0, null), revision = ok(7, 0, 0, null);
        PublicKey pub =
                KeyFactory.getInstance("RSA")
                        .generatePublic(
                                new RSAPublicKeySpec(
                                        new BigInteger(1, mod), new BigInteger(1, exp)));
        byte[] request = new byte[37];
        request[0] = 0x20;
        request[4] = 50;
        new SecureRandom().nextBytes(request);
        request[0] = 0x20;
        Arrays.fill(request, 1, 5, (byte) 0);
        request[4] = 50;
        byte[] proof = ok(14, 0, 0, request),
                message =
                        ByteBuffer.allocate(45 + id.length)
                                .put(new byte[] {0x53, 0x4c, 0x35, 0})
                                .put(id)
                                .put(revision)
                                .put(request)
                                .array();
        Signature verifier = Signature.getInstance("SHA256withRSA");
        verifier.initVerify(pub);
        verifier.update(message);
        assertTrue(verifier.verify(proof));
        message[52] ^= 1;
        verifier.update(message);
        assertFalse(verifier.verify(proof));
        assertEquals(0x6982, send(32, 0, 0, new byte[] {0, 0, 0, 51}).getSW());
        ok(14, 0, 0, request);
        ok(32, 0, 0, new byte[] {0, 0, 0, 50});
        assertArrayEquals(new byte[] {0, 0, 0, 50}, ok(34, 0, 0, null));
        assertEquals(0x6982, send(32, 0, 0, new byte[] {0, 0, 0, 50}).getSW());
    }

    @Test
    void wrongPinBlocksAndSamePinChangeIsRejected() {
        assertEquals(0x6a80, send(3, 0, 0, bytes("\u000412341234")).getSW());
        for (int i = 0; i < 3; i++)
            assertEquals(i == 2 ? 0x6983 : 0x63c2 - i, send(2, 0, 0, bytes("0000")).getSW());
        assertEquals(0x6983, send(2, 0, 0, bytes("1234")).getSW());
    }

    @Test
    void manualRsaFallbackAlsoVerifiesWithStandardSha256withRsa() throws Exception {
        Object identity = field(applet, "identity");
        Field nativeField = identity.getClass().getDeclaredField("nativeSignature");
        nativeField.setAccessible(true);
        nativeField.set(identity, null);
        Field cipherField = identity.getClass().getDeclaredField("rsa");
        cipherField.setAccessible(true);
        cipherField.set(
                identity,
                javacardx.crypto.Cipher.getInstance(javacardx.crypto.Cipher.ALG_RSA_NOPAD, false));
        byte[] modulus = ok(12, 0, 0, null),
                exponent = ok(12, 1, 0, null),
                revision = ok(7, 0, 0, null),
                request = new byte[37];
        new SecureRandom().nextBytes(request);
        Arrays.fill(request, 0, 5, (byte) 0);
        byte[] proof = ok(14, 0, 0, request);
        var key =
                KeyFactory.getInstance("RSA")
                        .generatePublic(
                                new RSAPublicKeySpec(
                                        new BigInteger(1, modulus), new BigInteger(1, exponent)));
        var verifier = Signature.getInstance("SHA256withRSA");
        verifier.initVerify(key);
        verifier.update(
                ByteBuffer.allocate(45 + id.length)
                        .put(new byte[] {0x53, 0x4c, 0x35, 0})
                        .put(id)
                        .put(revision)
                        .put(request)
                        .array());
        assertTrue(verifier.verify(proof));
    }

    void authorizeMoney(int operation, long amount) {
        byte[] request = new byte[37];
        new SecureRandom().nextBytes(request);
        request[0] = (byte) operation;
        System.arraycopy(ByteBuffer.allocate(4).putInt((int) amount).array(), 0, request, 1, 4);
        ok(14, 0, 0, request);
    }

    long balance() {
        return Integer.toUnsignedLong(ByteBuffer.wrap(ok(34, 0, 0, null)).getInt());
    }

    @Test
    void fullIssuerIdIsStoredOnChipAndLockedAfterIssuance() {
        assertArrayEquals(bytes("KIOSK202612240000001"), ok(6, 0, 0, null));
        assertEquals(0x6982, send(8, 0, 0, bytes("KIOSK202612240000002")).getSW());
        assertEquals(0x6982, send(16, 2, 0, bytes("Other name")).getSW());
        assertArrayEquals(id, ok(6, 0, 0, null));
    }

    @Test
    void samePinChangeClosesSessionAndAllowsExplicitReverification() {
        assertEquals(0x6a80, send(3, 0, 0, bytes("\u000412341234")).getSW());
        assertEquals(0, ok(4, 0, 0, null)[2]);
        assertEquals(0x6982, send(17, 2, 0, null).getSW());
        assertEquals(0x6982, send(34, 0, 0, null).getSW());
        verify("1234");
        assertEquals("Nguyen Van A", new String(ok(17, 2, 0, null), StandardCharsets.UTF_8));
    }

    @Test
    void recoveryRequiresInitialPinChangeAndKeepsEncryptedBalanceAndProfile() {
        authorizeMoney(32, 1000);
        ok(32, 0, 0, ByteBuffer.allocate(4).putInt(1000).array());
        ok(10, 0, 0, key);
        ok(11, 1, 0, bytes("654321"));
        byte[] state = ok(4, 0, 0, null);
        assertEquals(1, state[1]);
        assertEquals(1, state[4]);
        assertEquals(0, state[2]);
        assertEquals(0x6985, send(2, 0, 0, bytes("654321")).getSW());
        assertEquals(0x6985, send(34, 0, 0, null).getSW());
        assertEquals(0x6a80, send(1, 0, 0, bytes("654321654321")).getSW());
        assertEquals(0x63c2, send(1, 0, 0, bytes("0000009988")).getSW());
        ok(1, 0, 0, bytes("6543219988"));
        assertEquals(0, ok(4, 0, 0, null)[4]);
        verify("9988");
        assertEquals(1000, balance());
        assertEquals("Nguyen Van A", new String(ok(17, 2, 0, null), StandardCharsets.UTF_8));
    }

    @Test
    void amountBoundariesNeverChangeBalanceOrRevisionOnFailure() {
        byte[] revision = ok(7, 0, 0, null);
        authorizeMoney(32, 0);
        assertEquals(0x6a80, send(32, 0, 0, new byte[4]).getSW());
        authorizeMoney(33, 1);
        assertEquals(0x6901, send(33, 0, 0, new byte[] {0, 0, 0, 1}).getSW());
        assertEquals(0, balance());
        assertArrayEquals(revision, ok(7, 0, 0, null));
        authorizeMoney(32, 0xffffffffL);
        ok(32, 0, 0, new byte[] {-1, -1, -1, -1});
        assertEquals(0xffffffffL, balance());
        revision = ok(7, 0, 0, null);
        verify("1234");
        authorizeMoney(32, 1);
        assertEquals(0x6a80, send(32, 0, 0, new byte[] {0, 0, 0, 1}).getSW());
        assertEquals(0xffffffffL, balance());
        assertArrayEquals(revision, ok(7, 0, 0, null));
        authorizeMoney(33, 0xffffffffL);
        ok(33, 0, 0, new byte[] {-1, -1, -1, -1});
        assertEquals(0, balance());
    }

    @Test
    void invalidContactCannotPartiallyUpdateOrAdvanceRevision() {
        byte[] revision = ok(7, 0, 0, null);
        byte[] invalidPhone = bytes("123");
        byte[] command =
                ByteBuffer.allocate(3 + invalidPhone.length)
                        .put((byte) 0)
                        .put((byte) invalidPhone.length)
                        .put((byte) 0)
                        .put(invalidPhone)
                        .array();
        assertEquals(0x6a80, send(22, 0, 0, command).getSW());
        assertEquals(0x6a80, send(16, 4, 0, new byte[] {(byte) 0xc0, (byte) 0x80}).getSW());
        assertArrayEquals(revision, ok(7, 0, 0, null));
        assertEquals("Hue", new String(ok(17, 4, 0, null), StandardCharsets.UTF_8));
    }

    @Test
    void lifecycleLockAndRevokeSurviveResetWithoutDiscardingData() {
        ok(10, 0, 0, key);
        ok(11, 2, 0, null);
        assertEquals(0x6985, send(2, 0, 0, bytes("1234")).getSW());
        sim.reset();
        assertTrue(sim.selectApplet(aid));
        assertEquals(3, ok(9, 0, 0, null)[0]);
        ok(10, 0, 0, key);
        ok(11, 3, 0, null);
        verify("1234");
        assertEquals("Nguyen Van A", new String(ok(17, 2, 0, null), StandardCharsets.UTF_8));
        ok(10, 0, 0, key);
        ok(11, 4, 0, null);
        assertEquals(0x6985, send(2, 0, 0, bytes("1234")).getSW());
        ok(10, 0, 0, key);
        ok(11, 5, 0, null);
        verify("1234");
        assertArrayEquals(id, ok(6, 0, 0, null));
    }
}
