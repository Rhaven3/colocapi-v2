package fr.coloc.api.bootstrap;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalTime;
import java.time.ZoneId;

import fr.coloc.api.config.ColocProperties;
import fr.coloc.api.features.roommate.RoommateRepository;
import org.junit.jupiter.api.Test;

class DatabaseInitializerTest {

    private final RoommateRepository roommateRepository = mock(RoommateRepository.class);
    private final DataSeeder dataSeeder = mock(DataSeeder.class);

    private DatabaseInitializer initializer(boolean seedEmptyDatabase) {
        ColocProperties properties = new ColocProperties(
                ZoneId.of("Europe/Paris"),
                seedEmptyDatabase,
                null,
                null,
                null,
                new ColocProperties.Notifications(LocalTime.of(10, 0), LocalTime.of(20, 0)));
        return new DatabaseInitializer(roommateRepository, dataSeeder, properties);
    }

    @Test
    void filledDatabaseIsNeverModified() {
        when(roommateRepository.count()).thenReturn(3L);

        initializer(true).initialize();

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

        verify(dataSeeder, never()).seed();
    }
}
