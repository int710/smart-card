package locker.features.card.application;

import static locker.features.card.application.CardSupport.*;

import locker.features.card.domain.CardIdCodec;
import locker.features.card.infrastructure.crypto.CardCrypto;

/** Chỉ được gọi khi facade đang giữ khóa phiên PC/SC. */
final class CardIdentityCommands {
    private final CardSession session;

    CardIdentityCommands(CardSession session) {
        this.session = session;
    }

    void pinPublicKey(CardContext ctx) {
        String key =
                CardCrypto.publicKey(
                        session.apdu(ctx, "Đọc modulus RSA", 0x0C, 0, 0, null, 256),
                        session.apdu(ctx, "Đọc exponent RSA", 0x0C, 1, 0, null, 3));
        if (session.firmware >= 5)
            session.archive.registerRsaKey(session.cardId, key, session.firmware);
        else session.archive.registerRsaKey(session.cardId, key);
    }

    void authenticateCard(CardContext ctx, int operation, byte[] amount) {
        if (session.firmware < 4)
            throw bad(
                    "Cần nạp CAP giao thức 4 (AES/RSA/ảnh) và cấp thẻ có khóa RSA trước khi giao dịch.");
        String publicKey = session.archive.pinnedRsaKey(session.cardId);
        byte[] nonce = new byte[32];
        session.nonceSource.nextBytes(nonce);
        byte[] request = new byte[37];
        request[0] = (byte) operation;
        if (amount != null) System.arraycopy(amount, 0, request, 1, 4);
        System.arraycopy(nonce, 0, request, 5, 32);
        long revision = session.readCardRevision(ctx);
        byte[] proof = session.apdu(ctx, "Chứng minh RSA của thẻ", 0x0E, 0, 0, request, 256);
        CardCrypto.verify(
                publicKey, fromHex(CardIdCodec.chipId(session.cardId)), revision, request, proof);
    }
}
