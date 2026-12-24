package io.github.gabiantico.pcpartsstore.order.application;

import io.github.gabiantico.pcpartsstore.order.domain.Order;

/** @param created false when the order existed: the request was a repeat */
public record PlacedOrder(Order order, boolean created) {}
