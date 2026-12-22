package locker.persistence.repository;

import locker.persistence.entity.KioskSettingEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface KioskSettingRepository extends JpaRepository<KioskSettingEntity, Short> {}
