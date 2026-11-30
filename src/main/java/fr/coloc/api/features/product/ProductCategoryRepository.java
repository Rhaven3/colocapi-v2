package fr.coloc.api.features.product;

import fr.coloc.api.features.product.models.ProductCategoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductCategoryRepository extends JpaRepository<ProductCategoryEntity, Integer> {
}
