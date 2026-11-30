package fr.coloc.api.task;

import java.util.List;
import java.util.function.UnaryOperator;

import fr.coloc.api.common.storage.JsonFileStore;
import org.springframework.stereotype.Repository;

@Repository
public class TaskRepository {

    static final String COLLECTION = "tasks";

    private final JsonFileStore store;

    public TaskRepository(JsonFileStore store) {
        this.store = store;
    }

    public List<Task> findAll() {
        return store.readAll(COLLECTION, Task.class);
    }

    /** Remplace (de manière atomique) chaque tâche par le résultat de {@code mapper}. */
    public List<Task> updateEach(UnaryOperator<Task> mapper) {
        return store.update(COLLECTION, Task.class, tasks -> tasks.stream().map(mapper).toList());
    }
}
