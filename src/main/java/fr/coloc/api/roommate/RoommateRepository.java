package fr.coloc.api.roommate;

import java.util.List;

import fr.coloc.api.common.storage.JsonFileStore;
import org.springframework.stereotype.Repository;

@Repository
public class RoommateRepository {

    static final String COLLECTION = "roommates";

    private final JsonFileStore store;

    public RoommateRepository(JsonFileStore store) {
        this.store = store;
    }

    public List<Roommate> findAll() {
        return store.readAll(COLLECTION, Roommate.class);
    }
}
