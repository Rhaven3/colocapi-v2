package fr.coloc.api.common.error;

import org.springframework.http.HttpStatus;

/** Ressource demandée introuvable (404). */
public class NotFoundException extends ApiException {

    public NotFoundException(String detail) {
        super(HttpStatus.NOT_FOUND, "not-found", "Ressource introuvable", detail);
    }
}
