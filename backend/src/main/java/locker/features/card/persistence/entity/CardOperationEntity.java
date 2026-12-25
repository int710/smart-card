package locker.features.card.persistence.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "card_operations")
public class CardOperationEntity {
    public enum Status {
        PENDING,
        SUCCEEDED,
        FAILED,
        UNKNOWN
    }

    @Id private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "card_id", nullable = false)
    private CardAccountEntity card;

    @Column(name = "operation_type", nullable = false, length = 32)
    private String operationType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Status status;

    private Long amount;

    @Column(name = "before_balance")
    private Long beforeBalance;

    @Column(name = "after_balance")
    private Long afterBalance;

    @Column(name = "before_revision")
    private Long beforeRevision;

    @Column(name = "after_revision")
    private Long afterRevision;

    @Column(name = "rental_id")
    private Long rentalId;

    @Column(length = 160)
    private String details;

    @Column(name = "error_status", length = 64)
    private String errorStatus;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    protected CardOperationEntity() {}

    public CardOperationEntity(
            UUID id,
            CardAccountEntity card,
            String operationType,
            Long amount,
            Long beforeBalance,
            Long beforeRevision,
            String details,
            Instant createdAt) {
        this.id = id;
        this.card = card;
        this.operationType = operationType;
        this.amount = amount;
        this.beforeBalance = beforeBalance;
        this.beforeRevision = beforeRevision;
        this.details = details;
        this.status = Status.PENDING;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public String getCardId() {
        return card.getCardId();
    }

    public String getOperationType() {
        return operationType;
    }

    public Status getStatus() {
        return status;
    }

    public Long getAmount() {
        return amount;
    }

    public Long getBeforeBalance() {
        return beforeBalance;
    }

    public Long getAfterBalance() {
        return afterBalance;
    }

    public Long getBeforeRevision() {
        return beforeRevision;
    }

    public Long getAfterRevision() {
        return afterRevision;
    }

    public Long getRentalId() {
        return rentalId;
    }

    public String getDetails() {
        return details;
    }

    public String getErrorStatus() {
        return errorStatus;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void succeed(Long afterBalance, Long afterRevision) {
        this.status = Status.SUCCEEDED;
        this.afterBalance = afterBalance;
        this.afterRevision = afterRevision;
        this.completedAt = Instant.now();
    }

    public void fail(String errorStatus) {
        this.status = Status.FAILED;
        this.errorStatus = errorStatus;
        this.completedAt = Instant.now();
    }

    public void markUnknown(String reason) {
        this.status = Status.UNKNOWN;
        this.errorStatus = reason;
        this.completedAt = Instant.now();
    }

    public void setRentalId(Long rentalId) {
        this.rentalId = rentalId;
    }
}
