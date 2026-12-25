package locker.features.card.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "card_accounts")
public class CardAccountEntity {
    @Id
    @Column(name = "card_id", length = 32)
    private String cardId;

    @Column(name = "chip_id", length = 64)
    private String chipId;

    public String getChipId() {
        return chipId;
    }

    public void setChipId(String value) {
        chipId = value;
    }

    @Column(name = "ma_nd", length = 16)
    private String maND;

    @Column(name = "ho_ten", length = 64)
    private String hoTen;

    @Column(name = "ngay_sinh", length = 10)
    private String ngaySinh;

    @Column(name = "que_quan", length = 64)
    private String queQuan;

    @Column(name = "issued_hometown", length = 64)
    private String issuedHometown;

    public String getIssuedHometown() {
        return issuedHometown;
    }

    public void setIssuedHometown(String value) {
        issuedHometown = value;
    }

    @Column(name = "photo_base64", columnDefinition = "text")
    private String photoBase64;

    private Long balance;

    @Column(name = "card_revision")
    private Long cardRevision;

    @Column(name = "last_seen_at")
    private Instant lastSeenAt;

    @Column(name = "last_synced_at")
    private Instant lastSyncedAt;

    @Column(name = "profile_code", length = 16)
    private String profileCode;

    public String getProfileCode() {
        return profileCode;
    }

    public void setProfileCode(String profileCode) {
        this.profileCode = profileCode;
    }

    @Column(name = "management_key", length = 32)
    private String managementKey;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "reported_unusable_at")
    private Instant reportedUnusableAt;

    public Instant getReportedUnusableAt() {
        return reportedUnusableAt;
    }

    public void setReportedUnusableAt(Instant value) {
        reportedUnusableAt = value;
    }

    public String getManagementKey() {
        return managementKey;
    }

    public void setManagementKey(String value) {
        managementKey = value;
    }

    public Instant getDeletedAt() {
        return deletedAt;
    }

    public void setDeletedAt(Instant value) {
        deletedAt = value;
    }

    @Column(name = "rsa_public_key", columnDefinition = "text")
    private String rsaPublicKey;

    @Column(name = "rsa_fingerprint", length = 64)
    private String rsaFingerprint;

    @Column(name = "crypto_protocol")
    private Integer cryptoProtocol;

    public String getRsaPublicKey() {
        return rsaPublicKey;
    }

    public void setRsaPublicKey(String value) {
        rsaPublicKey = value;
    }

    public String getRsaFingerprint() {
        return rsaFingerprint;
    }

    public void setRsaFingerprint(String value) {
        rsaFingerprint = value;
    }

    public Integer getCryptoProtocol() {
        return cryptoProtocol;
    }

    public void setCryptoProtocol(Integer value) {
        cryptoProtocol = value;
    }

    // Card issuance and lifecycle
    @Column(name = "lifecycle_status", length = 24)
    private String lifecycleStatus;

    @Column(name = "admin_lock_signature", length = 128)
    private String adminLockSignature;

    @Column(name = "assigned_username", length = 64)
    private String assignedUsername;

    @Column(name = "activation_otp", length = 16)
    private String defaultPin;

    @Column(name = "pin_salt", length = 64)
    private String pinSalt;

    @Column(name = "pin_hash", length = 128)
    private String pinHash;

    @Column(name = "failed_pin_attempts")
    private Integer failedPinAttempts;

    @Column(name = "pin_tries_remaining")
    private Integer pinTriesRemaining;

    @Column(name = "pin_created")
    private Boolean pinCreated;

    @Column(name = "pin_change_required")
    private Boolean pinChangeRequired;

    public Boolean getPinChangeRequired() {
        return pinChangeRequired;
    }

    public void setPinChangeRequired(Boolean value) {
        pinChangeRequired = value;
    }

    @Column(name = "pin_checked_at")
    private Instant pinCheckedAt;

    public Integer getPinTriesRemaining() {
        return pinTriesRemaining;
    }

    public void setPinTriesRemaining(Integer value) {
        pinTriesRemaining = value;
    }

    public Boolean getPinCreated() {
        return pinCreated;
    }

    public void setPinCreated(Boolean value) {
        pinCreated = value;
    }

    public Instant getPinCheckedAt() {
        return pinCheckedAt;
    }

    public void setPinCheckedAt(Instant value) {
        pinCheckedAt = value;
    }

    @Column(name = "phone", length = 32)
    private String phone;

    @Column(name = "email", length = 128)
    private String email;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "activated_at")
    private Instant activatedAt;

    @Column(name = "extended_updated_at")
    private Instant extendedUpdatedAt;

    protected CardAccountEntity() {}

    public CardAccountEntity(String cardId) {
        this.cardId = cardId;
    }

    public String getCardId() {
        return cardId;
    }

    public String getMaND() {
        return maND;
    }

    public void setMaND(String maND) {
        this.maND = maND;
    }

    public String getHoTen() {
        return hoTen;
    }

    public void setHoTen(String hoTen) {
        this.hoTen = hoTen;
    }

    public String getNgaySinh() {
        return ngaySinh;
    }

    public void setNgaySinh(String ngaySinh) {
        this.ngaySinh = ngaySinh;
    }

    public String getQueQuan() {
        return queQuan;
    }

    public void setQueQuan(String queQuan) {
        this.queQuan = queQuan;
    }

    public String getPhotoBase64() {
        return photoBase64;
    }

    public void setPhotoBase64(String photoBase64) {
        this.photoBase64 = photoBase64;
    }

    public Long getBalance() {
        return balance;
    }

    public void setBalance(Long balance) {
        this.balance = balance;
    }

    public Long getCardRevision() {
        return cardRevision;
    }

    public void setCardRevision(Long cardRevision) {
        this.cardRevision = cardRevision;
    }

    public Instant getLastSeenAt() {
        return lastSeenAt;
    }

    public void setLastSeenAt(Instant lastSeenAt) {
        this.lastSeenAt = lastSeenAt;
    }

    public Instant getLastSyncedAt() {
        return lastSyncedAt;
    }

    public void setLastSyncedAt(Instant lastSyncedAt) {
        this.lastSyncedAt = lastSyncedAt;
    }

    public String getLifecycleStatus() {
        return lifecycleStatus;
    }

    public void setLifecycleStatus(String lifecycleStatus) {
        this.lifecycleStatus = lifecycleStatus;
    }

    public String getAdminLockSignature() {
        return adminLockSignature;
    }

    public void setAdminLockSignature(String adminLockSignature) {
        this.adminLockSignature = adminLockSignature;
    }

    public String getAssignedUsername() {
        return assignedUsername;
    }

    public void setAssignedUsername(String assignedUsername) {
        this.assignedUsername = assignedUsername;
    }

    public String getDefaultPin() {
        return defaultPin;
    }

    public void setDefaultPin(String value) {
        defaultPin = value;
    }

    public String getPinSalt() {
        return pinSalt;
    }

    public void setPinSalt(String pinSalt) {
        this.pinSalt = pinSalt;
    }

    public String getPinHash() {
        return pinHash;
    }

    public void setPinHash(String pinHash) {
        this.pinHash = pinHash;
    }

    public Integer getFailedPinAttempts() {
        return failedPinAttempts;
    }

    public void setFailedPinAttempts(Integer failedPinAttempts) {
        this.failedPinAttempts = failedPinAttempts;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getActivatedAt() {
        return activatedAt;
    }

    public void setActivatedAt(Instant activatedAt) {
        this.activatedAt = activatedAt;
    }

    public Instant getExtendedUpdatedAt() {
        return extendedUpdatedAt;
    }

    public void setExtendedUpdatedAt(Instant extendedUpdatedAt) {
        this.extendedUpdatedAt = extendedUpdatedAt;
    }
}
