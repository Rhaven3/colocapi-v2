package fr.coloc.api.common.storage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import fr.coloc.api.migration.LegacyDataMigration;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

/**
 * Prépare le répertoire de données au démarrage, avant que l'API ne serve des requêtes :
 * <ol>
 *     <li>si des données existent sans marqueur de version, ce sont des données de l'ancien backend :
 *     elles sont sauvegardées puis converties ({@link LegacyDataMigration}) ;</li>
 *     <li>les fichiers manquants sont initialisés depuis {@code classpath:seed/} ;</li>
 *     <li>le marqueur de version est écrit.</li>
 * </ol>
 */
@Component
public class DataInitializer {

    public static final String VERSION_FILE = ".schema-version";
    public static final String CURRENT_VERSION = "2";
    public static final List<String> COLLECTIONS =
            List.of("roommates", "product-categories", "products", "receipts", "tasks", "reminders");

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);
    private static final String SEED_LOCATION = "classpath:seed/*.json";

    private final JsonFileStore store;
    private final LegacyDataMigration legacyDataMigration;

    public DataInitializer(JsonFileStore store, LegacyDataMigration legacyDataMigration) {
        this.store = store;
        this.legacyDataMigration = legacyDataMigration;
    }

    @PostConstruct
    void initialise() throws IOException {
        Path dataDir = store.dataDir();
        Files.createDirectories(dataDir);
        Path versionFile = dataDir.resolve(VERSION_FILE);

        if (Files.notExists(versionFile) && COLLECTIONS.stream().anyMatch(store::exists)) {
            legacyDataMigration.migrate();
        }
        seedMissingFiles(dataDir);
        Files.writeString(versionFile, CURRENT_VERSION);
        log.info("Répertoire de données : {} (version {})", dataDir, CURRENT_VERSION);
    }

    private void seedMissingFiles(Path dataDir) throws IOException {
        for (Resource seed : new PathMatchingResourcePatternResolver().getResources(SEED_LOCATION)) {
            Path target = dataDir.resolve(seed.getFilename());
            if (Files.notExists(target)) {
                try (InputStream in = seed.getInputStream()) {
                    Files.copy(in, target);
                }
                log.info("Fichier de données initialisé : {}", target);
            }
        }
    }
}
