package fr.coloc.api.features.task.models;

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

        boolean done) {

    public static Task from(TaskEntity entity) {
        return new Task(
                entity.getId(),
                entity.getName(),
                entity.getDescription(),
                entity.getRecurrence(),
                entity.getPreferredDayOfWeek(),
                entity.getAssignee().getId(),
                entity.isDone());
    }
}
