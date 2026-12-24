package io.github.gabiantico.pcpartsstore.catalog.infrastructure;

import io.github.gabiantico.pcpartsstore.catalog.domain.ProductSpec;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
class ProductSpecEmbeddable {

    private String name;

    @Column(name = "spec_value")
    private String value;

    protected ProductSpecEmbeddable() {}

    ProductSpec toDomain() {
        return new ProductSpec(name, value);
    }
}
