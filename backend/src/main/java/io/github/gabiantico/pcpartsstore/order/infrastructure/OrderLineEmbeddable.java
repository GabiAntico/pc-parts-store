package io.github.gabiantico.pcpartsstore.order.infrastructure;

import io.github.gabiantico.pcpartsstore.order.domain.OrderLine;
import io.github.gabiantico.pcpartsstore.shared.domain.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.util.UUID;

@Embeddable
class OrderLineEmbeddable {

    @Column(name = "product_id")
    private UUID productId;

    @Column(name = "product_slug")
    private String productSlug;

    @Column(name = "product_name")
    private String productName;

    @Column(name = "product_brand")
    private String productBrand;

    @Column(name = "unit_price_amount")
    private long unitPriceAmount;

    private int quantity;

    protected OrderLineEmbeddable() {}

    OrderLineEmbeddable(OrderLine line) {
        productId = line.productId();
        productSlug = line.productSlug();
        productName = line.productName();
        productBrand = line.productBrand();
        unitPriceAmount = line.unitPrice().amount();
        quantity = line.quantity();
    }

    /** The order's lines share its currency. */
    OrderLine toDomain(String currency) {
        return new OrderLine(
                productId, productSlug, productName, productBrand, new Money(unitPriceAmount, currency), quantity);
    }
}
