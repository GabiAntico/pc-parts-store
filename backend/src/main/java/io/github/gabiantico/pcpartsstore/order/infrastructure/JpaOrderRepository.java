package io.github.gabiantico.pcpartsstore.order.infrastructure;

import io.github.gabiantico.pcpartsstore.order.application.OrderRepository;
import io.github.gabiantico.pcpartsstore.order.domain.Order;
import io.github.gabiantico.pcpartsstore.order.domain.OrderStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;

@Repository
class JpaOrderRepository implements OrderRepository {

    private final OrderJpaRepository orders;

    JpaOrderRepository(OrderJpaRepository orders) {
        this.orders = orders;
    }

    @Override
    public Optional<Order> find(UUID id) {
        return orders.findWithLinesById(id).map(OrderEntity::toDomain);
    }

    @Override
    public Optional<Order> findByPayment(UUID paymentId) {
        return orders.findWithLinesByPaymentId(paymentId).map(OrderEntity::toDomain);
    }

    @Override
    public Optional<Order> findByNumber(long number) {
        return orders.findWithLinesByNumber(number).map(OrderEntity::toDomain);
    }

    @Override
    public List<UUID> waitingSince(Set<OrderStatus> statuses, Instant before, int limit) {
        return orders.idsWaitingSince(statuses, before, Limit.of(limit));
    }

    @Override
    public void askedAbout(UUID id, Instant at) {
        orders.askedAbout(id, at);
    }

    @Override
    public void add(Order order) {
        // persist, not merge: an order with this id already saved fails instead of being overwritten.
        orders.saveAndFlush(new OrderEntity(order));
    }

    @Override
    public void update(Order order) {
        // Read in this transaction already, so the version it was read at is the one checked on commit.
        var entity = orders.findWithLinesById(order.id()).orElseThrow();
        entity.update(order);
    }

    @Override
    public long nextNumber() {
        return orders.nextNumber();
    }
}
