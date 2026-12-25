package locker.features.kiosk.persistence.repository;

import jakarta.persistence.LockModeType;

import locker.features.kiosk.persistence.entity.LockerEntity;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface LockerRepository extends JpaRepository<LockerEntity, Integer> {
    List<LockerEntity> findAllByOrderByIdAsc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from LockerEntity l where l.id = :id")
    Optional<LockerEntity> findByIdForUpdate(@Param("id") Integer id);
}
