package io.github.gabiantico.pcpartsstore.order.application;

import io.github.gabiantico.pcpartsstore.cart.domain.CartLine;
import io.github.gabiantico.pcpartsstore.order.domain.Customer;
import io.github.gabiantico.pcpartsstore.order.domain.ShippingAddress;
import java.util.List;
import java.util.UUID;

/**
 * A checkout. The browser chooses {@code orderId} when the checkout page opens, so sending it again (a double click,
 * a retry after a timeout) is the same order, never a second one (D-019).
 *
 * @param testCard a test card's id, such as {@code approved}
 */
public record PlaceOrderCommand(
        UUID orderId, Customer customer, ShippingAddress shippingAddress, List<CartLine> lines, String testCard) {}
