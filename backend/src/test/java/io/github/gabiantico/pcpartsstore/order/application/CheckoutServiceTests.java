package io.github.gabiantico.pcpartsstore.order.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.gabiantico.pcpartsstore.cart.domain.CartLine;
import io.github.gabiantico.pcpartsstore.order.domain.Customer;
import io.github.gabiantico.pcpartsstore.order.domain.ShippingAddress;
import io.github.gabiantico.pcpartsstore.payment.application.PaymentGateway;
import io.github.gabiantico.pcpartsstore.payment.domain.MercadoPagoCard;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;

/** What the checkout API's tests cannot reach: they run in a store that offers Mercado Pago. */
class CheckoutServiceTests {

    @Test
    void a_store_without_mercado_pagos_key_takes_no_card_from_its_form() {
        var orders = mock(OrderRepository.class);
        var payments = mock(PaymentGateway.class);
        when(orders.find(any())).thenReturn(Optional.empty());
        when(payments.isConfigured()).thenReturn(true);
        var checkout = new CheckoutService(
                null,
                null,
                payments,
                Optional::empty,
                orders,
                null,
                Clock.systemUTC(),
                mock(PlatformTransactionManager.class));
        var command = new PlaceOrderCommand(
                UUID.randomUUID(),
                new Customer("Ada Lovelace", "ada@example.com"),
                new ShippingAddress("Av. Colón 1234", null, "Córdoba", "Córdoba", "X5000ABC"),
                List.of(new CartLine("amd-ryzen-7-9800x3d", 1)),
                new MercadoPagoCard("visa", "a".repeat(32)));

        assertThatThrownBy(() -> checkout.place(command))
                .isInstanceOf(PaymentsUnavailableException.class)
                .hasMessageContaining("Mercado Pago");
        verify(orders, never()).add(any());
        verify(payments, never()).authorize(any());
    }
}
