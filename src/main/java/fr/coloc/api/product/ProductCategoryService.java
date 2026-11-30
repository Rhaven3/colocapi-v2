package fr.coloc.api.product;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import fr.coloc.api.common.error.NotFoundException;
import fr.coloc.api.common.error.UnknownReferenceException;
import org.springframework.stereotype.Service;

@Service
public class ProductCategoryService {

    private final ProductCategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public ProductCategoryService(ProductCategoryRepository categoryRepository, ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
    }

    public List<ProductCategoryResponse> findAll() {
        Map<Integer, Integer> stockByCategory = productRepository.findAll().stream()
                .collect(Collectors.groupingBy(Product::categoryId, Collectors.summingInt(Product::quantity)));
        return categoryRepository.findAll().stream()
                .map(c -> ProductCategoryResponse.of(c, stockByCategory.getOrDefault(c.id(), 0)))
                .toList();
    }

    public ProductCategoryResponse findById(int id) {
        ProductCategory category = getCategory(id);
        return ProductCategoryResponse.of(category, stockOf(productRepository.findAll(), id));
    }

    /** Vérifie qu'une catégorie référencée dans une requête existe, sinon 422. */
    public void requireExisting(int id) {
        if (categoryRepository.findById(id).isEmpty()) {
            throw new UnknownReferenceException("La catégorie n°" + id + " n'existe pas");
        }
    }

    /**
     * Retire {@code quantity} unités du stock de la catégorie en vidant les lots du plus ancien au plus récent ;
     * les lots épuisés sont supprimés.
     *
     * @throws InsufficientStockException si le stock est insuffisant (rien n'est alors modifié)
     */
    public Consumption consume(int categoryId, int quantity) {
        ProductCategory category = getCategory(categoryId);

        List<Product> updated = productRepository.updateAll(products -> {
            int available = stockOf(products, categoryId);
            if (quantity > available) {
                throw new InsufficientStockException(quantity, available);
            }

            List<Product> oldestFirst = products.stream()
                    .filter(p -> p.categoryId() == categoryId)
                    .sorted(Comparator.comparing(Product::purchasedAt))
                    .toList();
            List<Product> result = new ArrayList<>(products);
            int remaining = quantity;
            for (Product lot : oldestFirst) {
                if (remaining == 0) {
                    break;
                }
                int taken = Math.min(lot.quantity(), remaining);
                remaining -= taken;
                result.set(result.indexOf(lot), lot.withQuantity(lot.quantity() - taken));
            }
            return result.stream().filter(p -> p.quantity() > 0).toList();
        });

        int stock = stockOf(updated, categoryId);
        return new Consumption(categoryId, quantity, stock, category.isLowStock(stock));
    }

    private ProductCategory getCategory(int id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Catégorie n°" + id + " introuvable"));
    }

    private static int stockOf(List<Product> products, int categoryId) {
        return products.stream().filter(p -> p.categoryId() == categoryId).mapToInt(Product::quantity).sum();
    }
}
