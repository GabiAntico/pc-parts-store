package io.github.gabiantico.pcpartsstore.order.application;

import io.github.gabiantico.pcpartsstore.cart.domain.CartLine;
import io.github.gabiantico.pcpartsstore.order.domain.Customer;
import io.github.gabiantico.pcpartsstore.order.domain.ShippingAddress;
import io.github.gabiantico.pcpartsstore.payment.domain.Card;
import java.util.List;
import java.util.UUID;

/**
 * A checkout. The browser chooses {@code orderId} when the checkout page opens, so sending it again (a double click,
 * a retry after a timeout) is the same order, never a second one (D-019).
 */
public record PlaceOrderCommand(
        UUID orderId, Customer customer, ShippingAddress shippingAddress, List<CartLine> lines, Card card) {}
