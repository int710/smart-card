package locker.features.kiosk.persistence.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "rentals")
public class RentalEntity {
    public enum Status {
        PAYMENT_PENDING,
        ACTIVE,
        RETRIEVAL_PENDING,
        COMPLETED,
        CANCELLED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "locker_id", nullable = false)
    private Integer lockerId;

    @Column(name = "card_id", nullable = false, length = 32)
    private String cardId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private Status status;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at")
    private Instant endAt;

    @Column(name = "hourly_rate", nullable = false)
    private long hourlyRate;

    @Column(nullable = false)
    private long paid;

    private Long minutes;
    private Long hours;
    private Long total;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected RentalEntity() {}

    public RentalEntity(
            Integer lockerId,
            String cardId,
            Instant startAt,
            long hourlyRate,
            long paid,
            Status status) {
        this.lockerId = lockerId;
        this.cardId = cardId;
        this.startAt = startAt;
        this.hourlyRate = hourlyRate;
        this.paid = paid;
        this.status = status;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Integer getLockerId() {
        return lockerId;
    }

    public String getCardId() {
        return cardId;
    }

    public Status getStatus() {
        return status;
    }

    public Instant getStartAt() {
        return startAt;
    }

    public Instant getEndAt() {
        return endAt;
    }

    public long getHourlyRate() {
        return hourlyRate;
    }

    public long getPaid() {
        return paid;
    }

    public Long getMinutes() {
        return minutes;
    }

    public Long getHours() {
        return hours;
    }

    public Long getTotal() {
        return total;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void activate(long paid) {
        this.status = Status.ACTIVE;
        this.paid = paid;
    }

    public void beginRetrieval(Instant endAt, long minutes, long hours, long total) {
        this.status = Status.RETRIEVAL_PENDING;
        this.endAt = endAt;
        this.minutes = minutes;
        this.hours = hours;
        this.total = total;
    }

    public void finishRetrieval(long finalPaid) {
        this.status = Status.COMPLETED;
        this.paid = finalPaid;
    }

    public void restoreActive() {
        this.status = Status.ACTIVE;
        this.endAt = null;
        this.minutes = null;
        this.hours = null;
        this.total = null;
    }

    public void cancel() {
        this.status = Status.CANCELLED;
        this.endAt = Instant.now();
    }

    public void complete(Instant endAt, long minutes, long hours, long total, long finalPaid) {
        this.status = Status.COMPLETED;
        this.endAt = endAt;
        this.minutes = minutes;
        this.hours = hours;
        this.total = total;
        this.paid = finalPaid;
    }
}
