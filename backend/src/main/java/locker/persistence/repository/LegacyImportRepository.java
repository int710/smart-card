package locker.persistence.repository;

import locker.persistence.entity.LegacyImportEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LegacyImportRepository extends JpaRepository<LegacyImportEntity, String> {}
