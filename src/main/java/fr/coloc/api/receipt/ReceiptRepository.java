package fr.coloc.api.receipt;

import java.util.List;

import fr.coloc.api.common.storage.JsonFileStore;
import org.springframework.stereotype.Repository;

@Repository
public class ReceiptRepository {

    static final String COLLECTION = "receipts";

    private final JsonFileStore store;

    public ReceiptRepository(JsonFileStore store) {
        this.store = store;
    }

    public List<Receipt> findAll() {
        return store.readAll(COLLECTION, Receipt.class);
    }

    public List<Receipt> save(Receipt receipt) {
        return store.append(COLLECTION, Receipt.class, receipt);
    }
}
