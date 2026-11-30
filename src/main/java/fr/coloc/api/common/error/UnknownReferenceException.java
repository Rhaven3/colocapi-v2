package fr.coloc.api.common.error;

import org.springframework.http.HttpStatus;

/** Le corps de la requête fait référence à une ressource qui n'existe pas (422). */
public class UnknownReferenceException extends ApiException {

    public UnknownReferenceException(String detail) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "unknown-reference", "Référence inconnue", detail);
    }
}
