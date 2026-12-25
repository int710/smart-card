package locker.features.card.application;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.licel.jcardsim.base.Simulator;

import javacard.framework.AID;

import locker.LockerCardApplet;
import locker.features.card.domain.CardException;
import locker.features.card.domain.CardIdCodec;

import org.junit.jupiter.api.*;

import java.awt.image.BufferedImage;
import java.util.*;

import javax.imageio.ImageIO;
import javax.smartcardio.*;

/**
 * Runs the real backend protocol against the real applet source, with only the PC/SC transport
 * replaced.
 */
class CardAppletIntegrationTest {
    SmartCardService service;
    CardArchiveService archive;
    Simulator simulator;
    Map<String, String> pinned;
    boolean tamper;
    List<Integer> commands;
    final String id = "KIOSK202612110000001", management = "00112233445566778899AABBCCDDEEFF";

    @BeforeEach
    void setup() throws Exception {
        simulator = new Simulator();
        var aid = new AID(HexFormat.of().parseHex("1122334455667788"), (short) 0, (byte) 8);
        simulator.installApplet(
                aid,
                LockerCardApplet.class,
                new byte[] {8, 0x11, 0x22, 0x33, 0x44, 0x55, 0x66, 0x77, (byte) 0x88},
                (short) 0,
                (byte) 9);
        pinned = new HashMap<>();
        commands = new ArrayList<>();
        archive = mock(CardArchiveService.class);
        when(archive.resolveCardId(anyString()))
                .thenAnswer(
                        call ->
                                CardIdCodec.chipId(id).equals(call.getArgument(0))
                                        ? id
                                        : call.getArgument(0));
        doAnswer(
                        call -> {
                            String key = call.getArgument(1);
                            if (pinned.containsKey(id)) assertEquals(pinned.get(id), key);
                            pinned.put(id, key);
                            return null;
                        })
                .when(archive)
                .registerRsaKey(anyString(), anyString(), eq(5));
        when(archive.pinnedRsaKey(anyString())).thenAnswer(call -> pinned.get(call.getArgument(0)));
        when(archive.beginOperation(
                        anyString(),
                        anyString(),
                        nullable(Long.class),
                        nullable(Long.class),
                        anyLong(),
                        nullable(String.class),
                        nullable(Long.class)))
                .thenReturn(UUID.randomUUID());
        var channel = mock(CardChannel.class);
        var card = mock(Card.class);
        var reader = mock(CardTerminal.class);
        when(reader.getName()).thenReturn("isolated jCardSim");
        when(reader.isCardPresent()).thenReturn(true);
        when(reader.connect(anyString())).thenReturn(card);
        when(card.getBasicChannel()).thenReturn(channel);
        when(channel.transmit(any(CommandAPDU.class)))
                .thenAnswer(
                        call -> {
                            CommandAPDU command = call.getArgument(0);
                            commands.add(command.getINS());
                            byte[] response = simulator.transmitCommand(command.getBytes());
                            if (tamper && command.getINS() == 14) response[0] ^= 1;
                            return new ResponseAPDU(response);
                        });
        service =
                new SmartCardService("1122334455667788", "", "*", "80", "", archive) {
                    @Override
                    protected List<CardTerminal> terminals() {
                        return List.of(reader);
                    }
                };
        service.provision(
                new CardContext(),
                id,
                Map.of(
                        "maND",
                        "U000000000000001",
                        "hoten",
                        "Test User",
                        "ngaysinh",
                        "2000-01-01",
                        "quequan",
                        "Hue",
                        "phone",
                        "0912345678",
                        "email",
                        "a@example.com"),
                "123456",
                management,
                null);
        service.connect(new CardContext(), null);
        service.createPin(new CardContext(), "1234", "123456");
    }

    static String jpeg() throws Exception {
        var out = new java.io.ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(128, 128, BufferedImage.TYPE_INT_RGB), "JPEG", out);
        return Base64.getEncoder().encodeToString(out.toByteArray());
    }

    @Test
    void paymentTopupWritesRealAppletAndPreservesPaymentReferenceInJournal() {
        clearInvocations(archive);
        var result =
                service.topupFromPayment(new CardContext(), 100000, "1234", "ZALOPAY:261223_demo");
        assertEquals(100000L, result.get("balance"));
        verify(archive)
                .beginOperation(
                        eq(id),
                        eq("TOPUP"),
                        eq(100000L),
                        eq(0L),
                        anyLong(),
                        eq("ZALOPAY:261223_demo"),
                        isNull());
        verify(archive).completeOperation(any(), eq(100000L), anyLong());
    }

    @Test
    void issueActivatePhotoContactsPinAndRsaWalletWorkTogether() throws Exception {
        String image = jpeg();
        var ctx = new CardContext();
        var result = service.updatePhoto(ctx, Map.of("pin", "1234", "anh", image));
        assertEquals(image, ((Map<?, ?>) result.get("profile")).get("anh"));
        assertTrue(
                ctx.log.stream()
                        .filter(l -> l.label().startsWith("Đọc ảnh"))
                        .allMatch(l -> l.rsp().contains("DỮ LIỆU CÁ NHÂN")));
        result =
                service.updateExtended(
                        new CardContext(),
                        Map.of(
                                "pin",
                                "1234",
                                "quequan",
                                "Da Nang",
                                "phone",
                                "0999888777",
                                "email",
                                "new@example.com"));
        assertEquals(image, ((Map<?, ?>) result.get("profile")).get("anh"));
        assertEquals("Da Nang", ((Map<?, ?>) result.get("profile")).get("quequan"));
        service.changePin(new CardContext(), "1234", "567890");
        assertEquals(1000L, service.topup(new CardContext(), 1000, "567890").get("balance"));
        assertEquals(750L, service.pay(new CardContext(), 250, "567890").get("balance"));
        service.disconnect();
        service.connect(new CardContext(), null);
        service.verifyPin(new CardContext(), "567890");
        assertEquals(
                image,
                ((Map<?, ?>) service.readProfile(new CardContext()).get("profile")).get("anh"));
        service.manageCard(new CardContext(), id, management, "reset-pin", "654321");
        service.connect(new CardContext(), null);
        service.createPin(new CardContext(), "9988", "654321");
        service.verifyPin(new CardContext(), "9988");
        assertEquals(
                image,
                ((Map<?, ?>) service.readProfile(new CardContext()).get("profile")).get("anh"));
        assertEquals(750L, service.balance(new CardContext()).get("balance"));
    }

    @Test
    void tamperedRsaProofPreventsMoneyCommand() {
        tamper = true;
        commands.clear();
        assertThrows(CardException.class, () -> service.topup(new CardContext(), 1000, "1234"));
        assertFalse(commands.contains(32));
    }

    @Test
    void invalidPhotoNeverSpendsPinAttemptOrWritesCard() {
        commands.clear();
        assertThrows(
                CardException.class,
                () ->
                        service.updatePhoto(
                                new CardContext(),
                                Map.of(
                                        "pin",
                                        "1234",
                                        "anh",
                                        Base64.getEncoder().encodeToString(new byte[4097]))));
        assertTrue(commands.isEmpty());
        assertThrows(
                CardException.class,
                () ->
                        service.updatePhoto(
                                new CardContext(), Map.of("pin", "1234", "anh", "/9j/2Q==")));
        assertTrue(commands.isEmpty());
    }

    @Test
    void pinnedCardIdentityIsVerifiedAtConnectionAndEveryMoneyOperation() {
        commands.clear();
        service.connect(new CardContext(), null);
        assertEquals(1, commands.stream().filter(ins -> ins == 14).count());
        verify(archive).registerRsaKey(eq(id), anyString(), eq(5));
        assertEquals(1000L, service.topup(new CardContext(), 1000, "1234").get("balance"));
        assertEquals(2, commands.stream().filter(ins -> ins == 14).count());
        assertEquals(500L, service.pay(new CardContext(), 500, "1234").get("balance"));
        assertEquals(3, commands.stream().filter(ins -> ins == 14).count());
    }

    @Test
    void reportedCardRestorationHandlesAnAdministrativelyLockedChip() {
        assertEquals(
                3,
                service.manageCard(new CardContext(), id, management, "lock", null)
                        .get("appletState"));
        assertEquals(
                2,
                service.manageCard(new CardContext(), id, management, "restore-unusable", null)
                        .get("appletState"));
        assertEquals(
                2,
                service.manageCard(new CardContext(), id, management, "restore-unusable", null)
                        .get("appletState"));
        service.connect(new CardContext(), null);
        service.verifyPin(new CardContext(), "1234");
        assertEquals(0L, service.balance(new CardContext()).get("balance"));
    }
}
