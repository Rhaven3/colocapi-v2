package fr.coloc.api.features.product;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import fr.coloc.api.common.error.NotFoundException;
import fr.coloc.api.common.error.UnknownReferenceException;
import fr.coloc.api.features.product.models.Consumption;
import fr.coloc.api.features.product.models.ProductCategory;
import fr.coloc.api.features.product.models.ProductCategoryEntity;
import fr.coloc.api.features.product.models.ProductEntity;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ProductCategoryService {

    private final ProductCategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public ProductCategoryService(ProductCategoryRepository categoryRepository, ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
    }

    public List<ProductCategory> findAll() {
        Map<Integer, Long> stockByCategory = productRepository.stockByCategory().stream()
                .collect(Collectors.toMap(
                        ProductRepository.CategoryStock::getCategoryId, ProductRepository.CategoryStock::getStock));
        return categoryRepository.findAll(Sort.by("id")).stream()
                .map(c -> ProductCategory.of(c, stockByCategory.getOrDefault(c.getId(), 0L)))
                .toList();
    }

    public ProductCategory findById(int id) {
        return ProductCategory.of(getCategory(id), productRepository.stockOf(id));
    }

    /**
     * Référence vers une catégorie existante, pour l'associer à un lot.
     *
     * @throws UnknownReferenceException si la catégorie n'existe pas (422)
     */
    ProductCategoryEntity getReference(int id) {
        if (!categoryRepository.existsById(id)) {
            throw new UnknownReferenceException("La catégorie n°" + id + " n'existe pas");
        }
        return categoryRepository.getReferenceById(id);
    }

    /**
     * Retire {@code quantity} unités du stock de la catégorie en vidant les lots du plus ancien au plus récent ;
     * les lots épuisés sont supprimés. Les lots sont verrouillés pendant l'opération (consommations simultanées).
     *
     * @throws InsufficientStockException si le stock est insuffisant (rien n'est alors modifié)
     */
    @Transactional
    public Consumption consume(int categoryId, int quantity) {
        ProductCategoryEntity category = getCategory(categoryId);
        List<ProductEntity> lots = productRepository.findByCategoryIdForUpdate(categoryId);

        long available = lots.stream().mapToLong(ProductEntity::getQuantity).sum();
        if (quantity > available) {
            throw new InsufficientStockException(quantity, available);
        }

        int remaining = quantity;
        for (ProductEntity lot : lots) {
            if (remaining == 0) {
                break;
            }
            remaining -= lot.take(remaining);
            if (lot.isEmpty()) {
                productRepository.delete(lot);
            }
        }

        long stock = available - quantity;
        return new Consumption(categoryId, quantity, stock, category.isLowStock(stock));
    }

    private ProductCategoryEntity getCategory(int id) {
        return categoryRepository
                .findById(id)
                .orElseThrow(() -> new NotFoundException("Catégorie n°" + id + " introuvable"));
    }
}
