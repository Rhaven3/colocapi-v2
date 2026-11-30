package fr.coloc.api.product;

import java.util.List;
import java.util.Optional;

import fr.coloc.api.common.storage.JsonFileStore;
import org.springframework.stereotype.Repository;

@Repository
public class ProductCategoryRepository {

    public static final String COLLECTION = "product-categories";

    private final JsonFileStore store;

    public ProductCategoryRepository(JsonFileStore store) {
        this.store = store;
    }

    public List<ProductCategory> findAll() {
        return store.readAll(COLLECTION, ProductCategory.class);
    }

    public Optional<ProductCategory> findById(int id) {
        return findAll().stream().filter(c -> c.id() == id).findFirst();
    }
}
