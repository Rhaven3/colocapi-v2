package fr.coloc.api.features.task;

import fr.coloc.api.common.error.ApiException;
import org.springframework.http.HttpStatus;

/** Départ du dernier colocataire alors que des tâches lui sont assignées (422) : personne ne peut les reprendre. */
public class LastRoommateWithTasksException extends ApiException {

    public LastRoommateWithTasksException(int roommateId) {
        super(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "last-roommate-with-tasks",
                "Dernier colocataire",
                "Le colocataire n°" + roommateId
                        + " est le dernier : ses tâches ne peuvent être réassignées à personne");
    }
}
