package fr.coloc.api.bootstrap;

import java.nio.file.Path;

import fr.coloc.api.config.ColocProperties;
import fr.coloc.api.features.roommate.RoommateRepository;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Remplit la base si elle est vide, au démarrage et avant que l'API ne serve des requêtes
 * (le schéma a déjà été créé par Flyway) :
 * <ul>
 *     <li>si {@code coloc.legacy-import-dir} contient des données de l'ancien backend, elles sont importées ;</li>
 *     <li>sinon, la base reçoit les données de départ.</li>
 * </ul>
 * Une base déjà remplie n'est jamais modifiée.
 */
@Component
public class DatabaseInitializer {

    private static final Logger log = LoggerFactory.getLogger(DatabaseInitializer.class);

    private final RoommateRepository roommateRepository;
    private final LegacyJsonImporter legacyJsonImporter;
    private final DataSeeder dataSeeder;
    private final Path legacyImportDir;

    public DatabaseInitializer(RoommateRepository roommateRepository, LegacyJsonImporter legacyJsonImporter,
                               DataSeeder dataSeeder, ColocProperties properties) {
        this.roommateRepository = roommateRepository;
        this.legacyJsonImporter = legacyJsonImporter;
        this.dataSeeder = dataSeeder;
        this.legacyImportDir = properties.legacyImportDir();
    }

    @PostConstruct
    public void initialize() {
        if (roommateRepository.count() > 0) {
            log.info("Base déjà initialisée");
            return;
        }
        if (legacyJsonImporter.hasLegacyData(legacyImportDir)) {
            legacyJsonImporter.importFrom(legacyImportDir);
        } else {
            dataSeeder.seed();
        }
    }
}
