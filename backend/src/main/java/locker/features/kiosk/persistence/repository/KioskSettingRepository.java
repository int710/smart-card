package locker.features.kiosk.persistence.repository;

import locker.features.kiosk.persistence.entity.KioskSettingEntity;

import org.springframework.data.jpa.repository.JpaRepository;

public interface KioskSettingRepository extends JpaRepository<KioskSettingEntity, Short> {}
