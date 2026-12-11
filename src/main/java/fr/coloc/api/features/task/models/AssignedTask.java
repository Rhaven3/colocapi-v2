package fr.coloc.api.features.task.models;

import java.time.Instant;
import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

/**
 * Tâche non faite d'un colocataire, vue depuis maintenant : pour les autres features (notifications), jamais
 * exposée par l'API.
 *
 * @param startsOn jour à partir duquel elle est à faire, dans le fuseau de la coloc ; seulement si {@link
 *     Timing#UPCOMING}
 * @param nextReset prochaine réinitialisation planifiée de sa récurrence
 */
public record AssignedTask(
        String name,
        Recurrence recurrence,
        Timing timing,
        @Nullable LocalDate startsOn,
        Instant nextReset) {

    /** Période de la tâche par rapport à la période en cours de sa récurrence. */
    public enum Timing {
        /** Restée non faite d'une période précédente. */
        LATE,
        /** À faire dans la période en cours. */
        CURRENT,
        /** Passée en avance : à faire à partir de la prochaine réinitialisation. */
        UPCOMING
    }
}
