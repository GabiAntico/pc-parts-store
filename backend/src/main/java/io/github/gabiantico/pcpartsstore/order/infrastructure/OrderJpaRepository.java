package io.github.gabiantico.pcpartsstore.order.infrastructure;

import io.github.gabiantico.pcpartsstore.order.domain.OrderStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

interface OrderJpaRepository extends JpaRepository<OrderEntity, UUID> {

    /** The order with its lines, in one query. */
    @EntityGraph(attributePaths = "lines")
    Optional<OrderEntity> findWithLinesById(UUID id);

    @EntityGraph(attributePaths = "lines")
    Optional<OrderEntity> findWithLinesByPaymentId(UUID paymentId);

    @EntityGraph(attributePaths = "lines")
    Optional<OrderEntity> findWithLinesByNumber(long number);

    /** Their lines are read in the same transaction, in one more query for the whole page. */
    Page<OrderEntity> findByStatus(OrderStatus status, Pageable page);

    Page<OrderEntity> findByIdIn(Collection<UUID> ids, Pageable page);

    // The least recently asked about first, so orders that stay unanswered never keep newer ones waiting.
    @Query("""
            select o.id from OrderEntity o
            where o.status in :statuses and o.updatedAt < :before
              and (o.paymentAskedAt is null or o.paymentAskedAt < :before)
            order by o.paymentAskedAt nulls first, o.updatedAt""")
    List<UUID> idsWaitingSince(Collection<OrderStatus> statuses, Instant before, Limit limit);

    // Not through the entity: asking changes nothing in the order, so its version stays as it is.
    @Modifying
    @Transactional
    @Query(value = "update orders set payment_asked_at = :at where id = :id", nativeQuery = true)
    void askedAbout(UUID id, Instant at);

    @Query(value = "select nextval('order_numbers')", nativeQuery = true)
    long nextNumber();
}
