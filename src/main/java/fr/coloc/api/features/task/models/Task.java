package fr.coloc.api.features.task.models;

import java.time.Instant;
import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.Nullable;

/** Tâche ménagère récurrente. */
public record Task(
        @Schema(example = "5") int id,
        @Schema(example = "Aspirateur") String name,

        @Schema(example = "salles communes + couloir & escalier")
        String description,

        Recurrence recurrence,

        @Schema(
                description = "Jour suggéré pour faire la tâche (1 = lundi … 7 = dimanche), `null` si aucun",
                types = {"integer", "null"},
                minimum = "1",
                maximum = "7",
                example = "2")
        @Nullable
        Integer preferredDayOfWeek,

        @Schema(description = "Colocataire assigné (une tâche est toujours assignée)", example = "1")
        int assigneeId,

        boolean done,

        @Schema(
                description = "Instant à partir duquel la tâche est à faire, fixé à chaque passage au colocataire"
                        + " suivant : la réinitialisation planifiée, ou la prochaine réinitialisation de sa récurrence"
                        + " si elle est passée en avance (`POST /api/tasks/{taskId}/rotation`). Une tâche non faite"
                        + " le garde d'une période à l'autre. `null` si la tâche n'a jamais été passée au suivant.",
                types = {"string", "null"},
                format = "date-time",
                example = "2026-12-14T06:00:00Z")
        @Nullable
        Instant dueFrom,

        // une date sans heure, dans le fuseau de la coloc, et non un instant UTC : c'est un jour du calendrier
        @Schema(
                description = "Jour où faire la tâche, dans le fuseau de la coloc, pour la période à partir de"
                        + " `dueFrom` (la période en cours si `dueFrom` est `null`) : son jour suggéré dans cette"
                        + " période, sinon le dernier jour de la période ; le jour même pour une tâche quotidienne."
                        + " Une tâche non faite après ce jour est en retard.",
                example = "2026-12-16")
        LocalDate dueOn) {

    public static Task from(TaskEntity entity, LocalDate dueOn) {
        return new Task(
                entity.getId(),
                entity.getName(),
                entity.getDescription(),
                entity.getRecurrence(),
                entity.getPreferredDayOfWeek(),
                entity.getAssignee().getId(),
                entity.isDone(),
                entity.getDueFrom(),
                dueOn);
    }
}
