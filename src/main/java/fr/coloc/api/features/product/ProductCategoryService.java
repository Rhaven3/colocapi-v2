package fr.coloc.api.features.product;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

import fr.coloc.api.common.error.NotFoundException;
import fr.coloc.api.common.error.UnknownReferenceException;
import fr.coloc.api.features.product.models.Consumption;
import fr.coloc.api.features.product.models.CreateProductCategoryRequest;
import fr.coloc.api.features.product.models.ProductCategory;
import fr.coloc.api.features.product.models.ProductCategoryEntity;
import fr.coloc.api.features.product.models.ProductEntity;
import fr.coloc.api.features.product.models.UpdateProductCategoryRequest;
import fr.coloc.api.features.receipt.ReceiptService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ProductCategoryService {

    private final ProductCategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final ReceiptService receiptService;
    private final ApplicationEventPublisher events;

    public ProductCategoryService(
            ProductCategoryRepository categoryRepository,
            ProductRepository productRepository,
            ReceiptService receiptService,
            ApplicationEventPublisher events) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.receiptService = receiptService;
        this.events = events;
    }

    public List<ProductCategory> findAll() {
        Map<Integer, Long> stockByCategory = productRepository.stockByCategory().stream()
                .collect(Collectors.toMap(
                        ProductRepository.CategoryStock::getCategoryId, ProductRepository.CategoryStock::getStock));
        Map<Integer, Long> stockValueByCategory = stockValueByCategory(productRepository.findAll());
        return categoryRepository.findAll(Sort.by("id")).stream()
                .map(c -> ProductCategory.from(
                        c,
                        stockByCategory.getOrDefault(c.getId(), 0L),
                        stockValueByCategory.getOrDefault(c.getId(), 0L)))
                .toList();
    }

    public ProductCategory findById(int id) {
        return withStock(getCategory(id));
    }

    /** Nouvelle catégorie, sans stock. */
    @Transactional
    public ProductCategory create(CreateProductCategoryRequest request) {
        ProductCategoryEntity category = new ProductCategoryEntity(
                categoryRepository.findNextId(), request.name(), request.unit(), request.threshold());
        return ProductCategory.from(categoryRepository.save(category), 0, 0);
    }

    /** Applique un JSON Merge Patch : seuls les champs présents dans la requête sont modifiés. */
    @Transactional
    public ProductCategory update(int id, UpdateProductCategoryRequest request) {
        ProductCategoryEntity category = getCategory(id);
        String name = request.getName();
        if (name != null) {
            category.rename(name);
        }
        String unit = request.getUnit();
        if (unit != null) {
            category.changeUnit(unit);
        }
        Integer threshold = request.getThreshold();
        if (threshold != null) {
            long stock = productRepository.stockOf(id);
            boolean wasLow = category.isLowStock(stock);
            category.changeThreshold(threshold);
            publishIfLowStockChanged(category, wasLow, stock);
        }
        return withStock(category);
    }

    /**
     * Supprime une catégorie sans stock.
     *
     * @throws CategoryNotEmptyException s'il lui reste des lots (422)
     */
    @Transactional
    public void delete(int id) {
        ProductCategoryEntity category = getCategory(id);
        long stock = productRepository.stockOf(id);
        if (stock > 0) {
            throw new CategoryNotEmptyException(id, stock);
        }
        categoryRepository.delete(category);
        events.publishEvent(new ProductCategoryDeletedEvent(id));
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
        publishIfLowStockChanged(category, category.isLowStock(available), stock);
        return new Consumption(categoryId, quantity, stock, category.isLowStock(stock));
    }

    /**
     * État « stock bas » actuel de ces catégories, à comparer après une modification de leurs lots avec
     * {@link #publishLowStockChanges}.
     */
    Map<Integer, Boolean> lowStockOf(Collection<Integer> categoryIds) {
        Map<Integer, Boolean> lowStock = new HashMap<>();
        for (int id : categoryIds) {
            lowStock.put(id, getCategory(id).isLowStock(productRepository.stockOf(id)));
        }
        return lowStock;
    }

    /**
     * Publie un {@link LowStockChangedEvent} pour chaque catégorie dont l'état « stock bas » a changé depuis
     * {@link #lowStockOf}. Les modifications en attente sont d'abord écrites, pour relire le vrai stock.
     */
    void publishLowStockChanges(Map<Integer, Boolean> before) {
        productRepository.flush();
        before.forEach(
                (id, wasLow) -> publishIfLowStockChanged(getCategory(id), wasLow, productRepository.stockOf(id)));
    }

    private void publishIfLowStockChanged(ProductCategoryEntity category, boolean wasLow, long stock) {
        boolean low = category.isLowStock(stock);
        if (low != wasLow) {
            events.publishEvent(
                    new LowStockChangedEvent(category.getId(), category.getName(), category.getUnit(), stock, low));
        }
    }

    private ProductCategory withStock(ProductCategoryEntity category) {
        int id = category.getId();
        return ProductCategory.from(
                category,
                productRepository.stockOf(id),
                stockValueByCategory(productRepository.findByCategoryId(id)).getOrDefault(id, 0L));
    }

    /** Somme, par catégorie, des prix d'achat des lots (prix de leur ticket ; 0 pour un lot sans ticket). */
    private Map<Integer, Long> stockValueByCategory(List<ProductEntity> lots) {
        Map<UUID, Integer> prices = receiptService.priceCentsByIds(lots.stream()
                .map(ProductEntity::getReceiptId)
                .filter(Objects::nonNull)
                .toList());
        return lots.stream()
                .collect(Collectors.groupingBy(
                        lot -> lot.getCategory().getId(), Collectors.summingLong(lot -> priceOf(lot, prices))));
    }

    private static long priceOf(ProductEntity lot, Map<UUID, Integer> prices) {
        UUID receiptId = lot.getReceiptId();
        return receiptId == null ? 0 : prices.getOrDefault(receiptId, 0);
    }

    private ProductCategoryEntity getCategory(int id) {
        return categoryRepository
                .findById(id)
                .orElseThrow(() -> new NotFoundException("Catégorie n°" + id + " introuvable"));
    }
}
