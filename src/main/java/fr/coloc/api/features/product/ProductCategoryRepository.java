package fr.coloc.api.features.product;

import fr.coloc.api.features.product.models.ProductCategoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ProductCategoryRepository extends JpaRepository<ProductCategoryEntity, Integer> {

    /** Identifiant d'une nouvelle catégorie : le plus grand existant + 1. */
    @Query("select coalesce(max(c.id), 0) + 1 from ProductCategoryEntity c")
    int findNextId();
}
