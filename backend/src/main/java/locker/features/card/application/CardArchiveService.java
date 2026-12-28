package locker.features.card.application;

import locker.features.card.domain.CardException;
import locker.features.card.infrastructure.crypto.CardCrypto;
import locker.features.card.persistence.entity.CardAccountEntity;
import locker.features.card.persistence.entity.CardOperationEntity;
import locker.features.card.persistence.entity.CardSnapshotEntity;
import locker.features.card.persistence.repository.CardAccountRepository;
import locker.features.card.persistence.repository.CardOperationRepository;
import locker.features.card.persistence.repository.CardSnapshotRepository;
import locker.features.kiosk.persistence.repository.RentalRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
public class CardArchiveService {
    private final CardAccountRepository cards;
    private final CardSnapshotRepository snapshots;
    private final CardOperationRepository operations;
    private final RentalRepository rentals;

    public CardArchiveService(
            CardAccountRepository cards,
            CardSnapshotRepository snapshots,
            CardOperationRepository operations,
            RentalRepository rentals) {
        this.cards = cards;
        this.snapshots = snapshots;
        this.operations = operations;
        this.rentals = rentals;
    }

    @Transactional
    public void registerRsaKey(String id, String encoded) {
        registerRsaKey(id, encoded, 4);
    }

    @Transactional
    public void registerRsaKey(String id, String encoded, int protocolVersion) {
        CardAccountEntity card = getCard(id);
        if (card.getRsaPublicKey() != null && !card.getRsaPublicKey().equals(encoded))
            throw new CardException(
                    "Khóa RSA khác khóa đã ghim cho mã thẻ này. Không được ghi đè.",
                    403,
                    "6982",
                    null);
        if (card.getRsaPublicKey() == null && !"PERSONALIZING".equals(card.getLifecycleStatus()))
            throw new CardException(
                    "Chỉ được ghim khóa RSA trong phiên cấp thẻ được quản trị xác nhận.",
                    403,
                    "6982",
                    null);
        card.setRsaPublicKey(encoded);
        card.setRsaFingerprint(CardCrypto.fingerprint(encoded));
        card.setCryptoProtocol(protocolVersion);
        cards.save(card);
    }

    @Transactional(readOnly = true)
    public String pinnedRsaKey(String id) {
        String key = getCard(id).getRsaPublicKey();
        if (key == null)
            throw new CardException(
                    "Thẻ chưa có khóa RSA ghim khi cấp phát. Không được tự nhận khóa khi quét.",
                    403,
                    "6982",
                    null);
        return key;
    }

    @Transactional(readOnly = true)
    public String resolveCardId(String chipId) {
        // Resolve through the unique persisted binding, not a guessed prefix on legacy random IDs.
        return cards.findByChipId(chipId).map(CardAccountEntity::getCardId).orElse(chipId);
    }

    public CardAccountEntity requireIssued(String id) {
        if ("0000000000000000".equals(id))
            throw new CardException(
                    "Thẻ trắng chưa có mã. Hãy cấp thẻ xuống applet trong trang quản trị.",
                    403,
                    "6985",
                    null);
        CardAccountEntity card =
                cards.findById(id)
                        .orElseThrow(
                                () ->
                                        new CardException(
                                                "Mã thẻ "
                                                        + id
                                                        + " chưa có trong hồ sơ cấp phát của hệ"
                                                        + " thống này.",
                                                403,
                                                "6985",
                                                null));
        String reason =
                card.getDeletedAt() != null
                        ? "đã bị xóa khỏi danh sách quản trị"
                        : "REVOKED".equals(card.getLifecycleStatus())
                                ? "đã bị thu hồi"
                                : "LOCKED".equals(card.getLifecycleStatus())
                                        ? "đang bị khóa quản trị"
                                        : "PERSONALIZING".equals(card.getLifecycleStatus())
                                                ? "đang cấp phát dở; chọn Tiếp tục cấp thẻ"
                                                : card.getProfileCode() == null
                                                                || card.getAssignedUsername()
                                                                        == null
                                                        ? "chưa gắn với hồ sơ và tài khoản người"
                                                              + " dùng"
                                                        : !("ISSUED_INACTIVE"
                                                                                .equals(
                                                                                        card
                                                                                                .getLifecycleStatus())
                                                                        || "ACTIVE"
                                                                                .equals(
                                                                                        card
                                                                                                .getLifecycleStatus()))
                                                                ? "chưa đủ điều kiện sử dụng"
                                                                : null;
        if (reason != null)
            throw new CardException("Thẻ " + id + " " + reason + ".", 403, "6985", null);
        return card;
    }

    @Transactional
    public void observeActive(String id) {
        CardAccountEntity card = getCard(id);
        if ("ISSUED_INACTIVE".equals(card.getLifecycleStatus())) {
            card.setLifecycleStatus("ACTIVE");
            card.setPinChangeRequired(false);
            card.setDefaultPin(null);
            card.setActivatedAt(Instant.now());
            cards.save(card);
        }
    }

    @Transactional
    public void activated(String id) {
        CardAccountEntity card = getCard(id);
        card.setLifecycleStatus("ACTIVE");
        card.setPinChangeRequired(false);
        card.setDefaultPin(null);
        card.setActivatedAt(Instant.now());
        card.setPinHash(null);
        card.setPinSalt(null);
        cards.save(card);
    }

    @Transactional
    public void observePinState(String id, int tries, boolean created) {
        observePinState(id, tries, created, null);
    }

    @Transactional
    public void observePinState(String id, int tries, boolean created, Boolean changeRequired) {
        if (id == null || tries < 0 || tries > 3) return;
        cards.findById(id)
                .ifPresent(
                        card -> {
                            card.setPinTriesRemaining(tries);
                            card.setPinCreated(created);
                            if (changeRequired != null) card.setPinChangeRequired(changeRequired);
                            card.setPinCheckedAt(Instant.now());
                            cards.save(card);
                        });
    }

    @Transactional
    public void extended(String id, Map<String, Object> body) {
        CardAccountEntity card = getCard(id);
        String phone = text(body.get("phone")), email = text(body.get("email"));
        boolean changed =
                !Objects.equals(card.getPhone(), phone) || !Objects.equals(card.getEmail(), email);
        card.setPhone(phone);
        card.setEmail(email);
        if (changed) card.setExtendedUpdatedAt(Instant.now());
        card.setLastSyncedAt(Instant.now());
        cards.save(card);
    }

    @Transactional
    public void seen(String cardId, long revision) {
        CardAccountEntity card = getOrCreate(cardId);
        card.setLastSeenAt(Instant.now());
        reconcile(card, revision);
        card.setCardRevision(revision);
        cards.save(card);
    }

    @Transactional
    public void syncProfile(String cardId, Map<String, Object> profile, long revision) {
        CardAccountEntity card = getOrCreate(cardId);
        String maND = text(profile.get("maND"));
        String hoTen = text(profile.get("hoten"));
        String ngaySinh = text(profile.get("ngaysinh"));
        String queQuan = text(profile.get("quequan"));
        String photo =
                profile.containsKey("anh") ? text(profile.get("anh")) : card.getPhotoBase64();
        boolean changed =
                !Objects.equals(card.getMaND(), maND)
                        || !Objects.equals(card.getHoTen(), hoTen)
                        || !Objects.equals(card.getNgaySinh(), ngaySinh)
                        || !Objects.equals(card.getQueQuan(), queQuan)
                        || !Objects.equals(card.getPhotoBase64(), photo);
        card.setMaND(maND);
        card.setHoTen(hoTen);
        card.setNgaySinh(ngaySinh);
        card.setQueQuan(queQuan);
        card.setPhotoBase64(photo);
        card.setCardRevision(revision);
        card.setLastSyncedAt(Instant.now());
        cards.save(card);
        if (changed) {
            appendSnapshot(card);
        }
    }

    @Transactional
    public void syncBalance(String cardId, long balance, long revision) {
        CardAccountEntity card = getOrCreate(cardId);
        boolean changed = !Objects.equals(card.getBalance(), balance);
        card.setBalance(balance);
        card.setCardRevision(revision);
        card.setLastSyncedAt(Instant.now());
        cards.save(card);
        if (changed) {
            appendSnapshot(card);
        }
    }

    @Transactional
    public UUID beginOperation(
            String cardId,
            String type,
            Long amount,
            Long beforeBalance,
            long beforeRevision,
            String details) {
        return beginOperation(cardId, type, amount, beforeBalance, beforeRevision, details, null);
    }

    @Transactional
    public UUID beginOperation(
            String cardId,
            String type,
            Long amount,
            Long beforeBalance,
            long beforeRevision,
            String details,
            Long rentalId) {
        if (!operations
                        .findByCard_CardIdAndStatusOrderByCreatedAtAsc(
                                cardId, CardOperationEntity.Status.PENDING)
                        .isEmpty()
                || !operations
                        .findByCard_CardIdAndStatusOrderByCreatedAtAsc(
                                cardId, CardOperationEntity.Status.UNKNOWN)
                        .isEmpty()) {
            throw new IllegalStateException(
                    "Thẻ có thao tác chưa đối soát; hãy kết nối lại để đồng bộ trước.");
        }
        CardAccountEntity card = getOrCreate(cardId);
        UUID id = UUID.randomUUID();
        CardOperationEntity operation =
                new CardOperationEntity(
                        id,
                        card,
                        type,
                        amount,
                        beforeBalance,
                        beforeRevision,
                        details,
                        Instant.now());
        operation.setRentalId(rentalId);
        operations.save(operation);
        return id;
    }

    @Transactional
    public void completeOperation(UUID id, Long afterBalance, long afterRevision) {
        CardOperationEntity operation =
                operations
                        .findById(id)
                        .orElseThrow(
                                () ->
                                        new IllegalStateException(
                                                "Không tìm thấy thao tác thẻ " + id));
        operation.succeed(afterBalance, afterRevision);
        finishRentalOperation(operation);
        CardAccountEntity card =
                cards.findById(operation.getCardId())
                        .orElseThrow(() -> new IllegalStateException("Không tìm thấy hồ sơ thẻ."));
        card.setCardRevision(afterRevision);
        if (afterBalance != null) {
            card.setBalance(afterBalance);
        }
        card.setLastSyncedAt(Instant.now());
        cards.save(card);
        if (afterBalance != null) {
            appendSnapshot(card);
        }
    }

    @Transactional
    public void failOperation(UUID id, String errorStatus) {
        operations
                .findById(id)
                .ifPresent(
                        operation -> {
                            operation.fail(errorStatus);
                            rollbackRentalOperation(operation);
                        });
    }

    @Transactional
    public void markOperationUnknown(UUID id, String reason) {
        operations.findById(id).ifPresent(operation -> operation.markUnknown(reason));
    }

    @Transactional
    public void updateCardRevision(String cardId, long revision) {
        CardAccountEntity card = getOrCreate(cardId);
        card.setCardRevision(revision);
        card.setLastSeenAt(Instant.now());
        cards.save(card);
    }

    @Transactional(readOnly = true)
    public Page<CardAccountEntity> searchCards(String query, Pageable pageable) {
        String normalized = query == null || query.isBlank() ? null : query.trim();
        return cards.search(normalized, pageable);
    }

    @Transactional(readOnly = true)
    public CardAccountEntity getCard(String cardId) {
        return cards.findById(cardId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thẻ " + cardId));
    }

    @Transactional(readOnly = true)
    public Page<CardSnapshotEntity> snapshots(String cardId, Pageable pageable) {
        return snapshots.findByCard_CardIdOrderByCapturedAtDesc(cardId, pageable);
    }

    @Transactional(readOnly = true)
    public Page<CardOperationEntity> operations(String cardId, Pageable pageable) {
        return operations.findByCard_CardIdOrderByCreatedAtDesc(cardId, pageable);
    }

    private CardAccountEntity getOrCreate(String cardId) {
        return cards.findById(cardId).orElseGet(() -> cards.save(new CardAccountEntity(cardId)));
    }

    private void reconcile(CardAccountEntity card, long revision) {
        var unresolved =
                new ArrayList<>(
                        operations.findByCard_CardIdAndStatusOrderByCreatedAtAsc(
                                card.getCardId(), CardOperationEntity.Status.PENDING));
        unresolved.addAll(
                operations.findByCard_CardIdAndStatusOrderByCreatedAtAsc(
                        card.getCardId(), CardOperationEntity.Status.UNKNOWN));
        for (CardOperationEntity op : unresolved) {
            long expected = (op.getBeforeRevision() + 1L) & 0xFFFFFFFFL;
            if (revision == expected) {
                op.succeed(null, revision);
                finishRentalOperation(op);
            } else if (revision == op.getBeforeRevision()) {
                op.fail("REVISION_UNCHANGED");
                rollbackRentalOperation(op);
            } else {
                op.markUnknown("REVISION_MISMATCH");
            }
        }
    }

    private void finishRentalOperation(CardOperationEntity operation) {
        if (operation.getRentalId() == null) {
            return;
        }
        rentals.findByIdForUpdate(operation.getRentalId())
                .ifPresent(
                        rental -> {
                            if ("RENTAL_START".equals(operation.getOperationType())
                                    && rental.getStatus()
                                            == locker.features.kiosk.persistence.entity.RentalEntity
                                                    .Status.PAYMENT_PENDING) {
                                rental.activate(operation.getAmount());
                            } else if ("RENTAL_END".equals(operation.getOperationType())
                                    && rental.getStatus()
                                            == locker.features.kiosk.persistence.entity.RentalEntity
                                                    .Status.RETRIEVAL_PENDING) {
                                rental.finishRetrieval(rental.getPaid() + operation.getAmount());
                            }
                        });
    }

    private void rollbackRentalOperation(CardOperationEntity operation) {
        if (operation.getRentalId() == null) {
            return;
        }
        rentals.findByIdForUpdate(operation.getRentalId())
                .ifPresent(
                        rental -> {
                            if ("RENTAL_START".equals(operation.getOperationType())
                                    && rental.getStatus()
                                            == locker.features.kiosk.persistence.entity.RentalEntity
                                                    .Status.PAYMENT_PENDING) {
                                rental.cancel();
                            } else if ("RENTAL_END".equals(operation.getOperationType())
                                    && rental.getStatus()
                                            == locker.features.kiosk.persistence.entity.RentalEntity
                                                    .Status.RETRIEVAL_PENDING) {
                                rental.restoreActive();
                            }
                        });
    }

    private void appendSnapshot(CardAccountEntity card) {
        snapshots.save(
                new CardSnapshotEntity(
                        card,
                        card.getMaND(),
                        card.getHoTen(),
                        card.getNgaySinh(),
                        card.getQueQuan(),
                        card.getPhotoBase64(),
                        card.getBalance(),
                        card.getCardRevision(),
                        Instant.now()));
    }

    private static String text(Object value) {
        return value instanceof String s ? s : null;
    }
}
