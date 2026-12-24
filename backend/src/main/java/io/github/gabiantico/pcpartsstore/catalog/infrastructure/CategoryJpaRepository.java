package io.github.gabiantico.pcpartsstore.catalog.infrastructure;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface CategoryJpaRepository extends JpaRepository<CategoryEntity, Short> {

    List<CategoryEntity> findAllByOrderByPositionAsc();

    Optional<CategoryEntity> findBySlug(String slug);
}
