package locker.features.admin.api;

import static locker.features.kiosk.persistence.entity.RentalEntity.Status.*;

import locker.features.card.application.CardArchiveService;
import locker.features.card.application.CardPinStatus;
import locker.features.card.application.SmartCardService;
import locker.features.card.persistence.entity.CardAccountEntity;
import locker.features.card.persistence.entity.CardOperationEntity;
import locker.features.card.persistence.entity.CardSnapshotEntity;
import locker.features.kiosk.application.RentalWorkflowService;
import locker.features.kiosk.persistence.entity.RentalEntity;
import locker.features.kiosk.persistence.repository.LockerRepository;
import locker.features.kiosk.persistence.repository.RentalRepository;
import locker.shared.api.ApiResponseService;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final LockerRepository lockers;
    private final RentalRepository rentals;
    private final RentalWorkflowService rentalWorkflow;
    private final CardArchiveService archive;
    private final SmartCardService card;
    private final ApiResponseService api;

    public AdminController(
            LockerRepository lockers,
            RentalRepository rentals,
            RentalWorkflowService rentalWorkflow,
            CardArchiveService archive,
            SmartCardService card,
            ApiResponseService api) {
        this.lockers = lockers;
        this.rentals = rentals;
        this.rentalWorkflow = rentalWorkflow;
        this.archive = archive;
        this.card = card;
        this.api = api;
    }

    @GetMapping("/summary")
    public Map<String, Object> summary() {
        return m(
                "lockers",
                lockers.count(),
                "activeRentals",
                rentals.countByStatus(ACTIVE),
                "pendingRentals",
                rentals.countByStatus(PAYMENT_PENDING) + rentals.countByStatus(RETRIEVAL_PENDING),
                "cards",
                archive.searchCards(null, PageRequest.of(0, 1)).getTotalElements());
    }

    @GetMapping("/lockers")
    public List<Map<String, Object>> lockers() {
        return lockers.findAllByOrderByIdAsc().stream()
                .map(
                        locker ->
                                m(
                                        "id",
                                        locker.getId(),
                                        "size",
                                        locker.getSize(),
                                        "rate",
                                        locker.getRate()))
                .toList();
    }

    @PutMapping("/lockers/{id}")
    public Map<String, Object> updateLocker(
            @PathVariable int id, @RequestBody Map<String, Object> body) {
        Object rawSize = body.get("size");
        Object rawRate = body.get("rate");
        if (!(rawSize instanceof String size) || !List.of("S", "M", "L").contains(size))
            throw new IllegalArgumentException("Cỡ tủ phải là S, M hoặc L.");
        long rate;
        try {
            rate = Long.parseLong(String.valueOf(rawRate).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Giá thuê không hợp lệ.");
        }
        if (rate < 1 || rate > 1_000_000_000L)
            throw new IllegalArgumentException("Giá thuê phải từ 1 đến 1.000.000.000 đồng.");
        rentalWorkflow.setLocker(id, size, rate);
        return m("ok", true, "id", id, "size", size, "rate", rate);
    }

    @GetMapping("/rentals")
    public Map<String, Object> rentalHistory(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String cardId,
            @RequestParam(required = false) Integer lockerId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        RentalEntity.Status parsedStatus = parseStatus(status);
        Pageable pageable = pageable(page, size, "startAt", "id");
        Page<RentalEntity> result = rentals.search(parsedStatus, clean(cardId), lockerId, pageable);
        return pageResult(result.map(this::rentalMap));
    }

    @GetMapping("/cards")
    public Map<String, Object> cards(
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<CardAccountEntity> result =
                archive.searchCards(clean(query), pageable(page, size, "lastSeenAt", "cardId"));
        return pageResult(result.map(this::cardSummaryMap));
    }

    @GetMapping("/cards/{cardId}")
    public Map<String, Object> cardDetail(
            @PathVariable String cardId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        CardAccountEntity account = archive.getCard(cardId);
        Page<CardSnapshotEntity> snapshots =
                archive.snapshots(cardId, pageable(page, size, "capturedAt", "id"));
        Page<CardOperationEntity> operations =
                archive.operations(cardId, pageable(page, size, "createdAt", "id"));
        return m(
                "card",
                cardMap(account),
                "snapshots",
                pageResult(snapshots.map(this::snapshotMap)),
                "operations",
                pageResult(operations.map(this::operationMap)));
    }

    @PostMapping("/cards/sync-connected")
    public ResponseEntity<Map<String, Object>> syncConnectedCard(
            @RequestBody Map<String, Object> body) {
        locker.features.card.domain.CardInput.onlyFields(body, java.util.Set.of());
        return api.run(true, card::syncArchive);
    }

    private Map<String, Object> rentalMap(RentalEntity rental) {
        return m(
                "id",
                rental.getId(),
                "lockerId",
                rental.getLockerId(),
                "cardId",
                rental.getCardId(),
                "status",
                rental.getStatus().name(),
                "startAt",
                rental.getStartAt(),
                "endAt",
                rental.getEndAt(),
                "hourlyRate",
                rental.getHourlyRate(),
                "paid",
                rental.getPaid(),
                "minutes",
                rental.getMinutes(),
                "hours",
                rental.getHours(),
                "total",
                rental.getTotal());
    }

    private Map<String, Object> cardMap(CardAccountEntity account) {
        Map<String, Object> value =
                m(
                        "cardId",
                        account.getCardId(),
                        "maND",
                        account.getMaND(),
                        "hoten",
                        account.getHoTen(),
                        "ngaysinh",
                        account.getNgaySinh(),
                        "quequan",
                        account.getQueQuan(),
                        "phone",
                        account.getPhone(),
                        "email",
                        account.getEmail(),
                        "anh",
                        account.getPhotoBase64(),
                        "balance",
                        account.getBalance(),
                        "cardRevision",
                        account.getCardRevision(),
                        "lastSeenAt",
                        account.getLastSeenAt(),
                        "lastSyncedAt",
                        account.getLastSyncedAt());
        value.putAll(CardPinStatus.view(account));
        return value;
    }

    private Map<String, Object> cardSummaryMap(CardAccountEntity account) {
        Map<String, Object> value =
                m(
                        "cardId",
                        account.getCardId(),
                        "maND",
                        account.getMaND(),
                        "hoten",
                        account.getHoTen(),
                        "balance",
                        account.getBalance(),
                        "cardRevision",
                        account.getCardRevision(),
                        "lastSeenAt",
                        account.getLastSeenAt(),
                        "lastSyncedAt",
                        account.getLastSyncedAt());
        value.putAll(CardPinStatus.view(account));
        return value;
    }

    private Map<String, Object> snapshotMap(CardSnapshotEntity snapshot) {
        return m(
                "id",
                snapshot.getId(),
                "maND",
                snapshot.getMaND(),
                "hoten",
                snapshot.getHoTen(),
                "ngaysinh",
                snapshot.getNgaySinh(),
                "quequan",
                snapshot.getQueQuan(),
                "anh",
                snapshot.getPhotoBase64(),
                "balance",
                snapshot.getBalance(),
                "cardRevision",
                snapshot.getCardRevision(),
                "capturedAt",
                snapshot.getCapturedAt());
    }

    private Map<String, Object> operationMap(CardOperationEntity operation) {
        return m(
                "id",
                operation.getId(),
                "type",
                operation.getOperationType(),
                "status",
                operation.getStatus().name(),
                "amount",
                operation.getAmount(),
                "beforeBalance",
                operation.getBeforeBalance(),
                "afterBalance",
                operation.getAfterBalance(),
                "beforeRevision",
                operation.getBeforeRevision(),
                "afterRevision",
                operation.getAfterRevision(),
                "details",
                operation.getDetails(),
                "errorStatus",
                operation.getErrorStatus(),
                "createdAt",
                operation.getCreatedAt(),
                "completedAt",
                operation.getCompletedAt());
    }

    private static RentalEntity.Status parseStatus(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return RentalEntity.Status.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Trạng thái thuê không hợp lệ.");
        }
    }

    private static Pageable pageable(int page, int size, String sort, String tieBreaker) {
        if (page < 0 || size < 1 || size > 100)
            throw new IllegalArgumentException("Trang phải không âm và kích thước từ 1 đến 100.");
        Sort ordering = Sort.by(Sort.Direction.DESC, sort);
        if (!sort.equals(tieBreaker))
            ordering = ordering.and(Sort.by(Sort.Direction.DESC, tieBreaker));
        return PageRequest.of(page, size, ordering);
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static Map<String, Object> pageResult(Page<?> page) {
        return m(
                "content",
                page.getContent(),
                "page",
                page.getNumber(),
                "size",
                page.getSize(),
                "totalElements",
                page.getTotalElements(),
                "totalPages",
                page.getTotalPages());
    }

    private static Map<String, Object> m(Object... kv) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) map.put((String) kv[i], kv[i + 1]);
        return map;
    }
}
