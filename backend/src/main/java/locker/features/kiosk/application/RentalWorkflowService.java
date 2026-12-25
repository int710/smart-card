package locker.features.kiosk.application;

import static locker.features.kiosk.persistence.entity.RentalEntity.Status.*;

import locker.features.card.persistence.entity.CardAccountEntity;
import locker.features.card.persistence.repository.CardAccountRepository;
import locker.features.kiosk.persistence.entity.LockerEntity;
import locker.features.kiosk.persistence.entity.RentalEntity;
import locker.features.kiosk.persistence.repository.LockerRepository;
import locker.features.kiosk.persistence.repository.RentalRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
public class RentalWorkflowService {
    public static final int MAX_OPEN_RENTALS_PER_CARD = 2;
    private static final List<RentalEntity.Status> OPEN_STATUSES =
            List.of(PAYMENT_PENDING, ACTIVE, RETRIEVAL_PENDING);

    private final LockerRepository lockers;
    private final RentalRepository rentals;
    private final CardAccountRepository cards;

    public RentalWorkflowService(
            LockerRepository lockers, RentalRepository rentals, CardAccountRepository cards) {
        this.lockers = lockers;
        this.rentals = rentals;
        this.cards = cards;
    }

    @Transactional
    public Long reserveRent(int lockerId, String cardId, Instant startAt) {
        LockerEntity locker =
                lockers.findByIdForUpdate(lockerId)
                        .orElseThrow(
                                () ->
                                        new IllegalArgumentException(
                                                "Không có tủ số " + lockerId + "."));
        if (rentals.findOpenByLockerId(lockerId, OPEN_STATUSES).isPresent())
            throw new IllegalStateException("Tủ " + lockerId + " đang có người dùng.");
        if (rentals.countOpenByCardId(cardId, OPEN_STATUSES) >= MAX_OPEN_RENTALS_PER_CARD)
            throw new IllegalStateException(
                    "Mỗi thẻ chỉ được thuê tối đa "
                            + MAX_OPEN_RENTALS_PER_CARD
                            + " ngăn cùng lúc.");
        CardAccountEntity card =
                cards.findById(cardId)
                        .orElseThrow(
                                () ->
                                        new IllegalStateException(
                                                "Chưa lưu mã thẻ vào kho lưu trữ."));
        RentalEntity rental =
                rentals.saveAndFlush(
                        new RentalEntity(
                                lockerId,
                                card.getCardId(),
                                startAt,
                                locker.getRate(),
                                0,
                                PAYMENT_PENDING));
        return rental.getId();
    }

    @Transactional
    public void cancelPendingRent(Long rentalId) {
        RentalEntity rental = lockRental(rentalId);
        if (rental.getStatus() == PAYMENT_PENDING) rental.cancel();
    }

    @Transactional
    public void restorePendingRetrieval(Long rentalId) {
        RentalEntity rental = lockRental(rentalId);
        if (rental.getStatus() == RETRIEVAL_PENDING) rental.restoreActive();
    }

    @Transactional
    public void beginRetrieval(
            Long rentalId, String cardId, Instant endAt, long minutes, long hours, long total) {
        RentalEntity rental = lockRental(rentalId);
        if (rental.getStatus() != ACTIVE)
            throw new IllegalStateException("Lượt thuê không còn ở trạng thái đang hoạt động.");
        if (!rental.getCardId().equals(cardId))
            throw new IllegalArgumentException(
                    "Thẻ này không phải thẻ đã gửi đồ ở tủ " + rental.getLockerId() + ".");
        rental.beginRetrieval(endAt, minutes, hours, total);
    }

    @Transactional
    public void completeRetrievalWithoutCharge(Long rentalId) {
        RentalEntity rental = lockRental(rentalId);
        if (rental.getStatus() != RETRIEVAL_PENDING)
            throw new IllegalStateException("Lượt thuê không chờ lấy đồ.");
        rental.finishRetrieval(rental.getPaid());
    }

    @Transactional
    public void cancelActiveRentals() {
        if (!rentals.findAllByStatusInOrderByLockerIdAsc(
                        List.of(PAYMENT_PENDING, RETRIEVAL_PENDING))
                .isEmpty()) {
            throw new IllegalStateException(
                    "Có giao dịch tủ đang chờ đối soát; không thể xóa trạng thái.");
        }
        for (RentalEntity rental : rentals.findAllByStatusInOrderByLockerIdAsc(List.of(ACTIVE)))
            rental.cancel();
    }

    @Transactional
    public void setLocker(int id, String size, long rate) {
        LockerEntity locker =
                lockers.findByIdForUpdate(id)
                        .orElseThrow(
                                () -> new IllegalArgumentException("Không có tủ số " + id + "."));
        locker.setSize(size);
        locker.setRate(rate);
    }

    @Transactional(readOnly = true)
    public Optional<RentalEntity> activeRental(int lockerId) {
        return rentals.findOpenByLockerId(lockerId, List.of(ACTIVE));
    }

    @Transactional(readOnly = true)
    public RentalEntity getRental(Long rentalId) {
        return rentals.findById(rentalId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy lượt thuê."));
    }

    private RentalEntity lockRental(Long id) {
        return rentals.findByIdForUpdate(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy lượt thuê."));
    }
}
