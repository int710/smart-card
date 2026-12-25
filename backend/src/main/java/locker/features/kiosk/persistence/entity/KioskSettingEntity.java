package locker.features.kiosk.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "kiosk_settings")
public class KioskSettingEntity {
    @Id private Short id;

    @Column(name = "offset_minutes", nullable = false)
    private long offsetMinutes;

    protected KioskSettingEntity() {}

    public Short getId() {
        return id;
    }

    public long getOffsetMinutes() {
        return offsetMinutes;
    }

    public void setOffsetMinutes(long offsetMinutes) {
        this.offsetMinutes = offsetMinutes;
    }
}
