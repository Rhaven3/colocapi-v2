package fr.coloc.api.common.security;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseCookie;

/**
 * Accès des colocataires à l'API, sans compte : le code d'accès partagé (lien d'invitation) est échangé une fois
 * contre un cookie longue durée. Le cookie contient une empreinte HMAC-SHA256 du code, jamais le code lui-même ;
 * changer le code ({@code COLOC_ACCESS_CODE}) invalide donc tous les cookies déjà distribués.
 */
public class ColocAccess {

    /** Nom du cookie d'accès. */
    public static final String COOKIE_NAME = "coloc_access";

    /** Durée de vie du cookie : 400 jours, le maximum accepté par les navigateurs. */
    static final Duration COOKIE_MAX_AGE = Duration.ofDays(400);

    private static final String HMAC = "HmacSHA256";
    private static final String HMAC_MESSAGE = "coloc-access-v1";

    private final @Nullable String cookieValue;

    /** @param code code d'accès configuré ; {@code null} ou vide : aucun code ni cookie n'est accepté */
    public ColocAccess(@Nullable String code) {
        this.cookieValue = code != null && !code.isBlank() ? fingerprint(code) : null;
    }

    /** Le code d'accès proposé est-il celui de la coloc ? Comparaison des empreintes en temps constant. */
    public boolean isValidCode(String candidate) {
        return isValidCookie(fingerprint(candidate));
    }

    /** Le cookie d'accès présenté est-il valide ? Comparaison en temps constant. */
    public boolean isValidCookie(String candidate) {
        String expected = cookieValue;
        return expected != null
                && MessageDigest.isEqual(
                        expected.getBytes(StandardCharsets.UTF_8), candidate.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Cookie remis aux colocataires : inaccessible au JavaScript ({@code HttpOnly}), HTTPS uniquement, jamais envoyé
     * depuis un autre site ({@code SameSite=Strict}, protection CSRF), limité aux routes {@code /api}.
     *
     * @throws IllegalStateException si aucun code d'accès n'est configuré
     */
    public ResponseCookie cookie() {
        String value = cookieValue;
        if (value == null) {
            throw new IllegalStateException("Aucun code d'accès configuré (COLOC_ACCESS_CODE)");
        }
        return ResponseCookie.from(COOKIE_NAME, value)
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path("/api")
                .maxAge(COOKIE_MAX_AGE)
                .build();
    }

    private static String fingerprint(String code) {
        try {
            Mac mac = Mac.getInstance(HMAC);
            mac.init(new SecretKeySpec(code.getBytes(StandardCharsets.UTF_8), HMAC));
            byte[] digest = mac.doFinal(HMAC_MESSAGE.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 indisponible", e);
        }
    }
}
