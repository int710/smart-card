package locker.features.card.persistence.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "card_snapshots")
public class CardSnapshotEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "card_id", nullable = false)
    private CardAccountEntity card;

    @Column(name = "ma_nd", length = 16)
    private String maND;

    @Column(name = "ho_ten", length = 64)
    private String hoTen;

    @Column(name = "ngay_sinh", length = 10)
    private String ngaySinh;

    @Column(name = "que_quan", length = 64)
    private String queQuan;

    @Column(name = "photo_base64", columnDefinition = "text")
    private String photoBase64;

    private Long balance;

    @Column(name = "card_revision")
    private Long cardRevision;

    @Column(name = "captured_at", nullable = false)
    private Instant capturedAt;

    protected CardSnapshotEntity() {}

    public CardSnapshotEntity(
            CardAccountEntity card,
            String maND,
            String hoTen,
            String ngaySinh,
            String queQuan,
            String photoBase64,
            Long balance,
            Long cardRevision,
            Instant capturedAt) {
        this.card = card;
        this.maND = maND;
        this.hoTen = hoTen;
        this.ngaySinh = ngaySinh;
        this.queQuan = queQuan;
        this.photoBase64 = photoBase64;
        this.balance = balance;
        this.cardRevision = cardRevision;
        this.capturedAt = capturedAt;
    }

    public Long getId() {
        return id;
    }

    public String getMaND() {
        return maND;
    }

    public String getHoTen() {
        return hoTen;
    }

    public String getNgaySinh() {
        return ngaySinh;
    }

    public String getQueQuan() {
        return queQuan;
    }

    public String getPhotoBase64() {
        return photoBase64;
    }

    public Long getBalance() {
        return balance;
    }

    public Long getCardRevision() {
        return cardRevision;
    }

    public Instant getCapturedAt() {
        return capturedAt;
    }
}
