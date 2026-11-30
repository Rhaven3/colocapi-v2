package fr.coloc.api.roommate;

import java.util.List;
import java.util.Optional;

import fr.coloc.api.common.storage.JsonFileStore;
import org.springframework.stereotype.Repository;

@Repository
public class RoommateRepository {

    public static final String COLLECTION = "roommates";

    private final JsonFileStore store;

    public RoommateRepository(JsonFileStore store) {
        this.store = store;
    }

    public List<Roommate> findAll() {
        return store.readAll(COLLECTION, Roommate.class);
    }

    public Optional<Roommate> findById(int id) {
        return findAll().stream().filter(r -> r.id() == id).findFirst();
    }

    public boolean existsById(int id) {
        return findById(id).isPresent();
    }
}
