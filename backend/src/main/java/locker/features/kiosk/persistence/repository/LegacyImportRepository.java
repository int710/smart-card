package locker.features.kiosk.persistence.repository;

import locker.features.kiosk.persistence.entity.LegacyImportEntity;

import org.springframework.data.jpa.repository.JpaRepository;

public interface LegacyImportRepository extends JpaRepository<LegacyImportEntity, String> {}
