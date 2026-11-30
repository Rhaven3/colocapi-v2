package fr.coloc.api.common.storage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

import fr.coloc.api.config.ColocProperties;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.json.JsonMapper;

/**
 * Stockage de collections JSON dans des fichiers {@code <dataDir>/<collection>.json}.
 * <p>
 * Chaque fichier est protégé par un verrou (requêtes HTTP et tâches planifiées peuvent écrire en même temps)
 * et réécrit de manière atomique (fichier temporaire puis déplacement) pour ne jamais être laissé tronqué.
 */
@Component
public class JsonFileStore {

    private final Path dataDir;
    private final JsonMapper jsonMapper;
    private final Map<String, ReentrantLock> locks = new ConcurrentHashMap<>();

    public JsonFileStore(ColocProperties properties, JsonMapper jsonMapper) {
        this.dataDir = properties.dataDir().toAbsolutePath().normalize();
        this.jsonMapper = jsonMapper;
    }

    public Path dataDir() {
        return dataDir;
    }

    public boolean exists(String collection) {
        return Files.exists(fileOf(collection));
    }

    /** Lit toute la collection. */
    public <T> List<T> readAll(String collection, Class<T> elementType) {
        return withLock(collection, () -> read(collection, listType(elementType)));
    }

    /** Ajoute un élément à la collection. */
    public <T> void append(String collection, Class<T> elementType, T element) {
        update(collection, elementType, items -> {
            items.add(element);
            return items;
        });
    }

    /** Remplace tout le contenu de la collection. */
    public void replaceAll(String collection, List<?> items) {
        withLock(collection, () -> {
            write(collection, items);
            return null;
        });
    }

    /**
     * Lit, transforme puis réécrit la collection de manière atomique (sous verrou).
     * Si la transformation lève une exception, le fichier n'est pas modifié.
     *
     * @return la collection telle qu'elle a été écrite
     */
    public <T> List<T> update(String collection, Class<T> elementType, UnaryOperator<List<T>> transformation) {
        return withLock(collection, () -> {
            List<T> updated = List.copyOf(transformation.apply(read(collection, listType(elementType))));
            write(collection, updated);
            return updated;
        });
    }

    private JavaType listType(Class<?> elementType) {
        return jsonMapper.getTypeFactory().constructCollectionType(List.class, elementType);
    }

    private <T> List<T> read(String collection, JavaType type) {
        Path file = fileOf(collection);
        try {
            if (Files.notExists(file) || Files.size(file) == 0) {
                return new ArrayList<>();
            }
            List<T> items = jsonMapper.readValue(file.toFile(), type);
            return items == null ? new ArrayList<>() : new ArrayList<>(items);
        } catch (IOException e) {
            throw new UncheckedIOException("Lecture impossible de " + file, e);
        }
    }

    private void write(String collection, List<?> items) {
        Path file = fileOf(collection);
        // Nom fixe : l'appel se fait sous le verrou de la collection, donc sans concurrence
        Path tmp = dataDir.resolve(collection + ".json.tmp");
        try {
            try {
                jsonMapper.writeValue(tmp.toFile(), items);
                try {
                    Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(tmp);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Écriture impossible de " + file, e);
        }
    }

    private Path fileOf(String collection) {
        return dataDir.resolve(collection + ".json");
    }

    private <R> R withLock(String collection, Supplier<R> action) {
        ReentrantLock lock = locks.computeIfAbsent(collection, k -> new ReentrantLock());
        lock.lock();
        try {
            return action.get();
        } finally {
            lock.unlock();
        }
    }
}
