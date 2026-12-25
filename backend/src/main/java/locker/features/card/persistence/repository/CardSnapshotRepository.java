package locker.features.card.persistence.repository;

import locker.features.card.persistence.entity.CardSnapshotEntity;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CardSnapshotRepository extends JpaRepository<CardSnapshotEntity, Long> {
    Page<CardSnapshotEntity> findByCard_CardIdOrderByCapturedAtDesc(
            String cardId, Pageable pageable);
}
