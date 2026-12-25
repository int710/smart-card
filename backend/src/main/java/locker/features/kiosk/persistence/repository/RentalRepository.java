package locker.features.kiosk.persistence.repository;

import jakarta.persistence.LockModeType;
import jakarta.persistence.criteria.Predicate;

import locker.features.kiosk.persistence.entity.RentalEntity;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RentalRepository
        extends JpaRepository<RentalEntity, Long>, JpaSpecificationExecutor<RentalEntity> {
    long countByStatus(RentalEntity.Status status);

    @Query(
            """
        select r from RentalEntity r
        where r.lockerId = :lockerId and r.status in :statuses
        order by r.createdAt desc
        """)
    Optional<RentalEntity> findOpenByLockerId(
            @Param("lockerId") Integer lockerId,
            @Param("statuses") Collection<RentalEntity.Status> statuses);

    @Query(
            """
        select count(r) from RentalEntity r
        where r.cardId = :cardId and r.status in :statuses
        """)
    long countOpenByCardId(
            @Param("cardId") String cardId,
            @Param("statuses") Collection<RentalEntity.Status> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from RentalEntity r where r.id = :id")
    Optional<RentalEntity> findByIdForUpdate(@Param("id") Long id);

    List<RentalEntity> findAllByStatusInOrderByLockerIdAsc(
            Collection<RentalEntity.Status> statuses);

    default Page<RentalEntity> search(
            RentalEntity.Status status, String cardId, Integer lockerId, Pageable pageable) {
        Specification<RentalEntity> filters =
                (root, query, builder) -> {
                    List<Predicate> predicates = new ArrayList<>();
                    if (status != null) predicates.add(builder.equal(root.get("status"), status));
                    if (cardId != null && !cardId.isBlank())
                        predicates.add(
                                builder.like(
                                        builder.lower(root.<String>get("cardId")),
                                        "%"
                                                + cardId.trim().toLowerCase(java.util.Locale.ROOT)
                                                + "%"));
                    if (lockerId != null)
                        predicates.add(builder.equal(root.get("lockerId"), lockerId));
                    return builder.and(predicates.toArray(Predicate[]::new));
                };
        return findAll(filters, pageable);
    }
}
