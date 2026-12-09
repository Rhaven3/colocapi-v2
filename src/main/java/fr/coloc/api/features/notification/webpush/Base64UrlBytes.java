package fr.coloc.api.features.notification.webpush;

import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.ElementType.RECORD_COMPONENT;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/** Valeur base64url de {@link #value()} octets exactement. */
@Target({FIELD, PARAMETER, RECORD_COMPONENT})
@Retention(RUNTIME)
@Constraint(validatedBy = Base64UrlBytesValidator.class)
public @interface Base64UrlBytes {

    /** Nombre d'octets une fois décodée. */
    int value();

    String message() default "doit être une valeur base64url de {value} octets";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
