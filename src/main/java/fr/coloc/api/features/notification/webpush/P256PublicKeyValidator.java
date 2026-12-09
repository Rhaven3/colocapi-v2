package fr.coloc.api.features.notification.webpush;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.jspecify.annotations.Nullable;

/** Vérifie {@link P256PublicKey}. */
public class P256PublicKeyValidator implements ConstraintValidator<P256PublicKey, String> {

    @Override
    public boolean isValid(@Nullable String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        byte[] raw = Base64Url.decode(value);
        if (raw == null || raw.length != EcKeys.PUBLIC_KEY_LENGTH || raw[0] != 0x04) {
            return false;
        }
        try {
            EcKeys.publicKey(raw);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
