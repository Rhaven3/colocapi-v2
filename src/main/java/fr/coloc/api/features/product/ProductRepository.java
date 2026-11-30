package fr.coloc.api.features.product;

import java.util.List;
import java.util.UUID;

import fr.coloc.api.features.product.models.ProductEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ProductRepository extends JpaRepository<ProductEntity, UUID> {

    /** Stock total d'une catégorie. */
    interface CategoryStock {
        Integer getCategoryId();

        Long getStock();
    }

    @Query("select p from ProductEntity p order by p.purchasedAt, p.id")
    List<ProductEntity> findAllOrdered();

    @Query("select p from ProductEntity p where p.category.id = :categoryId order by p.purchasedAt, p.id")
    List<ProductEntity> findByCategoryId(int categoryId);

    /** Lots d'une catégorie, du plus ancien au plus récent, verrouillés pour une consommation. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from ProductEntity p where p.category.id = :categoryId order by p.purchasedAt, p.id")
    List<ProductEntity> findByCategoryIdForUpdate(int categoryId);

    @Query("select p.category.id as categoryId, sum(p.quantity) as stock from ProductEntity p group by p.category.id")
    List<CategoryStock> stockByCategory();

    @Query("select coalesce(sum(p.quantity), 0) from ProductEntity p where p.category.id = :categoryId")
    long stockOf(int categoryId);
}
