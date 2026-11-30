package fr.coloc.api.task;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

public class TaskNotFoundException extends ErrorResponseException {

    public TaskNotFoundException(int id) {
        super(HttpStatus.NOT_FOUND, ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Tâche n°" + id + " introuvable"), null);
    }
}
