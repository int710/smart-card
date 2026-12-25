package locker.features.card.application;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import locker.features.card.domain.CardException;
import locker.features.card.domain.CardIdCodec;
import locker.features.card.infrastructure.crypto.CardCrypto;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.util.*;

import javax.smartcardio.*;

class SmartCardServiceTest {
    CardArchiveService archive;
    SmartCardService service;
    List<CommandAPDU> commands;
    byte[] id;
    Map<Integer, byte[]> extended;
    int revision, lifecycle, resume, protocolVersion, pinTries;
    static final String KEY = "00112233445566778899AABBCCDDEEFF";
    java.security.KeyPair rsa;
    boolean locked, created, rejectPin, rejectActivation;

    @BeforeEach
    void setup() throws Exception {
        archive = mock(CardArchiveService.class);
        extended = new HashMap<>();
        commands = new ArrayList<>();
        id = new byte[8];
        revision = 0;
        lifecycle = 0;
        resume = 1;
        protocolVersion = 4;
        locked = false;
        created = false;
        rejectPin = false;
        rejectActivation = false;
        pinTries = 3;
        var generator = java.security.KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        rsa = generator.generateKeyPair();
        when(archive.pinnedRsaKey(anyString()))
                .thenReturn(Base64.getEncoder().encodeToString(rsa.getPublic().getEncoded()));
        CardTerminal terminal = mock(CardTerminal.class);
        Card physical = mock(Card.class);
        CardChannel channel = mock(CardChannel.class);
        when(terminal.getName()).thenReturn("Test PCSC");
        when(terminal.isCardPresent()).thenReturn(true);
        when(terminal.connect(anyString())).thenReturn(physical);
        when(physical.getBasicChannel()).thenReturn(channel);
        when(channel.transmit(any(CommandAPDU.class)))
                .thenAnswer(
                        call -> {
                            CommandAPDU cmd = call.getArgument(0);
                            commands.add(cmd);
                            byte[] data = new byte[0];
                            if (cmd.getINS() == 2 && rejectPin) {
                                if (pinTries == 0)
                                    return new ResponseAPDU(new byte[] {0x69, (byte) 0x83});
                                pinTries--;
                                return new ResponseAPDU(
                                        new byte[] {0x63, (byte) (0xC0 + pinTries)});
                            }
                            if (cmd.getINS() == 1 && rejectActivation)
                                return new ResponseAPDU(new byte[] {0x63, (byte) 0xC0});
                            switch (cmd.getINS()) {
                                case 12:
                                    var pub =
                                            (java.security.interfaces.RSAPublicKey) rsa.getPublic();
                                    data =
                                            (cmd.getP1() == 0
                                                            ? pub.getModulus()
                                                            : pub.getPublicExponent())
                                                    .toByteArray();
                                    if (data.length == 257) data = Arrays.copyOfRange(data, 1, 257);
                                    break;
                                case 14:
                                    var signer =
                                            java.security.Signature.getInstance("SHA256withRSA");
                                    signer.initSign(rsa.getPrivate());
                                    signer.update(
                                            CardCrypto.message(
                                                    id,
                                                    Integer.toUnsignedLong(revision),
                                                    cmd.getData()));
                                    data = signer.sign();
                                    break;
                                case 13:
                                    if (protocolVersion == 0)
                                        return new ResponseAPDU(new byte[] {0x6d, 0});
                                    data = new byte[] {(byte) protocolVersion, 0};
                                    break;
                                case 11:
                                    if (cmd.getP1() == 1) {
                                        created = false;
                                        lifecycle = 1;
                                        resume = 1;
                                        pinTries = 3;
                                    }
                                    if (cmd.getP1() == 2) {
                                        resume = lifecycle;
                                        lifecycle = 3;
                                    }
                                    if (cmd.getP1() == 3 || cmd.getP1() == 5) lifecycle = resume;
                                    if (cmd.getP1() == 4) {
                                        if (lifecycle == 1 || lifecycle == 2) resume = lifecycle;
                                        lifecycle = 4;
                                    }
                                    revision++;
                                    break;
                                case 0x14:
                                    byte[] input = cmd.getData();
                                    extended.put(
                                            cmd.getP1(),
                                            input.length == 1 && input[0] == 0
                                                    ? new byte[0]
                                                    : input);
                                    revision++;
                                    break;
                                case 0x16:
                                    byte[] contact = cmd.getData();
                                    int offset = 3;
                                    for (int field : new int[] {4, 5, 6}) {
                                        int length = contact[field - 4] & 255;
                                        extended.put(
                                                field,
                                                Arrays.copyOfRange(
                                                        contact, offset, offset + length));
                                        offset += length;
                                    }
                                    revision++;
                                    break;
                                case 0x11:
                                    if (cmd.getP1() == 4)
                                        data = extended.getOrDefault(4, new byte[0]);
                                    break;
                                case 0x15:
                                    data = extended.getOrDefault(cmd.getP1(), new byte[0]);
                                    break;
                                case 6:
                                    data = id.clone();
                                    break;
                                case 7:
                                    data = ByteBuffer.allocate(4).putInt(revision).array();
                                    break;
                                case 9:
                                    data = new byte[] {(byte) lifecycle, (byte) (locked ? 1 : 0)};
                                    break;
                                case 4:
                                    data =
                                            new byte[] {
                                                (byte) pinTries, (byte) (created ? 1 : 0), 0, 0
                                            };
                                    break;
                                case 8:
                                    if (cmd.getP1() == 0) id = cmd.getData();
                                    if (cmd.getP1() == 255) {
                                        lifecycle = 1;
                                        locked = true;
                                    }
                                    revision++;
                                    break;
                                case 1:
                                    created = true;
                                    lifecycle = 2;
                                    revision++;
                                    break;
                            }
                            byte[] response = Arrays.copyOf(data, data.length + 2);
                            response[data.length] = (byte) 0x90;
                            return new ResponseAPDU(response);
                        });
        service =
                new SmartCardService("1122334455667788", "", "*", "80", "", archive) {
                    @Override
                    protected List<CardTerminal> terminals() {
                        return List.of(terminal);
                    }
                };
        when(archive.beginOperation(
                        anyString(),
                        anyString(),
                        nullable(Long.class),
                        nullable(Long.class),
                        anyLong(),
                        nullable(String.class),
                        nullable(Long.class)))
                .thenReturn(UUID.randomUUID());
    }

    private Map<String, String> profile() {
        return Map.of(
                "maND",
                "U123456789012345",
                "hoten",
                "Test User",
                "ngaysinh",
                "2000-01-01",
                "quequan",
                "Hanoi");
    }

    @Test
    void issuanceActuallyWritesTheSameEightByteIdAndProfileBeforeLockingApplet() {
        long rev =
                service.provision(
                        new CardContext(), "1234567890ABCDEF", profile(), "123456", KEY, null);
        assertEquals("1234567890ABCDEF", HexFormat.of().withUpperCase().formatHex(id));
        assertEquals(8, rev);
        assertTrue(locked);
        assertEquals(1, lifecycle);
        assertFalse(created);
        var writes = commands.stream().filter(c -> c.getINS() == 8).toList();
        assertEquals(
                List.of(0, 1, 2, 3, 4, 253, 254, 255),
                writes.stream().map(CommandAPDU::getP1).toList());
        assertArrayEquals(
                "123456".getBytes(java.nio.charset.StandardCharsets.US_ASCII),
                writes.get(6).getData());
        verify(archive, never()).seen(anyString(), anyLong());
    }

    @Test
    void retryAfterFinalCardWriteDoesNotOverwriteOrChangeTheIssuedId() {
        id = HexFormat.of().parseHex("1234567890ABCDEF");
        locked = true;
        lifecycle = 1;
        revision = 7;
        assertEquals(
                7,
                service.provision(
                        new CardContext(), "1234567890ABCDEF", profile(), "123456", KEY, null));
        assertTrue(commands.stream().noneMatch(c -> c.getINS() == 8));
    }

    @Test
    void wrongPhysicalCardIsRejectedBeforeAnyWrite() {
        id = HexFormat.of().parseHex("2234567890ABCDEF");
        assertThrows(
                CardException.class,
                () ->
                        service.provision(
                                new CardContext(),
                                "1234567890ABCDEF",
                                profile(),
                                "123456",
                                KEY,
                                null));
        assertTrue(commands.stream().noneMatch(c -> c.getINS() == 8));
    }

    @Test
    void sameNewPinIsRejectedBeforeCardIoOrJournalMutation() {
        assertThrows(
                CardException.class,
                () -> service.changePin(new CardContext(), "123456", "123456"));
        assertTrue(commands.isEmpty());
        verifyNoInteractions(archive);
    }

    @Test
    void activationSendsOtpAndPinToAppletAndRedactsBothFromLogs() {
        id = HexFormat.of().parseHex("1234567890ABCDEF");
        locked = true;
        lifecycle = 1;
        service.connect(new CardContext(), null);
        CardContext ctx = new CardContext();
        service.createPin(ctx, "567890", "123456");
        var create = commands.stream().filter(c -> c.getINS() == 1).findFirst().orElseThrow();
        assertEquals(
                "123456567890",
                new String(create.getData(), java.nio.charset.StandardCharsets.US_ASCII));
        assertTrue(created);
        verify(archive).activated("1234567890ABCDEF");
        assertTrue(
                ctx.log.stream()
                        .noneMatch(
                                log ->
                                        log.cmd().contains("31 32 33")
                                                || log.cmd().contains("35 36 37")));
    }

    @Test
    void malformedActivationCodeCannotMutateApplet() {
        assertThrows(CardException.class, () -> service.createPin(new CardContext(), "123456", ""));
        assertTrue(commands.isEmpty());
        verifyNoInteractions(archive);
    }

    @Test
    void outdatedAppletIsRejectedBeforeAnyPersonalizationWrite() {
        protocolVersion = 0;
        var error =
                assertThrows(
                        CardException.class,
                        () ->
                                service.provision(
                                        new CardContext(),
                                        "1234567890ABCDEF",
                                        profile(),
                                        "123456",
                                        KEY,
                                        null));
        assertTrue(error.getMessage().contains("JCIDE"));
        assertTrue(commands.stream().noneMatch(c -> c.getINS() == 8));
    }

    @Test
    void managementResetWritesNewActivationCodeWithoutAnyBalanceCommand() {
        id = HexFormat.of().parseHex("1234567890ABCDEF");
        locked = true;
        created = true;
        lifecycle = 2;
        var ctx = new CardContext();
        var result = service.manageCard(ctx, "1234567890ABCDEF", KEY, "reset-pin", "654321");
        assertEquals(1, result.get("appletState"));
        assertFalse(created);
        var reset = commands.stream().filter(c -> c.getINS() == 11).findFirst().orElseThrow();
        assertEquals(1, reset.getP1());
        assertEquals(
                "654321", new String(reset.getData(), java.nio.charset.StandardCharsets.US_ASCII));
        assertTrue(commands.stream().noneMatch(c -> c.getINS() == 0x20 || c.getINS() == 0x21));
        assertTrue(
                ctx.log.stream()
                        .noneMatch(
                                log ->
                                        log.cmd().contains("00 11 22 33")
                                                || log.cmd().contains("36 35 34 33")));
    }

    @Test
    void adminManagementCannotActOnAnotherPhysicalCard() {
        id = HexFormat.of().parseHex("2234567890ABCDEF");
        assertThrows(
                CardException.class,
                () ->
                        service.manageCard(
                                new CardContext(), "1234567890ABCDEF", KEY, "reset-pin", "654321"));
        assertTrue(commands.stream().noneMatch(c -> c.getINS() == 10 || c.getINS() == 11));
    }

    @Test
    void lockUnlockAndRevokeRestoreUseOnCardCommands() {
        id = HexFormat.of().parseHex("1234567890ABCDEF");
        locked = true;
        created = true;
        lifecycle = 2;
        assertEquals(
                3,
                service.manageCard(new CardContext(), "1234567890ABCDEF", KEY, "lock", null)
                        .get("appletState"));
        assertEquals(
                2,
                service.manageCard(new CardContext(), "1234567890ABCDEF", KEY, "unlock", null)
                        .get("appletState"));
        assertEquals(
                4,
                service.manageCard(new CardContext(), "1234567890ABCDEF", KEY, "revoke", null)
                        .get("appletState"));
        assertEquals(
                2,
                service.manageCard(new CardContext(), "1234567890ABCDEF", KEY, "restore", null)
                        .get("appletState"));
    }

    @Test
    void diagnosticCanExplainUnissuedLegacyAppletWithoutApprovingIt() {
        when(archive.getCard(anyString())).thenThrow(new IllegalArgumentException("No card"));
        protocolVersion = 0;
        var result = service.diagnose(new CardContext(), null);
        assertEquals(0, result.get("protocolVersion"));
        assertEquals(0, result.get("appletState"));
        assertFalse(service.isConnected());
        verify(archive, never()).seen(anyString(), anyLong());
    }

    @Test
    void kosIdIsWrittenAsEightBytesAndResolvesBackOnReconnect() {
        String kos = "KOS2612110000001", raw = CardIdCodec.chipId(kos);
        when(archive.resolveCardId(anyString()))
                .thenAnswer(
                        call -> {
                            String value = call.getArgument(0);
                            return raw.equals(value) ? kos : value;
                        });
        service.provision(new CardContext(), kos, profile(), "123456", KEY, null);
        assertEquals(raw, HexFormat.of().withUpperCase().formatHex(id));
        var connection = service.connect(new CardContext(), null);
        assertEquals(kos, ((Map<?, ?>) connection.get("card")).get("id"));
        assertEquals(kos, service.ensureCard(new CardContext()));
    }

    @Test
    void extendedProfileIsWrittenThenReadFromAppletAndPinSessionIsClosed() {
        id = HexFormat.of().parseHex("1234567890ABCDEF");
        locked = true;
        created = true;
        lifecycle = 2;
        service.connect(new CardContext(), null);
        commands.clear();
        var result =
                service.updateExtended(
                        new CardContext(),
                        Map.of(
                                "pin",
                                "567890",
                                "phone",
                                " 0912345678 ",
                                "email",
                                "user@example.com",
                                "quequan",
                                "Hanoi"));
        var actual = (Map<?, ?>) result.get("profile");
        assertEquals("0912345678", actual.get("phone"));
        verify(archive)
                .extended(
                        eq("1234567890ABCDEF"),
                        argThat(value -> "0912345678".equals(value.get("phone"))));
        assertEquals("Hanoi", actual.get("quequan"));
        assertEquals(1, commands.stream().filter(c -> c.getINS() == 0x16).count());
        assertEquals(
                0, commands.stream().filter(c -> c.getINS() == 0x14 || c.getINS() == 0x10).count());
        assertEquals(2, commands.stream().filter(c -> c.getINS() == 0x15).count());
        assertTrue(
                commands.stream().map(CommandAPDU::getINS).toList().lastIndexOf(5)
                        > commands.stream().map(CommandAPDU::getINS).toList().lastIndexOf(0x15));
    }

    @Test
    void contactLimitsRejectBeforePinVerificationOrWrites() {
        assertThrows(
                CardException.class,
                () ->
                        service.updateExtended(
                                new CardContext(),
                                Map.of(
                                        "pin",
                                        "567890",
                                        "phone",
                                        "1".repeat(33),
                                        "email",
                                        "",
                                        "quequan",
                                        "")));
        assertTrue(commands.isEmpty());
        verifyNoInteractions(archive);
    }

    @Test
    void profileSyncIncludesExtendedFieldsStoredOnCard() {
        id = HexFormat.of().parseHex("1234567890ABCDEF");
        locked = true;
        created = true;
        lifecycle = 2;
        extended.put(5, "0912345678".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        service.connect(new CardContext(), null);
        var profile = (Map<?, ?>) service.readProfile(new CardContext()).get("profile");
        assertEquals("0912345678", profile.get("phone"));
        verify(archive)
                .extended(
                        eq("1234567890ABCDEF"),
                        argThat(value -> "0912345678".equals(value.get("phone"))));
    }

    @Test
    void removedFieldsAndCoreIdentityCannotBeWrittenThroughEitherProfileRoute() {
        for (String field :
                List.of("maND", "hoten", "ngaysinh", "anh", "tempAddress", "emergencyContact")) {
            var payload =
                    new HashMap<String, Object>(
                            Map.of(
                                    "pin",
                                    "567890",
                                    "phone",
                                    "0912345678",
                                    "email",
                                    "",
                                    "quequan",
                                    "Hue"));
            payload.put(field, "Changed");
            assertThrows(
                    CardException.class, () -> service.writeProfile(new CardContext(), payload));
        }
        assertTrue(commands.isEmpty());
        verifyNoInteractions(archive);
    }

    @Test
    void oldFirmwareCannotPartiallyWriteNewContactPolicy() {
        id = HexFormat.of().parseHex("1234567890ABCDEF");
        locked = true;
        created = true;
        lifecycle = 2;
        protocolVersion = 2;
        service.connect(new CardContext(), null);
        commands.clear();
        assertThrows(
                CardException.class,
                () ->
                        service.updateExtended(
                                new CardContext(),
                                Map.of(
                                        "pin",
                                        "567890",
                                        "phone",
                                        "0912345678",
                                        "email",
                                        "",
                                        "quequan",
                                        "Hue")));
        assertTrue(
                commands.stream().noneMatch(c -> Set.of(2, 0x10, 0x14, 0x16).contains(c.getINS())));
    }

    @Test
    void missingPhysicalCardCannotUpdateContactArchive() {
        assertThrows(
                CardException.class,
                () ->
                        service.updateExtended(
                                new CardContext(),
                                Map.of(
                                        "pin",
                                        "567890",
                                        "phone",
                                        "0912345678",
                                        "email",
                                        "",
                                        "quequan",
                                        "Hue")));
        assertTrue(commands.isEmpty());
        verifyNoInteractions(archive);
    }

    @Test
    void malformedEmailAndUtf8HometownCannotReachCard() {
        for (var body :
                List.of(
                        Map.of(
                                "pin",
                                "567890",
                                "phone",
                                "0912345678",
                                "email",
                                "invalid",
                                "quequan",
                                "Hue"),
                        Map.of(
                                "pin",
                                "567890",
                                "phone",
                                "0912345678",
                                "email",
                                "",
                                "quequan",
                                "ế".repeat(22))))
            assertThrows(
                    CardException.class,
                    () ->
                            service.updateExtended(
                                    new CardContext(), new HashMap<String, Object>(body)));
        assertTrue(commands.isEmpty());
        verifyNoInteractions(archive);
    }

    @Test
    void wrongPinCannotWriteAnyContactFieldOrUpdateSqlProfile() {
        id = HexFormat.of().parseHex("1234567890ABCDEF");
        locked = true;
        created = true;
        lifecycle = 2;
        service.connect(new CardContext(), null);
        commands.clear();
        clearInvocations(archive);
        rejectPin = true;
        assertThrows(
                CardException.class,
                () ->
                        service.updateExtended(
                                new CardContext(),
                                Map.of(
                                        "pin",
                                        "000000",
                                        "phone",
                                        "0912345678",
                                        "email",
                                        "",
                                        "quequan",
                                        "Hue")));
        assertTrue(commands.stream().anyMatch(c -> c.getINS() == 2));
        assertTrue(commands.stream().noneMatch(c -> Set.of(0x10, 0x14, 0x16).contains(c.getINS())));
        verify(archive, never()).syncProfile(anyString(), anyMap(), anyLong());
        verify(archive, never()).extended(anyString(), anyMap());
        verify(archive, never())
                .beginOperation(
                        anyString(),
                        anyString(),
                        nullable(Long.class),
                        nullable(Long.class),
                        anyLong(),
                        nullable(String.class),
                        nullable(Long.class));
    }

    @Test
    void pinBlockIsReadAfterFailedPinAndAdministrativeUnlockDoesNotResetIt() {
        id = HexFormat.of().parseHex("1234567890ABCDEF");
        locked = true;
        created = true;
        lifecycle = 2;
        service.connect(new CardContext(), null);
        clearInvocations(archive);
        rejectPin = true;
        for (int i = 0; i < 3; i++)
            assertThrows(CardException.class, () -> service.verifyPin(new CardContext(), "000000"));
        verify(archive).observePinState("1234567890ABCDEF", 0, true);
        service.manageCard(new CardContext(), "1234567890ABCDEF", KEY, "lock", null);
        var unlocked =
                service.manageCard(new CardContext(), "1234567890ABCDEF", KEY, "unlock", null);
        assertEquals(0, ((Map<?, ?>) unlocked.get("pin")).get("tries"));
        var reset =
                service.manageCard(
                        new CardContext(), "1234567890ABCDEF", KEY, "reset-pin", "123456");
        assertEquals(3, ((Map<?, ?>) reset.get("pin")).get("tries"));
        assertEquals(false, ((Map<?, ?>) reset.get("pin")).get("created"));
        verify(archive, atLeastOnce()).observePinState("1234567890ABCDEF", 3, false);
    }

    @Test
    void activationRetryCounterCannotBeMistakenForPinBlock() {
        id = HexFormat.of().parseHex("1234567890ABCDEF");
        locked = true;
        created = false;
        lifecycle = 1;
        service.connect(new CardContext(), null);
        clearInvocations(archive);
        rejectActivation = true;
        assertThrows(
                CardException.class,
                () -> service.createPin(new CardContext(), "567890", "000000"));
        verify(archive).observePinState("1234567890ABCDEF", 3, false);
        verify(archive, never()).observePinState(anyString(), eq(0), anyBoolean());
    }
}
