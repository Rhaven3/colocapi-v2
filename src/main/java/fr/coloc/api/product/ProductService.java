package fr.coloc.api.product;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import fr.coloc.api.product.dto.CreateProductRequest;
import fr.coloc.api.receipt.ReceiptService;
import org.springframework.stereotype.Service;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductCategoryRepository categoryRepository;
    private final ReceiptService receiptService;

    public ProductService(ProductRepository productRepository,
                          ProductCategoryRepository categoryRepository,
                          ReceiptService receiptService) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.receiptService = receiptService;
    }

    public List<Product> findAll() {
        return productRepository.findAll();
    }

    public List<ProductCategory> findAllCategories() {
        return categoryRepository.findAll();
    }

    /**
     * Ajoute un lot de produit et enregistre le ticket d'achat correspondant.
     *
     * @return la liste complète des produits
     */
    public List<Product> create(CreateProductRequest request) {
        Product product = new Product(UUID.randomUUID().toString(), request.quantity(), request.category(), request.buyer());
        List<Product> products = productRepository.save(product);
        receiptService.recordPurchase(product.id(), request.buyer(), request.price());
        return products;
    }

    /**
     * Retire {@code amount} unités du stock d'une catégorie, en vidant les lots dans l'ordre
     * de la liste, puis supprime les lots épuisés.
     *
     * @return la liste complète des produits après mise à jour
     */
    public List<Product> consume(int categoryId, int amount) {
        return productRepository.updateAll(products -> {
            Map<String, Integer> newQuantities = new HashMap<>();
            int remaining = amount;
            for (Product product : products) {
                if (product.category() != categoryId) {
                    continue;
                }
                int newQuantity = product.quantity() - remaining;
                remaining -= product.quantity();
                if (newQuantity >= 0) {
                    newQuantities.put(product.id(), newQuantity);
                    break;
                }
                newQuantities.put(product.id(), 0);
            }

            return products.stream()
                    .map(p -> newQuantities.containsKey(p.id()) ? p.withQuantity(newQuantities.get(p.id())) : p)
                    .filter(p -> p.quantity() > 0)
                    .toList();
        });
    }
}
