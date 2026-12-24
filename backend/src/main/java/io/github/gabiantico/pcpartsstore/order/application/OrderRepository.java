package io.github.gabiantico.pcpartsstore.order.application;

import io.github.gabiantico.pcpartsstore.order.domain.Order;
import java.util.Optional;
import java.util.UUID;

/** Where orders are kept. The infrastructure layer implements it (D-013). */
public interface OrderRepository {

    Optional<Order> find(UUID id);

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
