package locker.features.card.persistence.repository;

import locker.features.card.persistence.entity.CardOperationEntity;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CardOperationRepository extends JpaRepository<CardOperationEntity, UUID> {
    Page<CardOperationEntity> findByCard_CardIdOrderByCreatedAtDesc(
            String cardId, Pageable pageable);

    List<CardOperationEntity> findByCard_CardIdAndStatusOrderByCreatedAtAsc(
            String cardId, CardOperationEntity.Status status);
}
