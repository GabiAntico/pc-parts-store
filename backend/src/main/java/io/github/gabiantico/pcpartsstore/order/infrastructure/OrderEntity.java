package io.github.gabiantico.pcpartsstore.order.infrastructure;

import io.github.gabiantico.pcpartsstore.order.domain.Customer;
import io.github.gabiantico.pcpartsstore.order.domain.Order;
import io.github.gabiantico.pcpartsstore.order.domain.OrderStatus;
import io.github.gabiantico.pcpartsstore.order.domain.ShippingAddress;
import io.github.gabiantico.pcpartsstore.payment.domain.PaymentStatus;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "orders")
class OrderEntity {

    @Id
    private UUID id;

    private long number;

    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    @Column(name = "customer_name")
    private String customerName;

    @Column(name = "customer_email")
    private String customerEmail;

    @Column(name = "address_line1")
    private String addressLine1;

    @Column(name = "address_line2")
    private String addressLine2;

    private String city;

    private String province;

    @Column(name = "postal_code")
    private String postalCode;

    @Column(name = "total_amount")
    private long totalAmount;

    private String currency;

    @Column(name = "payment_method_token")
    private String paymentMethodToken;

    @Column(name = "payment_id")
    private UUID paymentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status")
    private PaymentStatus paymentStatus;

    @Column(name = "payment_status_reason")
    private String paymentStatusReason;

    @Column(name = "refunded_amount")
    private long refundedAmount;

    @Column(name = "payment_event_number")
    private int paymentEventNumber;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    // Written only by the job that asks again (OrderJpaRepository.askedAbout), never by saving the order.
    @Column(name = "payment_asked_at", insertable = false, updatable = false)
    private Instant paymentAskedAt;

    // A wrapper, null until saved: Spring Data then inserts a new order instead of merging it over one with its id.
    @Version
    private Long version;

    @ElementCollection
    @CollectionTable(name = "order_lines", joinColumns = @JoinColumn(name = "order_id"))
    @OrderColumn(name = "position")
    private List<OrderLineEmbeddable> lines = new ArrayList<>();

    protected OrderEntity() {}

    OrderEntity(Order order) {
        id = order.id();
        number = order.number();
        customerName = order.customer().name();
        customerEmail = order.customer().email();
        addressLine1 = order.shippingAddress().line1();
        addressLine2 = order.shippingAddress().line2();
        city = order.shippingAddress().city();
        province = order.shippingAddress().province();
        postalCode = order.shippingAddress().postalCode();
        totalAmount = order.total().amount();
        currency = order.total().currency();
        paymentMethodToken = order.paymentMethodToken();
        createdAt = order.createdAt();
        order.lines().forEach(line -> lines.add(new OrderLineEmbeddable(line)));
        update(order);
    }

    /** Copies what can change: the status and the payment. */
    void update(Order order) {
        status = order.status();
        paymentId = order.paymentId().orElse(null);
        paymentStatus = order.paymentStatus().orElse(null);
        paymentStatusReason = order.paymentStatusReason().orElse(null);
        refundedAmount = order.refunded().amount();
        paymentEventNumber = order.paymentEventNumber();
        updatedAt = order.updatedAt();
    }

    Order toDomain() {
        return Order.restore(
                id,
                number,
                new Customer(customerName, customerEmail),
                new ShippingAddress(addressLine1, addressLine2, city, province, postalCode),
                lines.stream().map(line -> line.toDomain(currency)).toList(),
                paymentMethodToken,
                createdAt,
                status,
                paymentId,
                paymentStatus,
                paymentStatusReason,
                refundedAmount,
                paymentEventNumber,
                updatedAt);
    }
}
