package fr.coloc.api.features.notification.webpush;

import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.ElementType.RECORD_COMPONENT;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/** Clé publique P-256 en base64url : point non compressé de 65 octets, situé sur la courbe. */
@Target({FIELD, PARAMETER, RECORD_COMPONENT})
@Retention(RUNTIME)
@Constraint(validatedBy = P256PublicKeyValidator.class)
public @interface P256PublicKey {

    String message() default "doit être une clé publique P-256 non compressée, en base64url";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
