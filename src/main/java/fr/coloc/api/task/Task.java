package fr.coloc.api.task;

import io.swagger.v3.oas.annotations.media.Schema;

/** Tâche ménagère récurrente. */
public record Task(
        @Schema(example = "5") int id,
        @Schema(example = "Aspirateur") String name,
        @Schema(example = "salles communes + couloir & escalier") String description,
        Recurrence recurrence,
        @Schema(description = "Jour suggéré pour faire la tâche (1 = lundi … 7 = dimanche), `null` si aucun",
                types = {"integer", "null"}, minimum = "1", maximum = "7", example = "2")
        Integer preferredDayOfWeek,
        @Schema(description = "Colocataire assigné (une tâche est toujours assignée)", example = "1")
        int assigneeId,
        boolean done) {

    public Task withDone(boolean newDone) {
        return new Task(id, name, description, recurrence, preferredDayOfWeek, assigneeId, newDone);
    }

    public Task withAssigneeId(int newAssigneeId) {
        return new Task(id, name, description, recurrence, preferredDayOfWeek, newAssigneeId, done);
    }
}
