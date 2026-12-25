package io.github.gabiantico.pcpartsstore.order.web;

import io.github.gabiantico.pcpartsstore.order.application.BackOfficeOrder;
import io.github.gabiantico.pcpartsstore.order.application.BackOfficeOrderPage;
import io.github.gabiantico.pcpartsstore.order.application.BackOfficeOrders;
import io.github.gabiantico.pcpartsstore.order.domain.OrderLine;
import io.github.gabiantico.pcpartsstore.order.domain.OrderStatus;
import io.github.gabiantico.pcpartsstore.shared.domain.Language;
import io.github.gabiantico.pcpartsstore.shared.web.MoneyResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The admin's orders (D-023). Under /api/v1/admin, so only the signed-in admin gets here (D-022). */
@RestController
@RequestMapping("/api/v1/admin/orders")
@Tag(name = "Back office")
class BackOfficeOrderController {

    private static final String STATUSES =
            "awaiting_payment|payment_pending|paid|payment_failed|shipped|cancelled|partially_refunded|refunded";

    private final BackOfficeOrders orders;

    BackOfficeOrderController(BackOfficeOrders orders) {
        this.orders = orders;
    }

    @GetMapping
    @Operation(
            summary = "The orders, newest first",
            description =
                    "All of them, or those in one status. With conflict=true, whatever their status, those whose payment may hold money the"
                            + " order does not account for: a person has to look at them.")
    OrderPageResponse orders(
            @RequestParam(required = false) @Pattern(regexp = STATUSES) String status,
            @RequestParam(defaultValue = "false") boolean conflict,
            @RequestParam(defaultValue = "0") @Min(0) @Max(1_000_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(BackOfficeOrders.MAX_PAGE_SIZE) int size) {
        if (conflict) {
            return OrderPageResponse.from(orders.ordersInConflict(page, size));
        }
        var wanted = Optional.ofNullable(status).map(name -> OrderStatus.valueOf(name.toUpperCase(Locale.ROOT)));
        return OrderPageResponse.from(orders.orders(wanted, page, size));
    }

    @GetMapping("/{id}")
    @Operation(
            summary = "One order, and what can be done with it",
            description = "Unknown ids are 404 order.not_found.")
    BackOfficeOrderResponse order(@PathVariable UUID id, Language language) {
        return BackOfficeOrderResponse.from(orders.order(id), language);
    }

    @PostMapping("/{id}/ship")
    @Operation(
            summary = "Ships a paid order, which takes the money",
            description =
                    "Captures the payment. An order already shipped answers 200, as it is. One that is not paid is"
                            + " 409 order.cannot_ship; a payment that cannot be captured any more, 409"
                            + " order.payment_rejected. 503 order.payment_unavailable when the orchestrator did not confirm"
                            + " it: send it again.")
    BackOfficeOrderResponse ship(@PathVariable UUID id, Language language) {
        return BackOfficeOrderResponse.from(orders.ship(id), language);
    }

    @PostMapping("/{id}/cancel")
    @Operation(
            summary = "Cancels a paid order, which releases the money and the stock",
            description =
                    "Voids the payment. An order already cancelled answers 200, as it is. One that is not paid, or"
                            + " already shipped, is 409 order.cannot_cancel. 503 order.payment_unavailable when the"
                            + " orchestrator did not confirm it: send it again.")
    BackOfficeOrderResponse cancel(@PathVariable UUID id, Language language) {
        return BackOfficeOrderResponse.from(orders.cancel(id), language);
    }

    @PutMapping("/{id}/refunds/{refundId}")
    @Operation(
            summary = "Gives back part or all of a shipped order's money",
            description = "The caller chooses the refund's id, a UUID: sending it again is the same refund, and gives"
                    + " nothing more back. With another amount it is 409 order.refund_exists. More than what is"
                    + " left is 409 order.refund_too_large; an order that has not shipped, 409 order.cannot_refund."
                    + " 503 order.payment_unavailable when the orchestrator did not confirm it: send it again.")
    BackOfficeOrderResponse refund(
            @PathVariable UUID id,
            @PathVariable UUID refundId,
            @Valid @RequestBody RefundRequest refund,
            Language language) {
        return BackOfficeOrderResponse.from(orders.refund(id, refundId, refund.amount()), language);
    }

    @PostMapping("/{id}/release")
    @Operation(
            summary = "Gives back the money held for an order that failed",
            description = "For an order in conflict: its payment failed or it was cancelled, yet the orchestrator says"
                    + " the payment holds money. Voids or refunds that payment; the order stays as it is. Once"
                    + " released it answers 200, as it is. With nothing to release it is 409"
                    + " order.nothing_to_release. 503 order.payment_unavailable when the orchestrator did not"
                    + " confirm it: send it again.")
    BackOfficeOrderResponse release(@PathVariable UUID id, Language language) {
        return BackOfficeOrderResponse.from(orders.release(id), language);
    }

    /** @param amount in minor units of the order's currency */
    record RefundRequest(@Positive long amount) {}

    record OrderPageResponse(List<OrderItemResponse> items, int page, int size, long totalItems, int totalPages) {
        static OrderPageResponse from(BackOfficeOrderPage page) {
            return new OrderPageResponse(
                    page.items().stream().map(OrderItemResponse::from).toList(),
                    page.page(),
                    page.size(),
                    page.totalItems(),
                    page.totalPages());
        }
    }

    /**
     * @param units how many units, of any product
     * @param conflict whether its payment may hold money the order does not account for
     */
    record OrderItemResponse(
            UUID id,
            String number,
            String status,
            String customerName,
            int units,
            MoneyResponse total,
            MoneyResponse refunded,
            boolean conflict,
            Instant createdAt) {
        static OrderItemResponse from(BackOfficeOrder item) {
            var order = item.order();
            return new OrderItemResponse(
                    order.id(),
                    order.reference(),
                    order.status().name().toLowerCase(Locale.ROOT),
                    order.customer().name(),
                    order.lines().stream().mapToInt(OrderLine::quantity).sum(),
                    MoneyResponse.from(order.total()),
                    MoneyResponse.from(order.refunded()),
                    item.conflict().isPresent(),
                    order.createdAt());
        }
    }

    /**
     * @param order the order as its customer sees it
     * @param paymentId the payment in the orchestrator; null until it answers
     * @param refundable what is left to give back; zero until the order ships
     * @param conflictPaymentId the payment that may hold money the order does not account for, or null
     * @param actions what the admin can do now: ship, cancel, refund or release
     */
    record BackOfficeOrderResponse(
            OrderResponse order,
            UUID paymentId,
            MoneyResponse refundable,
            UUID conflictPaymentId,
            List<String> actions,
            Instant updatedAt) {
        static BackOfficeOrderResponse from(BackOfficeOrder item, Language language) {
            var order = item.order();
            return new BackOfficeOrderResponse(
                    OrderResponse.from(order, language),
                    order.paymentId().orElse(null),
                    MoneyResponse.from(order.refundable()),
                    item.conflict().orElse(null),
                    item.actions().stream()
                            .map(action -> action.name().toLowerCase(Locale.ROOT))
                            .toList(),
                    order.updatedAt());
        }
    }
}
