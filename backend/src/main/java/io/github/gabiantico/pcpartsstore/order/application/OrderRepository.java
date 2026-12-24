package io.github.gabiantico.pcpartsstore.order.application;

import io.github.gabiantico.pcpartsstore.order.domain.Order;
import io.github.gabiantico.pcpartsstore.order.domain.OrderStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Where orders are kept. The infrastructure layer implements it (D-013). */
public interface OrderRepository {

    Optional<Order> find(UUID id);

    /** The order paid by this payment of the orchestrator. */
    Optional<Order> findByPayment(UUID paymentId);

    /** The order with this number, such as 1042 for PCPS-001042. */
    Optional<Order> findByNumber(long number);

    /** A page of orders, newest first: all of them, or those in one status. */
    OrderPage page(Optional<OrderStatus> status, int page, int size);

    /** A page of these orders, newest first. */
    OrderPage page(Collection<UUID> ids, int page, int size);

    /** The ids of up to {@code limit} orders in one of {@code statuses} that have not changed since {@code before}, oldest first. */
    List<UUID> waitingSince(Set<OrderStatus> statuses, Instant before, int limit);

    /** Notes that the store asked the orchestrator about the order's payment, so others are asked about first. */
    void askedAbout(UUID id, Instant at);

    /** Saves a new order. Fails if one with its id exists. */
    void add(Order order);

    /**
     * Saves an order's new status and payment. Fails if another transaction changed it since it was read: two
     * answers about one payment are never both applied.
     */
    void update(Order order);

    /** The next order number: 1, 2, 3… never twice. */
    long nextNumber();
}
