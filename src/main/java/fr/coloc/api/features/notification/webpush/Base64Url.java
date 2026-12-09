package fr.coloc.api.features.notification.webpush;

import java.util.Base64;

import org.jspecify.annotations.Nullable;

/** Base64url des clés Web Push, avec ou sans remplissage {@code =}. */
final class Base64Url {

    private Base64Url() {}

    /** Valeur décodée ; {@code null} si ce n'est pas du base64url. */
    static byte @Nullable [] decode(String value) {
        try {
            return Base64.getUrlDecoder().decode(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
