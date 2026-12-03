package fr.coloc.api.common.security;

import fr.coloc.api.common.error.ApiException;
import org.springframework.http.HttpStatus;

/** Code d'accès de la coloc incorrect, ou aucun code configuré (401) : aucun cookie d'accès n'est remis. */
public class InvalidAccessCodeException extends ApiException {

    public InvalidAccessCodeException() {
        super(
                HttpStatus.UNAUTHORIZED,
                "invalid-access-code",
                "Code d'accès incorrect",
                "Ce code d'accès n'est pas celui de la coloc : vérifiez le lien d'invitation");
    }
}
