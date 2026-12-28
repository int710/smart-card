package locker.features.card.application;

import static locker.features.card.application.CardSupport.*;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

import javax.smartcardio.CardTerminal;
import javax.smartcardio.TerminalFactory;

/**
 * Cổng duy nhất truy cập phiên PC/SC. Mọi nhóm lệnh dùng chung khóa của facade này để tránh hai
 * HTTP request xen APDU hoặc đổi thẻ giữa lúc đang thực hiện giao dịch.
 */
@Service
public class SmartCardService {
    private final CardSession session;
    private final CardPinCommands pinCommands;
    private final CardWalletCommands wallet;
    private final CardProfileCommands profile;
    private final CardAdminCommands admin;

    public SmartCardService(
            @Value("${locker.pcsc.aid:1122334455667788}") String aidHex,
            @Value("${locker.pcsc.reader-name:}") String readerHint,
            @Value("${locker.pcsc.protocol:T=0}") String protocol,
            @Value("${locker.pcsc.cla:80}") String claHex,
            @Value("${locker.pcsc.library:}") String library,
            CardArchiveService archive) {
        session =
                new CardSession(
                        aidHex, readerHint, protocol, claHex, library, archive, this::terminals);
        pinCommands = new CardPinCommands(session);
        wallet = new CardWalletCommands(session, pinCommands);
        profile = new CardProfileCommands(session, pinCommands, wallet);
        admin = new CardAdminCommands(session);
    }

    @Value("${locker.pcsc.pin-idle-timeout-seconds:120}")
    synchronized void setPinIdleTimeoutSeconds(long seconds) {
        session.pinLease.configure(seconds);
    }

    @org.springframework.scheduling.annotation.Scheduled(fixedDelay = 1000)
    public synchronized void expireIdlePinSession() {
        try {
            session.expireIdleSession(new CardContext());
        } catch (RuntimeException ignored) {
            // Expiration already drops the connection if chip logout cannot be confirmed.
        }
    }

    public synchronized Map<String, Object> keepPinSessionAlive(
            CardContext ctx, String cardId, String sessionId) {
        return session.keepPinSessionAlive(ctx, cardId, sessionId);
    }

    public synchronized Map<String, Object> endPinSession(
            CardContext ctx, String cardId, String sessionId) {
        return session.endPinSession(ctx, cardId, sessionId);
    }

    protected List<CardTerminal> terminals() throws javax.smartcardio.CardException {
        return TerminalFactory.getDefault().terminals().list();
    }

    public synchronized boolean isConnected() {
        return session.isConnected();
    }

    public synchronized Map<String, Object> readers() {
        return session.readers();
    }

    public synchronized Map<String, Object> connect(CardContext ctx, String reader) {
        return session.connect(ctx, reader);
    }

    public synchronized String ensureCard(CardContext ctx) {
        return session.ensureCard(ctx);
    }

    public synchronized Map<String, Object> disconnect() {
        return session.disconnect();
    }

    public synchronized Map<String, Object> status(CardContext ctx) {
        return session.status(ctx);
    }

    public synchronized Map<String, Object> connectionSnapshot() {
        return session.connectionSnapshot();
    }

    public synchronized Map<String, Object> createPin(
            CardContext ctx, Object pin, Object defaultPin) {
        return pinCommands.createPin(ctx, pin, defaultPin);
    }

    public synchronized Map<String, Object> verifyPin(CardContext ctx, Object pin) {
        return pinCommands.verifyPin(ctx, pin);
    }

    public synchronized void requireVerifiedSession(CardContext ctx) {
        pinCommands.requireVerifiedSession(ctx);
    }

    public synchronized Map<String, Object> changePin(
            CardContext ctx, Object oldPin, Object newPin) {
        return pinCommands.changePin(ctx, oldPin, newPin);
    }

    public synchronized Map<String, Object> logout(CardContext ctx) {
        return session.logout(ctx);
    }

    public synchronized Map<String, Object> pin(CardContext ctx) {
        return session.pin(ctx);
    }

    public synchronized Map<String, Object> readProfile(CardContext ctx) {
        return profile.readProfile(ctx);
    }

    public synchronized Map<String, Object> readDetails(CardContext ctx) {
        return m(
                "card", session.cardInfo(),
                "profile", profile.readProfile(ctx, false).get("profile"),
                "balance", wallet.balance(ctx).get("balance"));
    }

    public synchronized Map<String, Object> writeProfile(
            CardContext ctx, Map<String, Object> body) {
        return profile.writeProfile(ctx, body);
    }

    public synchronized Map<String, Object> balance(CardContext ctx) {
        return wallet.balance(ctx);
    }

    public synchronized Map<String, Object> syncArchive(CardContext ctx) {
        return profile.syncArchive(ctx);
    }

    public synchronized Map<String, Object> topup(CardContext ctx, Object amount, Object pin) {
        return wallet.topup(ctx, amount, pin);
    }

    public synchronized Map<String, Object> topupFromPayment(
            CardContext ctx, Object amount, Object pin, String reference) {
        return wallet.topupFromPayment(ctx, amount, pin, reference);
    }

    public synchronized Map<String, Object> pay(CardContext ctx, Object amount) {
        return wallet.pay(ctx, amount);
    }

    public synchronized Map<String, Object> payForRentalStart(
            CardContext ctx, Object amount, Long rentalId) {
        return wallet.payForRentalStart(ctx, amount, rentalId);
    }

    public synchronized Map<String, Object> payForRentalEnd(
            CardContext ctx, Object amount, Long rentalId) {
        return wallet.payForRentalEnd(ctx, amount, rentalId);
    }

    public synchronized Map<String, Object> pay(CardContext ctx, Object amount, Object pin) {
        return wallet.pay(ctx, amount, pin);
    }

    public synchronized long provision(
            CardContext ctx,
            String issuedId,
            Map<String, String> profile,
            String defaultPin,
            String managementKey,
            String reader) {
        return admin.provision(ctx, issuedId, profile, defaultPin, managementKey, reader);
    }

    public synchronized Map<String, Object> diagnose(CardContext ctx, String reader) {
        return admin.diagnose(ctx, reader);
    }

    public synchronized Map<String, Object> manageCard(
            CardContext ctx, String expectedId, String key, String action, String otp) {
        return admin.manageCard(ctx, expectedId, key, action, otp);
    }

    public synchronized Map<String, Object> updateExtended(
            CardContext ctx, Map<String, Object> body) {
        return profile.updateExtended(ctx, body);
    }

    public synchronized Map<String, Object> updatePhoto(CardContext ctx, Map<String, Object> body) {
        return profile.updatePhoto(ctx, body);
    }
}
