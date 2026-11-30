package fr.coloc.api.common.error;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/**
 * Erreur métier convertie en réponse Problem Details (RFC 9457).
 * Le champ {@code type} vaut {@code urn:coloc:problem:<code>}.
 */
public abstract class ApiException extends ErrorResponseException {

    protected ApiException(HttpStatus status, String code, String title, String detail) {
        super(status, problem(status, code, title, detail), null);
    }

    private static ProblemDetail problem(HttpStatus status, String code, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create("urn:coloc:problem:" + code));
        problem.setTitle(title);
        return problem;
    }

    @Override
    public String getMessage() {
        String detail = getBody().getDetail();
        return detail != null ? detail : super.getMessage();
    }
}
