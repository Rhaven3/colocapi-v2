package fr.coloc.api.features.product;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import fr.coloc.api.common.error.NotFoundException;
import fr.coloc.api.features.product.models.CreateProductRequest;
import fr.coloc.api.features.product.models.Product;
import fr.coloc.api.features.product.models.ProductCategoryEntity;
import fr.coloc.api.features.product.models.ProductEntity;
import fr.coloc.api.features.product.models.UpdateProductRequest;
import fr.coloc.api.features.receipt.ReceiptBuyerChangedEvent;
import fr.coloc.api.features.receipt.ReceiptCancelledEvent;
import fr.coloc.api.features.receipt.ReceiptService;
import fr.coloc.api.features.roommate.RoommateService;
import fr.coloc.api.features.roommate.models.RoommateEntity;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductCategoryService categoryService;
    private final RoommateService roommateService;
    private final ReceiptService receiptService;
    private final Clock clock;

    public ProductService(
            ProductRepository productRepository,
            ProductCategoryService categoryService,
            RoommateService roommateService,
            ReceiptService receiptService,
            Clock clock) {
        this.productRepository = productRepository;
        this.categoryService = categoryService;
        this.roommateService = roommateService;
        this.receiptService = receiptService;
        this.clock = clock;
    }

    /** Liste des lots, du plus ancien au plus récent, éventuellement filtrée sur une catégorie. */
    public List<Product> findAll(Integer categoryId) {
        List<ProductEntity> lots = categoryId == null
                ? productRepository.findAllOrdered()
                : productRepository.findByCategoryId(categoryId);
        return lots.stream().map(Product::from).toList();
    }

    public Product findById(UUID id) {
        return Product.from(getProduct(id));
    }

    /** Enregistre un achat : crée le ticket puis le lot correspondant (dans une même transaction). */
    @Transactional
    public Product create(CreateProductRequest request) {
        ProductCategoryEntity category = categoryService.getReference(request.categoryId());
        Map<Integer, Boolean> lowStock = categoryService.lowStockOf(Set.of(request.categoryId()));
        Integer buyerId = request.buyerId();
        RoommateEntity buyer = buyerId == null ? null : roommateService.getReference(buyerId);

        UUID productId = UUID.randomUUID();
        Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
        UUID receiptId = receiptService.recordPurchase(productId, buyer, request.priceCents(), now);

        ProductEntity product = new ProductEntity(productId, category, request.quantity(), buyer, now, receiptId);
        Product created = Product.from(productRepository.save(product));
        categoryService.publishLowStockChanges(lowStock);
        return created;
    }

    /**
     * Corrige le stock d'un lot (JSON Merge Patch : seuls les champs présents sont modifiés). Le ticket ne change pas.
     *
     * @throws fr.coloc.api.common.error.UnknownReferenceException si la catégorie n'existe pas (422)
     */
    @Transactional
    public Product update(UUID id, UpdateProductRequest request) {
        ProductEntity product = getProduct(id);
        Integer categoryId = request.getCategoryId();
        // catégorie de destination vérifiée d'abord : inconnue, c'est une 422 (UnknownReferenceException)
        ProductCategoryEntity target = categoryId == null ? null : categoryService.getReference(categoryId);
        Set<Integer> categoryIds = new HashSet<>(Set.of(product.getCategory().getId()));
        if (categoryId != null) {
            categoryIds.add(categoryId);
        }
        Map<Integer, Boolean> lowStock = categoryService.lowStockOf(categoryIds);
        if (target != null) {
            product.moveTo(target);
        }
        Integer quantity = request.getQuantity();
        if (quantity != null) {
            product.changeQuantity(quantity);
        }
        categoryService.publishLowStockChanges(lowStock);
        return Product.from(product);
    }

    /** Retire un lot du stock (perdu, jeté, saisi en trop) ; le ticket de l'achat est conservé. */
    @Transactional
    public void delete(UUID id) {
        deleteLot(getProduct(id));
    }

    /** Acheteur corrigé sur le ticket : le lot, s'il est encore en stock, prend le même. */
    @EventListener
    @Transactional
    public void onReceiptBuyerChanged(ReceiptBuyerChangedEvent event) {
        productRepository
                .findById(event.productId())
                .ifPresent(lot -> lot.changeBuyer(roommateService.getReference(event.roommateId())));
    }

    /** Achat annulé : le lot, s'il est encore en stock, est supprimé avec son ticket. */
    @EventListener
    @Transactional
    public void onReceiptCancelled(ReceiptCancelledEvent event) {
        productRepository.findById(event.productId()).ifPresent(this::deleteLot);
    }

    /** Supprime un lot ; sa catégorie peut passer sous son seuil ({@link LowStockChangedEvent}). */
    private void deleteLot(ProductEntity lot) {
        Map<Integer, Boolean> lowStock =
                categoryService.lowStockOf(Set.of(lot.getCategory().getId()));
        productRepository.delete(lot);
        categoryService.publishLowStockChanges(lowStock);
    }

    private ProductEntity getProduct(UUID id) {
        return productRepository
                .findById(id)
                .orElseThrow(() -> new NotFoundException("Produit " + id + " introuvable"));
    }
}
