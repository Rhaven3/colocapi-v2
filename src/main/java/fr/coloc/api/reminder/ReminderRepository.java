package fr.coloc.api.reminder;

import java.util.List;

import fr.coloc.api.common.storage.JsonFileStore;
import org.springframework.stereotype.Repository;

@Repository
public class ReminderRepository {

    public static final String COLLECTION = "reminders";

    private final JsonFileStore store;

    public ReminderRepository(JsonFileStore store) {
        this.store = store;
    }

    public List<Reminder> findAll() {
        return store.readAll(COLLECTION, Reminder.class);
    }
}
