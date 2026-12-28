package locker.features.kiosk.application;

import static locker.features.kiosk.persistence.entity.RentalEntity.Status.*;

import locker.features.card.application.CardContext;
import locker.features.card.application.SmartCardService;
import locker.features.card.domain.CardException;
import locker.features.kiosk.persistence.entity.KioskSettingEntity;
import locker.features.kiosk.persistence.entity.LockerEntity;
import locker.features.kiosk.persistence.entity.RentalEntity;
import locker.features.kiosk.persistence.repository.KioskSettingRepository;
import locker.features.kiosk.persistence.repository.LockerRepository;
import locker.features.kiosk.persistence.repository.RentalRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class KioskService {
    private static final List<RentalEntity.Status> OCCUPYING_STATUSES =
            List.of(PAYMENT_PENDING, ACTIVE, RETRIEVAL_PENDING);

    private final SmartCardService card;
    private final LockerRepository lockers;
    private final RentalRepository rentals;
    private final KioskSettingRepository settings;
    private final RentalWorkflowService workflow;

    public KioskService(
            SmartCardService card,
            LockerRepository lockers,
            RentalRepository rentals,
            KioskSettingRepository settings,
            RentalWorkflowService workflow) {
        this.card = card;
        this.lockers = lockers;
        this.rentals = rentals;
        this.settings = settings;
        this.workflow = workflow;
    }

    public synchronized Map<String, Object> view() {
        Instant now = now();
        Map<Integer, RentalEntity> openByLocker = new HashMap<>();
        for (RentalEntity rental : rentals.findAllByStatusInOrderByLockerIdAsc(OCCUPYING_STATUSES))
            openByLocker.put(rental.getLockerId(), rental);

        List<Map<String, Object>> lockerViews = new ArrayList<>();
        for (LockerEntity locker : lockers.findAllByOrderByIdAsc()) {
            RentalEntity rental = openByLocker.get(locker.getId());
            Map<String, Object> item =
                    m(
                            "id",
                            locker.getId(),
                            "size",
                            locker.getSize(),
                            "rate",
                            locker.getRate(),
                            "status",
                            rental == null ? "free" : "busy");
            if (rental != null) {
                long minutes =
                        rental.getStatus() == ACTIVE ? elapsedMinutes(rental.getStartAt(), now) : 0;
                long hours = hours(minutes);
                long total = hours * rental.getHourlyRate();
                item.put(
                        "rental",
                        m(
                                "cardId",
                                rental.getCardId(),
                                "startAt",
                                rental.getStartAt().toString(),
                                "paid",
                                rental.getPaid(),
                                "minutes",
                                minutes,
                                "hours",
                                hours,
                                "total",
                                total,
                                "due",
                                Math.max(0, total - rental.getPaid())));
            }
            lockerViews.add(item);
        }

        List<Map<String, Object>> history =
                rentals
                        .search(
                                COMPLETED,
                                null,
                                null,
                                PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "endAt")))
                        .getContent()
                        .stream()
                        .map(this::historyView)
                        .toList();
        return m(
                "now",
                now.toString(),
                "offsetMinutes",
                offsetMinutes(),
                "maxOpenRentalsPerCard",
                RentalWorkflowService.MAX_OPEN_RENTALS_PER_CARD,
                "lockers",
                lockerViews,
                "history",
                history);
    }

    @Transactional
    public synchronized Map<String, Object> advance(Object value) {
        long amount = num(value, "Số phút");
        if (amount < 1 || amount > 10080) throw bad("Số phút phải từ 1 đến 10080.");
        KioskSettingEntity setting = setting();
        setting.setOffsetMinutes(setting.getOffsetMinutes() + amount);
        return m("offsetMinutes", setting.getOffsetMinutes());
    }

    @Transactional
    public synchronized Map<String, Object> reset() {
        try {
            workflow.cancelActiveRentals();
        } catch (IllegalStateException e) {
            throw new CardException(e.getMessage(), 409, null, null);
        }
        for (LockerEntity locker : lockers.findAllByOrderByIdAsc()) {
            int id = locker.getId();
            locker.setSize(id <= 4 ? "S" : id <= 8 ? "M" : "L");
            locker.setRate(id <= 4 ? 5000 : id <= 8 ? 8000 : 12000);
        }
        setting().setOffsetMinutes(0);
        return m("reset", true);
    }

    public synchronized Map<String, Object> rent(CardContext ctx, Object lockerId, Object pin) {
        synchronized (card) {
            int id = lockerId(lockerId);
            LockerEntity locker = findLocker(id);
            String cardId = card.ensureCard(ctx);
            try {
                card.verifyPin(ctx, pin);
                card.balance(ctx);
                Long rentalId;
                try {
                    rentalId = workflow.reserveRent(id, cardId, now());
                } catch (IllegalArgumentException | IllegalStateException e) {
                    throw bad(e.getMessage());
                }
                Map<String, Object> balance =
                        card.payForRentalStart(ctx, locker.getRate(), rentalId);
                return m(
                        "opened",
                        true,
                        "lockerId",
                        id,
                        "charged",
                        locker.getRate(),
                        "balance",
                        balance.get("balance"));
            } catch (RuntimeException error) {
                quietLogout(ctx);
                throw error;
            }
        }
    }

    public synchronized Map<String, Object> retrieve(CardContext ctx, Object lockerId, Object pin) {
        synchronized (card) {
            int id = lockerId(lockerId);
            findLocker(id);
            String cardId = card.ensureCard(ctx);
            try {
                RentalEntity rental =
                        workflow.activeRental(id)
                                .orElseThrow(() -> bad("Tủ " + id + " đang trống."));
                if (!rental.getCardId().equals(cardId))
                    throw bad("Thẻ này không phải thẻ đã gửi đồ ở tủ " + id + ".");

                long minutes = elapsedMinutes(rental.getStartAt(), now());
                long billedHours = hours(minutes);
                long total = billedHours * rental.getHourlyRate();
                long due = Math.max(0, total - rental.getPaid());
                long paidBefore = rental.getPaid();
                Instant endAt = now();

                card.verifyPin(ctx, pin);
                card.balance(ctx);
                workflow.beginRetrieval(rental.getId(), cardId, endAt, minutes, billedHours, total);
                Map<String, Object> balance;
                if (due > 0) {
                    balance = card.payForRentalEnd(ctx, due, rental.getId());
                } else {
                    balance = card.balance(ctx);
                    workflow.completeRetrievalWithoutCharge(rental.getId());
                }
                return m(
                        "opened",
                        true,
                        "lockerId",
                        id,
                        "minutes",
                        minutes,
                        "hours",
                        billedHours,
                        "total",
                        total,
                        "paidBefore",
                        paidBefore,
                        "charged",
                        due,
                        "balance",
                        balance.get("balance"));
            } catch (RuntimeException error) {
                quietLogout(ctx);
                throw error;
            }
        }
    }

    private Map<String, Object> historyView(RentalEntity rental) {
        return m(
                "lockerId",
                rental.getLockerId(),
                "cardId",
                rental.getCardId(),
                "startAt",
                rental.getStartAt().toString(),
                "endAt",
                rental.getEndAt() == null ? null : rental.getEndAt().toString(),
                "minutes",
                rental.getMinutes(),
                "hours",
                rental.getHours(),
                "total",
                rental.getTotal());
    }

    private LockerEntity findLocker(int id) {
        return lockers.findById(id).orElseThrow(() -> bad("Không có tủ số " + id + "."));
    }

    private KioskSettingEntity setting() {
        return settings.findById((short) 1)
                .orElseThrow(
                        () -> new IllegalStateException("Thiếu cấu hình kiosk trong database."));
    }

    private long offsetMinutes() {
        return setting().getOffsetMinutes();
    }

    private Instant now() {
        return Instant.now().plus(offsetMinutes(), ChronoUnit.MINUTES);
    }

    private static long elapsedMinutes(Instant startAt, Instant now) {
        return Math.max(0, Duration.between(startAt, now).toMinutes());
    }

    static long hours(long minutes) {
        return Math.max(1, (minutes + 59) / 60);
    }

    private static int lockerId(Object value) {
        long number = num(value, "Số tủ");
        if (number < Integer.MIN_VALUE || number > Integer.MAX_VALUE)
            throw bad("Số tủ không hợp lệ.");
        return (int) number;
    }

    private static long num(Object value, String name) {
        try {
            return Long.parseLong(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            throw bad(name + " không hợp lệ.");
        }
    }

    private static CardException bad(String message) {
        return new CardException(message, 400, null, null);
    }

    private void quietLogout(CardContext ctx) {
        try {
            card.logout(ctx);
        } catch (Exception ignored) {
        }
    }

    private static Map<String, Object> m(Object... kv) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) map.put((String) kv[i], kv[i + 1]);
        return map;
    }
}
