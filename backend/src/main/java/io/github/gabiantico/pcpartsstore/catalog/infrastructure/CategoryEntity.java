package io.github.gabiantico.pcpartsstore.catalog.infrastructure;

import io.github.gabiantico.pcpartsstore.catalog.domain.Category;
import io.github.gabiantico.pcpartsstore.shared.domain.LocalizedText;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "categories")
class CategoryEntity {

    @Id
    private short id;

    private String slug;
    private String name;
    private String nameEs;
    private short position;

    protected CategoryEntity() {}

    Category toDomain() {
        return new Category(slug, new LocalizedText(name, nameEs));
    }
}
