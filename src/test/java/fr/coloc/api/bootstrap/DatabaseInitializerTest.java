package fr.coloc.api.bootstrap;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.time.ZoneId;

import fr.coloc.api.config.ColocProperties;
import fr.coloc.api.features.roommate.RoommateRepository;
import org.junit.jupiter.api.Test;

class DatabaseInitializerTest {

    private static final Path LEGACY_DIR = Path.of("legacy");

    private final RoommateRepository roommateRepository = mock(RoommateRepository.class);
    private final LegacyJsonImporter legacyJsonImporter = mock(LegacyJsonImporter.class);
    private final DataSeeder dataSeeder = mock(DataSeeder.class);

    private DatabaseInitializer initializer(boolean seedEmptyDatabase) {
        ColocProperties properties =
                new ColocProperties(LEGACY_DIR, ZoneId.of("Europe/Paris"), seedEmptyDatabase, null, null);
        return new DatabaseInitializer(roommateRepository, legacyJsonImporter, dataSeeder, properties);
    }

    @Test
    void filledDatabaseIsNeverModified() {
        when(roommateRepository.count()).thenReturn(3L);
        when(legacyJsonImporter.hasLegacyData(LEGACY_DIR)).thenReturn(true);

        initializer(true).initialize();

        verify(legacyJsonImporter, never()).importFrom(any());
        verify(dataSeeder, never()).seed();
    }

    @Test
    void legacyDataIsImportedEvenWhenSeedingIsDisabled() {
        when(legacyJsonImporter.hasLegacyData(LEGACY_DIR)).thenReturn(true);

        initializer(false).initialize();

        verify(legacyJsonImporter).importFrom(LEGACY_DIR);
        verify(dataSeeder, never()).seed();
    }

    @Test
    void emptyDatabaseIsSeededWhenEnabled() {
        initializer(true).initialize();

        verify(dataSeeder).seed();
    }

    /** Production : une base vide (volume perdu, mauvaise URL…) n'est pas masquée par les données de départ. */
    @Test
    void emptyDatabaseStaysEmptyByDefault() {
        initializer(false).initialize();

        verify(legacyJsonImporter, never()).importFrom(any());
        verify(dataSeeder, never()).seed();
    }
}
