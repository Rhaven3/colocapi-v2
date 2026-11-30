package fr.coloc.api.task;

import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;

import fr.coloc.api.common.storage.JsonFileStore;
import org.springframework.stereotype.Repository;

@Repository
public class TaskRepository {

    public static final String COLLECTION = "tasks";

    private final JsonFileStore store;

    public TaskRepository(JsonFileStore store) {
        this.store = store;
    }

    public List<Task> findAll() {
        return store.readAll(COLLECTION, Task.class);
    }

    public Optional<Task> findById(int id) {
        return findAll().stream().filter(t -> t.id() == id).findFirst();
    }

    /**
     * Remplace de manière atomique la tâche {@code id} par le résultat de {@code mapper}.
     *
     * @return la tâche mise à jour, vide si elle n'existe pas
     */
    public Optional<Task> update(int id, UnaryOperator<Task> mapper) {
        List<Task> tasks = store.update(COLLECTION, Task.class,
                all -> all.stream().map(t -> t.id() == id ? mapper.apply(t) : t).toList());
        return tasks.stream().filter(t -> t.id() == id).findFirst();
    }
}
