package io.github.gabiantico.pcpartsstore.order.application;

import io.github.gabiantico.pcpartsstore.catalog.application.CatalogService;
import io.github.gabiantico.pcpartsstore.order.domain.Order;
import io.github.gabiantico.pcpartsstore.order.domain.OrderLine;
import io.github.gabiantico.pcpartsstore.order.domain.OrderStatus;
import io.github.gabiantico.pcpartsstore.payment.domain.PaymentStatus;
import io.github.gabiantico.pcpartsstore.shared.domain.Money;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Changes an order's payment in a transaction of its own, whoever learned about it: the checkout, a webhook,
 * the job that asks again or the back office (D-019, D-021, D-023). An order that fails or is cancelled gives its stock back in the same
 * transaction.
 */
@Component
class OrderPayments {

    /** The statuses whose stock goes back: no money is or will be taken. */
    private static final Set<OrderStatus> RELEASE_STOCK = Set.of(OrderStatus.PAYMENT_FAILED, OrderStatus.CANCELLED);

    private final OrderRepository orders;
    private final CatalogService catalog;
    private final TransactionTemplate transaction;

    OrderPayments(OrderRepository orders, CatalogService catalog, PlatformTransactionManager transactions) {
        this.orders = orders;
        this.catalog = catalog;
        this.transaction = new TransactionTemplate(transactions);
    }

    /**
     * Reads the order, lets {@code change} act on it, and saves what changed: its status, its payment, the last
     * event it applied.
     *
     * @throws org.springframework.dao.OptimisticLockingFailureException when another transaction changed the order
     *     since it was read: nothing is saved
     */
    <R> R change(UUID orderId, Function<Order, R> change) {
        return transaction.execute(status -> {
            var order = orders.find(orderId).orElseThrow();
            var before = State.of(order);
            var result = change.apply(order);
            var after = State.of(order);
            if (!after.equals(before)) {
                if (after.status() != before.status() && RELEASE_STOCK.contains(after.status())) {
                    catalog.returnStock(units(order.lines()));
                }
                orders.update(order);
            }
            return result;
        });
    }

    static Map<UUID, Integer> units(List<OrderLine> lines) {
        return lines.stream().collect(Collectors.toMap(OrderLine::productId, OrderLine::quantity, Integer::sum));
    }

    private record State(
            OrderStatus status,
            Optional<UUID> paymentId,
            Optional<PaymentStatus> paymentStatus,
            Optional<String> reason,
            Money refunded,
            int eventNumber) {

        static State of(Order order) {
            return new State(
                    order.status(),
                    order.paymentId(),
                    order.paymentStatus(),
                    order.paymentStatusReason(),
                    order.refunded(),
                    order.paymentEventNumber());
        }
    }
}
