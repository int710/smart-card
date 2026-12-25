package locker.features.card.application;

import static locker.features.card.application.CardSupport.*;

import java.nio.ByteBuffer;
import java.util.Map;

/** Chỉ được gọi khi facade đang giữ khóa phiên PC/SC. */
final class CardWalletCommands {
    private final CardSession session;
    private final CardPinCommands pinCommands;

    CardWalletCommands(CardSession session, CardPinCommands pin) {
        this.session = session;
        this.pinCommands = pin;
    }

    Map<String, Object> balance(CardContext ctx) {
        return m("balance", readBalance(ctx));
    }

    Map<String, Object> topup(CardContext ctx, Object amount, Object pin) {
        return topupFromPayment(ctx, amount, pin, null);
    }

    Map<String, Object> topupFromPayment(
            CardContext ctx, Object amount, Object pin, String reference) {
        byte[] amountData = amountBytes(amount);
        pinCommands.verifyPin(ctx, pin);
        long amountValue = Integer.toUnsignedLong(ByteBuffer.wrap(amountData).getInt());
        long beforeBalance = readBalance(ctx);
        long expectedBalance = Math.addExact(beforeBalance, amountValue);
        session.mutate(
                ctx,
                "Nạp tiền",
                0x20,
                0,
                0,
                amountData,
                "TOPUP",
                amountValue,
                beforeBalance,
                expectedBalance,
                reference);
        return m("balance", readBalance(ctx));
    }

    Map<String, Object> pay(CardContext ctx, Object amount) {
        return charge(ctx, amount, "PAYMENT", "Thanh toán", null);
    }

    Map<String, Object> payForRentalStart(CardContext ctx, Object amount, Long rentalId) {
        return charge(ctx, amount, "RENTAL_START", "Gửi đồ", rentalId);
    }

    Map<String, Object> payForRentalEnd(CardContext ctx, Object amount, Long rentalId) {
        return charge(ctx, amount, "RENTAL_END", "Lấy đồ", rentalId);
    }

    Map<String, Object> charge(
            CardContext ctx, Object amount, String operationType, String details, Long rentalId) {
        return charge(ctx, amountBytes(amount), operationType, details, rentalId);
    }

    Map<String, Object> charge(
            CardContext ctx,
            byte[] amountData,
            String operationType,
            String details,
            Long rentalId) {
        long amountValue = Integer.toUnsignedLong(ByteBuffer.wrap(amountData).getInt());
        long beforeBalance = readBalance(ctx);
        long expectedBalance = beforeBalance - amountValue;
        session.mutate(
                ctx,
                "Thanh toán phí tủ",
                0x21,
                0,
                0,
                amountData,
                operationType,
                amountValue,
                beforeBalance,
                expectedBalance,
                details,
                rentalId);
        return m("balance", readBalance(ctx));
    }

    Map<String, Object> pay(CardContext ctx, Object amount, Object pin) {
        byte[] amountData = amountBytes(amount);
        pinCommands.verifyPin(ctx, pin);
        return charge(ctx, amountData, "PAYMENT", "Thanh toán", null);
    }

    long readBalance(CardContext ctx) {
        byte[] d = session.apdu(ctx, "Xem số dư", 0x22, 0, 0, null, 4);
        long balance = Integer.toUnsignedLong(ByteBuffer.wrap(d).getInt());
        session.archive.syncBalance(session.cardId, balance, session.cardRevision);
        return balance;
    }
}
