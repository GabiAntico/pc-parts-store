package io.github.gabiantico.pcpartsstore.order.web;

import io.github.gabiantico.pcpartsstore.order.domain.Order;
import io.github.gabiantico.pcpartsstore.order.domain.OrderLine;
import io.github.gabiantico.pcpartsstore.payment.domain.Card;
import io.github.gabiantico.pcpartsstore.payment.domain.MercadoPagoCard;
import io.github.gabiantico.pcpartsstore.payment.domain.TestCard;
import io.github.gabiantico.pcpartsstore.shared.domain.Language;
import io.github.gabiantico.pcpartsstore.shared.web.MoneyResponse;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * An order as its customer sees it.
 *
 * @param number the order's number for people, such as PCPS-001001: the payment's reference in the orchestrator
 * @param status awaiting_payment, payment_pending, paid, payment_failed, shipped, cancelled, partially_refunded
 *     or refunded
 * @param refunded everything given back so far
 * @param testCard the test card it is paid with, or null
 * @param mercadoPago the card from Mercado Pago's form it is paid with, or null. Its token is never given back
 * @param payment null until the orchestrator answers; its status is {@code refused} when it created no payment
 */
record OrderResponse(
        UUID id,
        String number,
        String status,
        CustomerResponse customer,
        AddressResponse shippingAddress,
        List<LineResponse> lines,
        MoneyResponse total,
        MoneyResponse refunded,
        TestCardResponse testCard,
        MercadoPagoResponse mercadoPago,
        PaymentResponse payment,
        Instant createdAt) {

    static final String REFUSED = "refused";

    static OrderResponse from(Order order, Language language) {
        var reason = order.paymentStatusReason().orElse(null);
        var card = Card.byToken(order.paymentMethodToken()).orElse(null);
        var payment = order.paymentStatus()
                .map(status -> new PaymentResponse(snake(status.name()), reason))
                // No payment, but a reason: the orchestrator refused to create one.
                .orElse(reason == null ? null : new PaymentResponse(REFUSED, reason));
        return new OrderResponse(
                order.id(),
                order.reference(),
                snake(order.status().name()),
                new CustomerResponse(order.customer().name(), order.customer().email()),
                new AddressResponse(
                        order.shippingAddress().line1(),
                        order.shippingAddress().line2(),
                        order.shippingAddress().city(),
                        order.shippingAddress().province(),
                        order.shippingAddress().postalCode()),
                order.lines().stream().map(LineResponse::from).toList(),
                MoneyResponse.from(order.total()),
                MoneyResponse.from(order.refunded()),
                card instanceof TestCard test
                        ? new TestCardResponse(test.id(), test.label().in(language))
                        : null,
                card instanceof MercadoPagoCard entered ? new MercadoPagoResponse(entered.brand()) : null,
                payment,
                order.createdAt());
    }

    private static String snake(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    record CustomerResponse(String name, String email) {}

    record AddressResponse(String line1, String line2, String city, String province, String postalCode) {}

    record LineResponse(
            String slug, String name, String brand, MoneyResponse unitPrice, int quantity, MoneyResponse total) {
        static LineResponse from(OrderLine line) {
            return new LineResponse(
                    line.productSlug(),
                    line.productName(),
                    line.productBrand(),
                    MoneyResponse.from(line.unitPrice()),
                    line.quantity(),
                    MoneyResponse.from(line.total()));
        }
    }

    record TestCardResponse(String id, String label) {}

    /** @param brand as Mercado Pago names it, such as visa or master */
    record MercadoPagoResponse(String brand) {}

    /**
     * @param status the payment's status in the orchestrator, in lowercase, or {@code refused}
     * @param reason why it is declined, failed, unknown or refused, such as insufficient_funds
     */
    record PaymentResponse(String status, String reason) {}
}
