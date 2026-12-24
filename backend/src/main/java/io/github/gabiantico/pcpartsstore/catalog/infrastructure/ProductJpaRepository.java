package io.github.gabiantico.pcpartsstore.catalog.infrastructure;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** The category comes in the same query; the specs in batches (hibernate.default_batch_fetch_size). */
interface ProductJpaRepository extends JpaRepository<ProductEntity, UUID> {

    @Override
    @EntityGraph(attributePaths = "category")
    Page<ProductEntity> findAll(Pageable pageable);

    @EntityGraph(attributePaths = "category")
    Page<ProductEntity> findByCategorySlug(String categorySlug, Pageable pageable);

    @EntityGraph(attributePaths = "category")
    Optional<ProductEntity> findBySlug(String slug);

    @EntityGraph(attributePaths = "category")
    List<ProductEntity> findBySlugIn(Collection<String> slugs);

    /** @return 1 when the units were taken, 0 when fewer are left */
    @Modifying
    @Query("update ProductEntity p set p.stock = p.stock - :quantity where p.id = :id and p.stock >= :quantity")
    int takeStock(@Param("id") UUID id, @Param("quantity") int quantity);

    @Modifying
    @Query("update ProductEntity p set p.stock = p.stock + :quantity where p.id = :id")
    int returnStock(@Param("id") UUID id, @Param("quantity") int quantity);
}
