package io.github.gabiantico.pcpartsstore.catalog.infrastructure;

import io.github.gabiantico.pcpartsstore.catalog.domain.Product;
import io.github.gabiantico.pcpartsstore.shared.domain.LocalizedText;
import io.github.gabiantico.pcpartsstore.shared.domain.Money;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "products")
class ProductEntity {

    @Id
    private UUID id;

    private String slug;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id")
    private CategoryEntity category;

    private String name;
    private String brand;
    private String description;
    private String descriptionEs;

    @ElementCollection
    @CollectionTable(name = "product_specs", joinColumns = @JoinColumn(name = "product_id"))
    @OrderColumn(name = "position")
    private List<ProductSpecEmbeddable> specs = new ArrayList<>();

    private long priceAmount;
    private String priceCurrency;
    private int stock;

    protected ProductEntity() {}

    Product toDomain() {
        return new Product(
                id,
                slug,
                category.toDomain(),
                name,
                brand,
                new LocalizedText(description, descriptionEs),
                specs.stream().map(ProductSpecEmbeddable::toDomain).toList(),
                new Money(priceAmount, priceCurrency),
                stock);
    }
}
