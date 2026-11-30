package fr.coloc.api.receipt;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import fr.coloc.api.common.storage.JsonFileStore;
import org.springframework.stereotype.Repository;

@Repository
public class ReceiptRepository {

    public static final String COLLECTION = "receipts";

    private final JsonFileStore store;

    public ReceiptRepository(JsonFileStore store) {
        this.store = store;
    }

    public List<Receipt> findAll() {
        return store.readAll(COLLECTION, Receipt.class);
    }

    public Optional<Receipt> findById(UUID id) {
        return findAll().stream().filter(r -> r.id().equals(id)).findFirst();
    }

    public void save(Receipt receipt) {
        store.append(COLLECTION, Receipt.class, receipt);
    }
}
