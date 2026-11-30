package fr.coloc.api.product;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import fr.coloc.api.common.error.NotFoundException;
import fr.coloc.api.receipt.Receipt;
import fr.coloc.api.receipt.ReceiptService;
import fr.coloc.api.roommate.RoommateService;
import org.springframework.stereotype.Service;

@Service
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

    /** Liste des lots, éventuellement filtrée sur une catégorie. */
    public List<Product> findAll(Integer categoryId) {
        return productRepository.findAll().stream()
                .filter(p -> categoryId == null || p.categoryId() == categoryId)
                .toList();
    }

    public Product findById(UUID id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Produit " + id + " introuvable"));
    }

    /** Enregistre un achat : crée le ticket puis le lot correspondant. */
    public Product create(CreateProductRequest request) {
        categoryService.requireExisting(request.categoryId());
        roommateService.requireExisting(request.buyerId());

        UUID productId = UUID.randomUUID();
        Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
        Receipt receipt = receiptService.recordPurchase(productId, request.buyerId(), request.priceCents(), now);

        Product product = new Product(productId, request.categoryId(), request.quantity(), request.buyerId(), now, receipt.id());
        productRepository.save(product);
        return product;
    }
}
