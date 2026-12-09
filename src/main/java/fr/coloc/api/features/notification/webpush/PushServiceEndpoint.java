package fr.coloc.api.features.notification.webpush;

import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.ElementType.RECORD_COMPONENT;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * URL {@code https} d'un service de push connu. Le serveur envoie des requêtes à cette adresse : la limiter aux
 * services de push empêche de lui faire appeler une adresse arbitraire, interne ou non (SSRF).
 */
@Target({FIELD, PARAMETER, RECORD_COMPONENT})
@Retention(RUNTIME)
@Constraint(validatedBy = PushServiceEndpointValidator.class)
public @interface PushServiceEndpoint {

    String message() default "doit être une URL https d'un service de push connu";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
