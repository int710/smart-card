package locker.features.card.application;

import static locker.features.card.application.CardSupport.*;

import locker.features.card.application.CardContext.ApduLog;
import locker.features.card.domain.CardException;
import locker.features.card.domain.CardIdCodec;

import org.springframework.dao.DataAccessException;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.smartcardio.Card;
import javax.smartcardio.CardChannel;
import javax.smartcardio.CardTerminal;
import javax.smartcardio.CommandAPDU;
import javax.smartcardio.ResponseAPDU;

/** Chỉ được gọi khi facade đang giữ khóa phiên PC/SC. */
final class CardSession {
    private final String aidHex;
    private final String readerHint;
    private final String protocol;
    private final int cla;
    final CardArchiveService archive;
    final PinSessionLease pinLease = new PinSessionLease();
    private Card card;
    private CardChannel channel;
    String readerName;
    String cardId;
    long cardRevision;
    int firmware;
    final java.security.SecureRandom nonceSource = new java.security.SecureRandom();

    private record Resp(byte[] data, int sw) {}

    interface TerminalSource {
        List<CardTerminal> get() throws javax.smartcardio.CardException;
    }

    private final TerminalSource terminalSource;
    final CardIdentityCommands identity;

    CardSession(
            String aidHex,
            String readerHint,
            String protocol,
            String claHex,
            String library,
            CardArchiveService archive,
            TerminalSource terminals) {
        if (!library.isBlank())
            System.setProperty("sun.security.smartcardio.library", library.trim());
        this.aidHex = aidHex.replace(" ", "");
        this.readerHint = readerHint.trim();
        this.protocol = protocol.trim();
        this.cla = Integer.parseInt(claHex.trim(), 16);
        this.archive = archive;
        this.terminalSource = terminals;
        this.identity = new CardIdentityCommands(this);
    }

    private List<CardTerminal> terminals() throws javax.smartcardio.CardException {
        return terminalSource.get();
    }

    boolean isConnected() {
        return channel != null;
    }

    Map<String, Object> readers() {
        List<Map<String, Object>> out = new ArrayList<>();
        String err = null;
        try {
            for (CardTerminal t : terminals()) {
                out.add(m("name", t.getName(), "cardPresent", t.isCardPresent()));
            }
        } catch (Throwable e) {
            if (!isNoReaders(e)) {
                err = pcscMessage(e);
            }
        }
        return m("readers", out, "readerError", err, "current", readerName);
    }

    Map<String, Object> connect(CardContext ctx, String reader) {
        return connectInternal(ctx, reader, false);
    }

    Map<String, Object> connectInternal(CardContext ctx, String reader, boolean provisioning) {
        dropConnection();
        try {
            List<CardTerminal> terminals = terminals();
            if (terminals.isEmpty()) {
                throw new CardException(
                        pcscMessage(new RuntimeException("No card terminals")), 409, null, null);
            }
            String want = (reader != null && !reader.isBlank()) ? reader : readerHint;
            StringBuilder seen = new StringBuilder();
            for (CardTerminal x : terminals) {
                seen.append(seen.length() > 0 ? "; " : "")
                        .append(x.getName())
                        .append(x.isCardPresent() ? " (có thẻ)" : " (chưa có thẻ)");
            }
            String jcideTip =
                    " Nếu dùng JCIDE: ngắt kết nối Debug Shell/simulator của IDE (CB port) rồi thử"
                            + " lại.";
            CardTerminal t = null;
            if (!want.isBlank()) {
                for (CardTerminal x : terminals) {
                    if (x.getName().toLowerCase().contains(want.toLowerCase())) {
                        t = x;
                        break;
                    }
                }
                if (t == null) {
                    throw new CardException(
                            "Không có đầu đọc nào có tên chứa \""
                                    + want
                                    + "\". Đầu đọc thấy: "
                                    + seen,
                            409,
                            null,
                            null);
                }
            } else { // không chỉ định: chọn đầu đọc đầu tiên ĐANG CÓ THẺ
                for (CardTerminal x : terminals) {
                    if (x.isCardPresent()) {
                        t = x;
                        break;
                    }
                }
                if (t == null) {
                    throw new CardException(
                            "Không đầu đọc nào đang có thẻ. Đầu đọc thấy: " + seen + "." + jcideTip,
                            409,
                            null,
                            null);
                }
            }
            if (!t.isCardPresent()) {
                throw new CardException(
                        "Đầu đọc \"" + t.getName() + "\" chưa có thẻ." + jcideTip, 409, null, null);
            }

            Card c = t.connect(protocol);
            CardChannel ch = c.getBasicChannel();
            byte[] aid = fromHex(aidHex);
            byte[] sel = new byte[5 + aid.length]; // 00 A4 04 00 Lc AID
            sel[1] = (byte) 0xA4;
            sel[2] = 0x04;
            sel[3] = 0x00;
            sel[4] = (byte) aid.length;
            System.arraycopy(aid, 0, sel, 5, aid.length);
            long selectStarted = System.nanoTime();
            ResponseAPDU r = ch.transmit(new CommandAPDU(sel));
            double selectDuration = CardContext.elapsedMillis(selectStarted);
            String sw = String.format("%04X", r.getSW());
            ctx.log.add(
                    new ApduLog("Chọn applet", hex(sel), hex(r.getBytes()), sw, selectDuration));
            if (r.getSW() != 0x9000) {
                c.disconnect(false);
                String msg =
                        r.getSW() == 0x6400
                                ? "Thẻ đã bị vô hiệu hóa (6400)."
                                : r.getSW() == 0x6A82
                                        ? "Không tìm thấy applet có AID "
                                                + aidHex
                                                + " (6A82). Hãy chạy/nạp applet và kiểm tra AID."
                                        : "Không chọn được applet (SW=" + sw + ").";
                throw new CardException(msg, 409, sw, null);
            }
            card = c;
            channel = ch;
            readerName = t.getName();
            requireCryptoReady(ctx);
            try {
                byte[] version = apdu(ctx, "Phiên bản giao thức", 0x0D, 0, 0, null, 2);
                firmware = version.length == 2 ? version[0] & 255 : 0;
            } catch (CardException e) {
                if (!"6D00".equals(e.sw)) throw e;
                firmware = 0;
            }
            cardId = readCardId(ctx);
            if (!provisioning) archive.requireIssued(cardId);
            cardRevision = readCardRevision(ctx);
            if (!provisioning && firmware >= 4) identity.authenticateCard(ctx, 0, null);
            if (!provisioning) {
                reconcileLifecycle(ctx);
                archive.seen(cardId, cardRevision);
            }
            Map<String, Object> logoutResult = logout(ctx);
            return m(
                    "connected",
                    true,
                    "card",
                    cardInfo(),
                    "reader",
                    readerName,
                    "pin",
                    logoutResult.get("pin"),
                    "pinSession",
                    null);
        } catch (CardException e) {
            dropConnection();
            throw e;
        } catch (DataAccessException e) {
            dropConnection();
            throw e;
        } catch (Throwable e) {
            dropConnection();
            throw new CardException(pcscMessage(e), 409, null, null);
        }
    }

    String ensureCard(CardContext ctx) {
        if (channel != null) {
            try {
                String currentId = readCardId(ctx);
                if (!currentId.equals(cardId)) {
                    cardId = currentId;
                    pinLease.clear();
                    logout(ctx);
                    cardRevision = readCardRevision(ctx);
                    archive.requireIssued(cardId);
                    if (firmware >= 4) identity.authenticateCard(ctx, 0, null);
                    archive.seen(cardId, cardRevision);
                }
                archive.requireIssued(currentId);
                reconcileLifecycle(ctx);
                return currentId;
            } catch (CardException e) {
                // mất kết nối -> kết nối lại
            }
        }
        connect(ctx, null);
        return cardId;
    }

    Map<String, Object> disconnect() {
        dropConnection();
        return m("connected", false, "pinSession", null);
    }

    void dropConnection() {
        pinLease.clear();
        try {
            if (card != null) {
                if (channel != null) {
                    try {
                        channel.transmit(new CommandAPDU(cla, 0x05, 0, 0));
                    } catch (Exception ignored) {
                    }
                }
                card.disconnect(false);
            }
        } catch (Exception ignored) {
        }
        card = null;
        channel = null;
        readerName = null;
        cardId = null;
        cardRevision = 0;
        firmware = 0;
    }

    Map<String, Object> status(CardContext ctx) {
        if (channel == null) {
            return m("connected", false);
        }
        try {
            ensureCard(ctx);
            return m(
                    "connected",
                    true,
                    "card",
                    cardInfo(),
                    "reader",
                    readerName,
                    "pin",
                    pinState(ctx),
                    "pinSession",
                    pinLease.snapshot());
        } catch (CardException e) {
            if (channel == null) {
                return m("connected", false, "note", e.getMessage());
            }
            throw e;
        }
    }

    Map<String, Object> cardInfo() {
        return m("id", cardId, "label", cardId.substring(0, Math.min(8, cardId.length())));
    }

    Map<String, Object> connectionSnapshot() {
        return isConnected()
                ? m(
                        "connected",
                        true,
                        "card",
                        cardInfo(),
                        "reader",
                        readerName,
                        "pinSession",
                        pinLease.snapshot())
                : m("connected", false);
    }

    String readCardId(CardContext ctx) {
        byte[] identifier = apdu(ctx, "Đọc mã thẻ", 0x06, 0, 0, null, firmware >= 5 ? 20 : 8);
        if (identifier.length == 20) {
            boolean blank = true;
            for (byte value : identifier)
                if (value != 0) {
                    blank = false;
                    break;
                }
            if (blank) return "0000000000000000";
            String display = new String(identifier, StandardCharsets.US_ASCII);
            CardIdCodec.chipId(display);
            return display;
        }
        String raw = hex(identifier).replace(" ", "");
        String resolved = archive.resolveCardId(raw);
        return resolved == null ? raw : resolved;
    }

    void reconcileLifecycle(CardContext ctx) {
        byte[] state = apdu(ctx, "Trạng thái applet", 0x09, 0, 0, null, 2);
        if (state.length == 2 && state[0] == 3)
            throw new CardException("Applet đang bị khóa quản trị.", 403, "6985", null);
        if (state.length == 2 && state[0] == 4)
            throw new CardException("Applet đã bị thu hồi.", 403, "6985", null);
        if (state.length != 2 || state[1] != 1 || (state[0] != 1 && state[0] != 2))
            throw new CardException(
                    "Mã thẻ đã có nhưng applet chưa khóa định danh / hoàn tất cấp phát. Mở Chẩn"
                        + " đoán đầu đọc và Tiếp tục cấp thẻ; nếu applet cũ, cần nạp CAP mới trong"
                        + " JCIDE.",
                    403,
                    "6985",
                    null);
        if (state[0] == 2) archive.observeActive(cardId);
    }

    long readCardRevision(CardContext ctx) {
        return Integer.toUnsignedLong(
                ByteBuffer.wrap(
                                apdu(
                                        ctx,
                                        "Đọc phiên bản dữ liệu thẻ",
                                        INS_CARD_REVISION,
                                        0,
                                        0,
                                        null,
                                        4))
                        .getInt());
    }

    static boolean isNoReaders(Throwable e) {
        String t = chainText(e).toLowerCase();
        return t.contains("no_readers")
                || t.contains("no card terminals")
                || t.contains("no terminals");
    }

    static String pcscMessage(Throwable e) {
        if (isNoReaders(e)) {
            return "Không thấy đầu đọc PC/SC nào. Hãy bật JCIDE (chạy JCVM, tick Enable PCSC"
                    + " Interface) hoặc cắm đầu đọc.";
        }
        String t = chainText(e);
        if (t.contains("NO_SERVICE")
                || t.contains("SERVICE_STOPPED")
                || t.contains("NoSuchAlgorithm")
                || t.contains("libpcsclite")) {
            return "Dịch vụ PC/SC chưa chạy hoặc Java không tìm thấy thư viện PC/SC ("
                    + t
                    + "). Windows: bật dịch vụ Smart Card. Linux: cài pcscd và đặt"
                    + " locker.pcsc.library.";
        }
        return "Lỗi PC/SC: " + t;
    }

    static String chainText(Throwable e) {
        StringBuilder sb = new StringBuilder();
        for (Throwable x = e; x != null; x = x.getCause()) {
            if (sb.length() > 0) {
                sb.append(" <- ");
            }
            sb.append(x.getClass().getSimpleName());
            if (x.getMessage() != null) {
                sb.append(": ").append(x.getMessage());
            }
        }
        return sb.toString();
    }

    Map<String, Object> logout(CardContext ctx) {
        apdu(ctx, "Đăng xuất (hủy xác thực)", 0x05, 0, 0, null, null);
        return m("pin", pinState(ctx));
    }

    Map<String, Object> pin(CardContext ctx) {
        return m("pin", pinState(ctx));
    }

    Map<String, Object> pinState(CardContext ctx) {
        byte[] d = apdu(ctx, "Trạng thái PIN", 0x04, 0, 0, null, firmware >= 5 ? 5 : 4);
        if (d.length < 3) {
            throw new CardException(
                    "Applet trả trạng thái PIN không hợp lệ (" + d.length + " byte).",
                    502,
                    null,
                    null);
        }
        int tries = d[0] & 0xFF;
        if (tries > 3) throw bad("Applet trả bộ đếm PIN không hợp lệ.");
        boolean changeRequired = d.length >= 5 && d[4] == 1;
        if (d.length < 5) {
            byte[] state = apdu(ctx, "Kiểm tra yêu cầu đổi PIN", 0x09, 0, 0, null, 2);
            if (state.length != 2)
                throw new CardException(
                        "Không xác định được trạng thái kích hoạt thẻ.", 502, null, null);
            changeRequired = state[0] == 1;
        }
        if (d[2] != 1 || changeRequired || tries == 0) pinLease.clear();
        archive.observePinState(cardId, tries, d[1] == 1, changeRequired);
        return m(
                "tries",
                d[0] & 0xFF,
                "created",
                d[1] == 1,
                "validated",
                d[2] == 1 && !changeRequired && pinLease.active(),
                "changeRequired",
                changeRequired,
                "txAuthorized",
                d.length >= 4 ? d[3] == 1 : null,
                "checkedAt",
                java.time.Instant.now());
    }

    byte[] mutate(
            CardContext ctx,
            String label,
            int ins,
            int p1,
            int p2,
            byte[] data,
            String type,
            Long amount,
            Long beforeBalance,
            Long expectedBalance,
            String details) {
        return mutate(
                ctx,
                label,
                ins,
                p1,
                p2,
                data,
                type,
                amount,
                beforeBalance,
                expectedBalance,
                details,
                null);
    }

    byte[] mutate(
            CardContext ctx,
            String label,
            int ins,
            int p1,
            int p2,
            byte[] data,
            String type,
            Long amount,
            Long beforeBalance,
            Long expectedBalance,
            String details,
            Long rentalId) {
        if (ins == 0x20 || ins == 0x21) identity.authenticateCard(ctx, ins, data);
        UUID operation =
                archive.beginOperation(
                        cardId, type, amount, beforeBalance, cardRevision, details, rentalId);
        byte[] response;
        try {
            response = apdu(ctx, label, ins, p1, p2, data, null);
        } catch (CardException e) {
            if (e.sw == null) {
                archive.markOperationUnknown(operation, "CARD_CONNECTION_LOST");
            } else {
                archive.failOperation(operation, e.sw);
            }
            throw e;
        }

        long nextRevision = readCardRevision(ctx);
        long expectedRevision = (cardRevision + 1L) & 0xFFFFFFFFL;
        if (nextRevision != expectedRevision) {
            cardRevision = nextRevision;
            archive.markOperationUnknown(operation, "REVISION_MISMATCH");
            throw new IllegalStateException(
                    "Phiên bản thẻ không tăng như mong đợi; thao tác cần được đối soát.");
        }
        cardRevision = nextRevision;
        archive.completeOperation(operation, expectedBalance, cardRevision);
        return response;
    }

    void expireIdleSession(CardContext ctx) {
        if (!pinLease.expired()) return;
        pinLease.clear();
        try {
            logout(ctx);
        } catch (RuntimeException error) {
            dropConnection();
            throw error;
        }
    }

    Map<String, Object> keepPinSessionAlive(
            CardContext ctx, String expectedCard, String expectedSession) {
        expireIdleSession(ctx);
        if (!java.util.Objects.equals(cardId, expectedCard) || !pinLease.matches(expectedSession))
            throw new CardException(
                    "Phiên xác minh đã hết hạn hoặc thẻ đã thay đổi. Hãy xác minh PIN lại.",
                    403,
                    "6982",
                    null);
        Map<String, Object> state = pinState(ctx);
        if (!Boolean.TRUE.equals(state.get("validated")))
            throw new CardException("Hãy xác minh PIN lại.", 403, "6982", null);
        if (!pinLease.touch())
            throw new CardException("Phiên đã hết hạn. Hãy xác minh PIN lại.", 403, "6982", null);
        return m("pin", state);
    }

    Map<String, Object> endPinSession(
            CardContext ctx, String expectedCard, String expectedSession) {
        if (!java.util.Objects.equals(cardId, expectedCard) || !pinLease.matches(expectedSession))
            return m("ended", false);
        logout(ctx);
        return m("ended", true);
    }

    byte[] apdu(CardContext ctx, String label, int ins, int p1, int p2, byte[] data, Integer le) {
        expireIdleSession(ctx);
        boolean protectedCommand = (ins >= 0x10 && ins <= 0x16) || (ins >= 0x20 && ins <= 0x22);
        boolean authorizedCommand = pinLease.active() && (protectedCommand || ins == 0x0E);
        if (protectedCommand && !pinLease.active())
            throw new CardException(
                    "Phiên xác minh đã kết thúc. Hãy xác minh PIN lại.", 403, "6982", null);
        if (ins == 0x01 || ins == 0x02 || ins == 0x03 || ins == 0x05 || ins == 0x0B)
            pinLease.clear();
        boolean hasData = data != null && data.length > 0;
        byte[] cmd =
                hasData
                        ? new byte[5 + data.length + (le != null ? 1 : 0)]
                        : le != null ? new byte[5] : new byte[4];
        cmd[0] = (byte) cla;
        cmd[1] = (byte) ins;
        cmd[2] = (byte) p1;
        cmd[3] = (byte) p2;
        if (hasData) {
            cmd[4] = (byte) data.length;
            System.arraycopy(data, 0, cmd, 5, data.length);
            if (le != null) cmd[cmd.length - 1] = (byte) (int) le;
        } else if (le != null) {
            cmd[4] = (byte) (int) le;
        }

        Resp r = tx(ctx, label, cmd);
        if ((r.sw() >> 8) == 0x6C && !hasData && le != null) {
            // Le sai -> gửi lại đúng độ dài
            cmd[4] = (byte) (r.sw() & 0xFF);
            r = tx(ctx, label + " (gửi lại)", cmd);
        }
        if (r.sw() == 0x9000) {
            if (ins == 0x02) pinLease.start();
            else if (authorizedCommand) pinLease.completeAuthorizedCommand();
            return r.data();
        }
        String sw = String.format("%04X", r.sw());
        if (ins == 0x01 || ins == 0x02 || ins == 0x03) {
            // Read INS 04 even when authentication failed. OTP/admin retry counters must not be
            // mistaken for PIN retries.
            try {
                pinState(ctx);
            } catch (CardException ignored) {
                /* Preserve the original card error. */
            }
        }
        if ((r.sw() & 0xFFF0) == 0x63C0) {
            int t = r.sw() & 0xF;
            throw new CardException(
                    (ins == 0x01 ? "Sai PIN mặc định. Còn " : "Sai PIN. Còn ") + t + " lần thử.",
                    400,
                    sw,
                    t);
        }
        throw new CardException(
                SW_MSG.getOrDefault(r.sw(), "Thẻ trả về lỗi SW=" + sw), 400, sw, null);
    }

    Resp tx(CardContext ctx, String label, byte[] cmd) {
        if (channel == null) {
            throw new CardException(
                    "Chưa có thẻ trong đầu đọc. Vào tab Đầu đọc để kết nối.", 409, null, null);
        }
        ResponseAPDU r;
        long started = System.nanoTime();
        try {
            r = channel.transmit(new CommandAPDU(cmd));
        } catch (javax.smartcardio.CardException | IllegalStateException e) {
            ctx.log.add(
                    new ApduLog(
                            label,
                            sensitiveCommand(cmd)
                                    ? hex(Arrays.copyOf(cmd, 4)) + " [DỮ LIỆU BẢO MẬT]"
                                    : hex(cmd),
                            "[LỖI KẾT NỐI]",
                            "TRANSPORT_ERROR",
                            CardContext.elapsedMillis(started)));
            dropConnection();
            throw new CardException(
                    "Mất kết nối với thẻ/đầu đọc (" + e.getMessage() + "). Hãy kết nối lại.",
                    409,
                    null,
                    null);
        }
        double duration = CardContext.elapsedMillis(started);
        ctx.log.add(
                new ApduLog(
                        label,
                        sensitiveCommand(cmd)
                                ? hex(Arrays.copyOf(cmd, 4)) + " [DỮ LIỆU BẢO MẬT]"
                                : hex(cmd),
                        sensitiveResponse(cmd)
                                ? "[DỮ LIỆU CÁ NHÂN] " + String.format("%04X", r.getSW())
                                : hex(r.getBytes()),
                        String.format("%04X", r.getSW()),
                        duration));
        return new Resp(r.getData(), r.getSW());
    }

    static boolean sensitiveCommand(byte[] cmd) {
        int ins = cmd[1] & 0xff;
        return ins == 0x08
                || ins == 0x10
                || ins == 0x12
                || ins == 0x14
                || ins == 0x16
                || ins == 0x01
                || ins == 0x02
                || ins == 0x03
                || ins == 0x0A
                || ins == 0x0B
                || ins == 0x08 && ((cmd[2] & 0xff) == 0xFE || (cmd[2] & 0xff) == 0xFD);
    }

    static boolean sensitiveResponse(byte[] cmd) {
        int ins = cmd[1] & 255;
        return ins == 0x11 || ins == 0x13 || ins == 0x15;
    }

    void requireCryptoReady(CardContext ctx) {
        try {
            byte[] diagnostic = apdu(ctx, "Kiểm tra khởi tạo mật mã", 0x0F, 0, 0, null, 8);
            if (diagnostic.length == 8 && diagnostic[0] != 1) {
                int kind = -(int) diagnostic[0],
                        stage = diagnostic[1] & 255,
                        reason = ((diagnostic[2] & 255) << 8) | (diagnostic[3] & 255);
                throw bad(
                        "Applet chưa khởi tạo mật mã: "
                                + (kind == 2 ? "bộ nhớ/hệ thống" : "thuật toán")
                                + ", bước "
                                + stage
                                + ", mã "
                                + reason
                                + ". Kiểm tra SDK và RAM JCVM; chưa ghi dữ liệu.");
            }
        } catch (CardException e) {
            if (!"6D00".equals(e.sw)) throw e;
        }
    }
}
