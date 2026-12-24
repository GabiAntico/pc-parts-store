package io.github.gabiantico.pcpartsstore.order.domain;

import io.github.gabiantico.pcpartsstore.payment.domain.PaymentStatus;
import io.github.gabiantico.pcpartsstore.shared.domain.Money;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * A customer's order and its one payment (D-019). Its status follows the payment's and only moves forward
 * (docs/PRODUCT.md, "Order lifecycle").
 */
public final class Order {

    private final UUID id;
    private final long number;
    private final Customer customer;
    private final ShippingAddress shippingAddress;
    private final List<OrderLine> lines;
    private final Money total;
    private final String paymentMethodToken;
    private final Instant createdAt;
    private OrderStatus status;
    private UUID paymentId;
    private PaymentStatus paymentStatus;
    private String paymentStatusReason;
    private Instant updatedAt;

    private Order(
            UUID id,
            long number,
            Customer customer,
            ShippingAddress shippingAddress,
            List<OrderLine> lines,
            String paymentMethodToken,
            Instant createdAt) {
        this.id = Objects.requireNonNull(id);
        this.number = number;
        this.customer = Objects.requireNonNull(customer);
        this.shippingAddress = Objects.requireNonNull(shippingAddress);
        this.lines = List.copyOf(lines);
        this.paymentMethodToken = Objects.requireNonNull(paymentMethodToken);
        this.createdAt = Objects.requireNonNull(createdAt);
        if (this.lines.isEmpty()) {
            throw new IllegalArgumentException("An order has at least one line");
        }
        var currency = this.lines.getFirst().unitPrice().currency();
        this.total = this.lines.stream().map(OrderLine::total).reduce(Money.zero(currency), Money::plus);
        this.status = OrderStatus.AWAITING_PAYMENT;
        this.updatedAt = createdAt;
    }

    /** A new order, awaiting its payment. */
    public static Order place(
            UUID id,
            long number,
            Customer customer,
            ShippingAddress shippingAddress,
            List<OrderLine> lines,
            String paymentMethodToken,
            Instant now) {
        return new Order(id, number, customer, shippingAddress, lines, paymentMethodToken, now);
    }

    /** An order as it was saved. */
    public static Order restore(
            UUID id,
            long number,
            Customer customer,
            ShippingAddress shippingAddress,
            List<OrderLine> lines,
            String paymentMethodToken,
            Instant createdAt,
            OrderStatus status,
            UUID paymentId,
            PaymentStatus paymentStatus,
            String paymentStatusReason,
            Instant updatedAt) {
        var order = new Order(id, number, customer, shippingAddress, lines, paymentMethodToken, createdAt);
        order.status = Objects.requireNonNull(status);
        order.paymentId = paymentId;
        order.paymentStatus = paymentStatus;
        order.paymentStatusReason = paymentStatusReason;
        order.updatedAt = Objects.requireNonNull(updatedAt);
        return order;
    }

    /**
     * Applies what the orchestrator says about the order's payment. A status the order cannot move to, such as an
     * older one arriving late, changes nothing.
     *
     * @return whether the order changed
     * @throws IllegalStateException for another payment than the order's: an order has one payment
     */
    public boolean paymentAnswered(UUID paymentId, PaymentStatus status, String reason, Instant now) {
        if (this.paymentId != null && !this.paymentId.equals(paymentId)) {
            throw new IllegalStateException("Order " + id + " is paid by " + this.paymentId + ", not " + paymentId);
        }
        var next = OrderStatus.forPayment(status);
        if (next.isEmpty() || !this.status.canMoveTo(next.get())) {
            return false;
        }
        this.status = next.get();
        this.paymentId = paymentId;
        this.paymentStatus = status;
        this.paymentStatusReason = reason;
        this.updatedAt = now;
        return true;
    }

    /**
     * The orchestrator refused to create the order's payment, so there is none: the order failed. Only an order
     * still awaiting its payment can be refused.
     *
     * @return whether the order changed
     */
    public boolean paymentRefused(String reason, Instant now) {
        if (status != OrderStatus.AWAITING_PAYMENT || paymentId != null) {
            return false;
        }
        status = OrderStatus.PAYMENT_FAILED;
        paymentStatusReason = reason;
        updatedAt = now;
        return true;
    }

    /** Whether {@code lines} (slug and quantity, in order) and the rest are what this order was placed with. */
    public boolean placedWith(
            List<ProductQuantity> lines,
            Customer customer,
            ShippingAddress shippingAddress,
            String paymentMethodToken) {
        var placed = this.lines.stream()
                .map(line -> new ProductQuantity(line.productSlug(), line.quantity()))
                .toList();
        return placed.equals(lines)
                && this.customer.equals(customer)
                && this.shippingAddress.equals(shippingAddress)
                && this.paymentMethodToken.equals(paymentMethodToken);
    }

    /** How the orchestrator's panel names the order, such as {@code PCPS-001042}: the payment's reference. */
    public String reference() {
        return "PCPS-%06d".formatted(number);
    }

    /** The same on every try of the order's payment, so a retry never charges twice (D-011). */
    public String idempotencyKey() {
        return "order-" + id;
    }

    public UUID id() {
        return id;
    }

    public long number() {
        return number;
    }

    public OrderStatus status() {
        return status;
    }

    public Customer customer() {
        return customer;
    }

    public ShippingAddress shippingAddress() {
        return shippingAddress;
    }

    public List<OrderLine> lines() {
        return lines;
    }

    public Money total() {
        return total;
    }

    public String paymentMethodToken() {
        return paymentMethodToken;
    }

    public Optional<UUID> paymentId() {
        return Optional.ofNullable(paymentId);
    }

    public Optional<PaymentStatus> paymentStatus() {
        return Optional.ofNullable(paymentStatus);
    }

    public Optional<String> paymentStatusReason() {
        return Optional.ofNullable(paymentStatusReason);
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }

    /** A product, by slug, and how many units of it. */
    public record ProductQuantity(String productSlug, int quantity) {}
}
