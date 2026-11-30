package fr.coloc.api.common.error;

import java.io.UncheckedIOException;
import java.net.URI;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tools.jackson.databind.exc.InvalidNullException;

/**
 * Gestion centralisée des erreurs : toutes les réponses d'erreur sont au format Problem Details (RFC 9457).
 * Les erreurs de validation contiennent en plus la liste {@code errors} des champs en défaut.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Erreur de validation sur un champ ou un paramètre. */
    public record FieldViolation(String field, String message) {}

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldViolation> errors = ex.getBindingResult().getAllErrors().stream()
                .map(error -> new FieldViolation(
                        error instanceof FieldError fieldError ? fieldError.getField() : error.getObjectName(),
                        error.getDefaultMessage()))
                .toList();
        return ResponseEntity.badRequest().body(validationProblem(errors));
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldViolation> errors = ex.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream()
                        .map(MessageSourceResolvable::getDefaultMessage)
                        .map(message ->
                                new FieldViolation(result.getMethodParameter().getParameterName(), message)))
                .toList();
        return ResponseEntity.badRequest().body(validationProblem(errors));
    }

    /** {@code null} explicite sur un champ qui ne l'accepte pas (ex. {@code "assigneeId": null}). */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (ex.getMostSpecificCause() instanceof InvalidNullException nullException) {
            String field = nullException.getPath().isEmpty()
                    ? null
                    : nullException.getPath().getLast().getPropertyName();
            return ResponseEntity.badRequest()
                    .body(validationProblem(List.of(new FieldViolation(field, "ne doit pas être nul"))));
        }
        return super.handleHttpMessageNotReadable(ex, headers, status, request);
    }

    @ExceptionHandler(UncheckedIOException.class)
    ProblemDetail handleStorageError(UncheckedIOException e) {
        log.error("Erreur d'accès aux données", e);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Erreur d'accès aux données");
    }

    private static ProblemDetail validationProblem(List<FieldViolation> errors) {
        ProblemDetail problem =
                ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "La requête contient des valeurs invalides");
        problem.setType(URI.create("urn:coloc:problem:validation"));
        problem.setTitle("Requête invalide");
        problem.setProperty("errors", errors);
        return problem;
    }
}
