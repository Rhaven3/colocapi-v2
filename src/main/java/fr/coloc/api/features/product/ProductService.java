package fr.coloc.api.features.product;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import fr.coloc.api.common.error.NotFoundException;
import fr.coloc.api.features.product.models.CreateProductRequest;
import fr.coloc.api.features.product.models.Product;
import fr.coloc.api.features.product.models.ProductCategoryEntity;
import fr.coloc.api.features.product.models.ProductEntity;
import fr.coloc.api.features.receipt.ReceiptService;
import fr.coloc.api.features.roommate.RoommateService;
import fr.coloc.api.features.roommate.models.RoommateEntity;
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

    public ProductService(ProductRepository productRepository,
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
        return productRepository.findById(id).map(Product::from)
                .orElseThrow(() -> new NotFoundException("Produit " + id + " introuvable"));
    }

    /** Enregistre un achat : crée le ticket puis le lot correspondant (dans une même transaction). */
    @Transactional
    public Product create(CreateProductRequest request) {
        ProductCategoryEntity category = categoryService.getReference(request.categoryId());
        RoommateEntity buyer = roommateService.getReference(request.buyerId());

        UUID productId = UUID.randomUUID();
        Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
        UUID receiptId = receiptService.recordPurchase(productId, buyer, request.priceCents(), now);

        ProductEntity product = new ProductEntity(productId, category, request.quantity(), buyer, now, receiptId);
        return Product.from(productRepository.save(product));
    }
}
