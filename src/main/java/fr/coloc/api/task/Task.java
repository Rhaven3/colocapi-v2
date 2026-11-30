package fr.coloc.api.task;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Tâche ménagère récurrente.
 *
 * @param day              jour d'affichage de la tâche
 * @param roommateAssigned identifiant du colocataire assigné (optionnel)
 * @param done             tâche effectuée (optionnel, absent = non faite)
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Task(
        int id,
        String name,
        String description,
        Recurrence recurrence,
        int day,
        Integer roommateAssigned,
        Boolean done) {

    public boolean hasBeenDone() {
        return Boolean.TRUE.equals(done);
    }

    public Task toggled() {
        return new Task(id, name, description, recurrence, day, roommateAssigned, !hasBeenDone());
    }

    public Task resetAndAssignTo(int roommateId) {
        return new Task(id, name, description, recurrence, day, roommateId, false);
    }
}
