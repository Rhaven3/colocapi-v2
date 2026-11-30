package fr.coloc.api.features.task;

import fr.coloc.api.common.error.ApiException;
import org.springframework.http.HttpStatus;

/** Rotation demandée sur une tâche qui n'est pas faite (422) : elle doit être faite avant d'être passée au suivant. */
public class TaskNotDoneException extends ApiException {

    public TaskNotDoneException(int taskId) {
        super(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "task-not-done",
                "Tâche non faite",
                "La tâche n°" + taskId + " n'est pas faite : elle ne peut pas être passée au colocataire suivant");
    }
}
