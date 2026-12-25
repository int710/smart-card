package locker.features.kiosk.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "lockers")
public class LockerEntity {
    @Id private Integer id;

    @Column(name = "size_code", nullable = false, length = 1)
    private String size;

    @Column(name = "hourly_rate", nullable = false)
    private long rate;

    protected LockerEntity() {}

    public LockerEntity(Integer id, String size, long rate) {
        this.id = id;
        this.size = size;
        this.rate = rate;
    }

    public Integer getId() {
        return id;
    }

    public String getSize() {
        return size;
    }

    public void setSize(String size) {
        this.size = size;
    }

    public long getRate() {
        return rate;
    }

    public void setRate(long rate) {
        this.rate = rate;
    }
}
