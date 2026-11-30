package fr.coloc.api.product;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;

import fr.coloc.api.common.storage.JsonFileStore;
import org.springframework.stereotype.Repository;

@Repository
public class ProductRepository {

    public static final String COLLECTION = "products";

    private final JsonFileStore store;

    public ProductRepository(JsonFileStore store) {
        this.store = store;
    }

    public List<Product> findAll() {
        return store.readAll(COLLECTION, Product.class);
    }

    public Optional<Product> findById(UUID id) {
        return findAll().stream().filter(p -> p.id().equals(id)).findFirst();
    }

    public void save(Product product) {
        store.append(COLLECTION, Product.class, product);
    }

    /** Applique une transformation atomique sur l'ensemble des produits. */
    public List<Product> updateAll(UnaryOperator<List<Product>> transformation) {
        return store.update(COLLECTION, Product.class, transformation);
    }
}
