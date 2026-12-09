package fr.coloc.api.features.notification.webpush;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.jspecify.annotations.Nullable;

/** Vérifie {@link Base64UrlBytes}. */
public class Base64UrlBytesValidator implements ConstraintValidator<Base64UrlBytes, String> {

    private int length;

    @Override
    public void initialize(Base64UrlBytes annotation) {
        this.length = annotation.value();
    }

    @Override
    public boolean isValid(@Nullable String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        byte[] raw = Base64Url.decode(value);
        return raw != null && raw.length == length;
    }
}
