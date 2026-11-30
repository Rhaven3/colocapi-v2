package fr.coloc.api.product;

import java.util.List;
import java.util.function.UnaryOperator;

import fr.coloc.api.common.storage.JsonFileStore;
import org.springframework.stereotype.Repository;

@Repository
public class ProductRepository {

    static final String COLLECTION = "products";

    private final JsonFileStore store;

    public ProductRepository(JsonFileStore store) {
        this.store = store;
    }

    public List<Product> findAll() {
        return store.readAll(COLLECTION, Product.class);
    }

    public List<Product> save(Product product) {
        return store.append(COLLECTION, Product.class, product);
    }

    /** Applique une transformation atomique sur l'ensemble des produits. */
    public List<Product> updateAll(UnaryOperator<List<Product>> transformation) {
        return store.update(COLLECTION, Product.class, transformation);
    }
}
