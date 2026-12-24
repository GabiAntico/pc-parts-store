package io.github.gabiantico.pcpartsstore.order.infrastructure;

import io.github.gabiantico.pcpartsstore.order.domain.OrderStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface OrderJpaRepository extends JpaRepository<OrderEntity, UUID> {

    /** The order with its lines, in one query. */
    @EntityGraph(attributePaths = "lines")
    Optional<OrderEntity> findWithLinesById(UUID id);

    @EntityGraph(attributePaths = "lines")
    Optional<OrderEntity> findWithLinesByPaymentId(UUID paymentId);

    @EntityGraph(attributePaths = "lines")
    Optional<OrderEntity> findWithLinesByNumber(long number);

    @Query("select o.id from OrderEntity o where o.status in :statuses and o.updatedAt < :before order by o.updatedAt")
    List<UUID> idsWaitingSince(Collection<OrderStatus> statuses, Instant before, Limit limit);

    @Query(value = "select nextval('order_numbers')", nativeQuery = true)
    long nextNumber();
}
