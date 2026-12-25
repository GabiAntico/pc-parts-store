package io.github.gabiantico.pcpartsstore.catalog.infrastructure;

import io.github.gabiantico.pcpartsstore.catalog.domain.ProductSpec;
import io.github.gabiantico.pcpartsstore.shared.domain.LocalizedText;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
class ProductSpecEmbeddable {

    private String name;
    private String nameEs;

    @Column(name = "spec_value")
    private String value;

    @Column(name = "spec_value_es")
    private String valueEs;

    protected ProductSpecEmbeddable() {}

    ProductSpec toDomain() {
        return new ProductSpec(new LocalizedText(name, nameEs), new LocalizedText(value, valueEs));
    }
}
