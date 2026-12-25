package locker.features.card.persistence.repository;

import jakarta.persistence.criteria.Predicate;

import locker.features.card.persistence.entity.CardAccountEntity;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public interface CardAccountRepository
        extends JpaRepository<CardAccountEntity, String>,
                JpaSpecificationExecutor<CardAccountEntity> {
    default Page<CardAccountEntity> search(String query, Pageable pageable) {
        String normalized = query == null ? null : query.trim().toLowerCase(Locale.ROOT);
        Specification<CardAccountEntity> filters =
                (root, criteriaQuery, builder) -> {
                    if (normalized == null || normalized.isEmpty()) return builder.conjunction();
                    String pattern = "%" + normalized + "%";
                    List<Predicate> matches = new ArrayList<>();
                    matches.add(builder.like(builder.lower(root.<String>get("cardId")), pattern));
                    matches.add(builder.like(builder.lower(root.<String>get("hoTen")), pattern));
                    matches.add(builder.like(builder.lower(root.<String>get("maND")), pattern));
                    return builder.or(matches.toArray(Predicate[]::new));
                };
        return findAll(filters, pageable);
    }

    List<CardAccountEntity> findAllByOrderByLastSeenAtDescCardIdAsc();

    List<CardAccountEntity> findByProfileCodeOrderByCreatedAtDesc(String profileCode);

    java.util.Optional<CardAccountEntity> findByChipId(String chipId);
}
