package fr.coloc.api.common.storage;

import java.io.IOException;
import java.io.InputStream;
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
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.json.JsonMapper;

/**
 * Stockage de collections JSON dans des fichiers {@code <dataDir>/<collection>.json}.
 * <p>
 * Reprend le fonctionnement de {@code utils/json.ts} de la v1, avec en plus :
 * <ul>
 *     <li>un verrou par fichier pour éviter les écritures concurrentes (requêtes HTTP + tâches planifiées) ;</li>
 *     <li>une écriture atomique (fichier temporaire puis déplacement) pour ne jamais laisser un fichier tronqué ;</li>
 *     <li>l'initialisation des fichiers manquants depuis {@code classpath:seed/}.</li>
 * </ul>
 */
@Component
public class JsonFileStore {

    private static final Logger log = LoggerFactory.getLogger(JsonFileStore.class);
    private static final String SEED_LOCATION = "classpath:seed/*.json";

    private final Path dataDir;
    private final JsonMapper jsonMapper;
    private final Map<String, ReentrantLock> locks = new ConcurrentHashMap<>();

    public JsonFileStore(ColocProperties properties, JsonMapper jsonMapper) {
        this.dataDir = properties.dataDir().toAbsolutePath().normalize();
        this.jsonMapper = jsonMapper;
    }

    @PostConstruct
    void initialiseDataDirectory() throws IOException {
        Files.createDirectories(dataDir);
        Resource[] seeds = new PathMatchingResourcePatternResolver().getResources(SEED_LOCATION);
        for (Resource seed : seeds) {
            Path target = dataDir.resolve(seed.getFilename());
            if (Files.notExists(target)) {
                try (InputStream in = seed.getInputStream()) {
                    Files.copy(in, target);
                }
                log.info("Fichier de données initialisé : {}", target);
            }
        }
        log.info("Répertoire de données : {}", dataDir);
    }

    /** Lit toute la collection. */
    public <T> List<T> readAll(String collection, Class<T> elementType) {
        return withLock(collection, () -> read(collection, listType(elementType)));
    }

    /** Ajoute un élément à la collection et renvoie la collection mise à jour. */
    public <T> List<T> append(String collection, Class<T> elementType, T element) {
        return update(collection, elementType, items -> {
            items.add(element);
            return items;
        });
    }

    /**
     * Lit, transforme puis réécrit la collection de manière atomique (sous verrou).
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
        try {
            // Nom fixe : l'appel se fait sous le verrou de la collection, donc sans concurrence
            Path tmp = dataDir.resolve(collection + ".json.tmp");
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
