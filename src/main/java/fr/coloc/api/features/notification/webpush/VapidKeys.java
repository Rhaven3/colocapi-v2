package fr.coloc.api.features.notification.webpush;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.util.Base64;

import fr.coloc.api.config.ColocProperties;
import org.jspecify.annotations.Nullable;

/**
 * Clés VAPID lues dans la configuration ({@code coloc.vapid.*}).
 *
 * @param keys      paire de clés P-256 qui signe les jetons VAPID
 * @param publicKey clé publique en base64url, transmise aux navigateurs pour s'abonner
 * @param subject   contact du serveur pour les services de push ({@code mailto:} ou {@code https:})
 */
public record VapidKeys(KeyPair keys, String publicKey, String subject) {

    private static final String PUBLIC_KEY_VARIABLE = "COLOC_VAPID_PUBLIC_KEY";

    private static final String PRIVATE_KEY_VARIABLE = "COLOC_VAPID_PRIVATE_KEY";

    private static final String SUBJECT_VARIABLE = "COLOC_VAPID_SUBJECT";

    /**
     * Clés de la configuration ; {@code null} si aucune n'est renseignée (notifications désactivées).
     *
     * @throws IllegalStateException clés incomplètes ou invalides : le message ne contient jamais la clé privée
     */
    static @Nullable VapidKeys from(ColocProperties.@Nullable Vapid vapid) {
        if (vapid == null) {
            return null;
        }
        String publicKey = blankToNull(vapid.publicKey());
        String privateKey = blankToNull(vapid.privateKey());
        String subject = blankToNull(vapid.subject());
        if (publicKey == null && privateKey == null && subject == null) {
            return null;
        }
        if (publicKey == null || privateKey == null || subject == null) {
            throw invalid("les trois variables " + PUBLIC_KEY_VARIABLE + ", " + PRIVATE_KEY_VARIABLE + " et "
                    + SUBJECT_VARIABLE + " sont nécessaires ; manquante(s) : "
                    + missing(publicKey, PUBLIC_KEY_VARIABLE)
                    + missing(privateKey, PRIVATE_KEY_VARIABLE)
                    + missing(subject, SUBJECT_VARIABLE));
        }
        if (!subject.startsWith("mailto:") && !subject.startsWith("https://")) {
            throw invalid(SUBJECT_VARIABLE + " doit commencer par mailto: ou https://");
        }
        KeyPair keys = new KeyPair(parsePublicKey(publicKey), parsePrivateKey(privateKey));
        if (!matches(keys)) {
            throw invalid(PUBLIC_KEY_VARIABLE + " et " + PRIVATE_KEY_VARIABLE + " ne correspondent pas");
        }
        return new VapidKeys(keys, publicKey, subject);
    }

    /** Jamais la clé privée dans un log ou un message d'erreur. */
    @Override
    public String toString() {
        return "VapidKeys[publicKey=" + publicKey + ", subject=" + subject + "]";
    }

    private static PublicKey parsePublicKey(String value) {
        try {
            byte[] raw = Base64.getUrlDecoder().decode(value);
            if (raw.length != EcKeys.PUBLIC_KEY_LENGTH || raw[0] != 0x04) {
                throw invalid(PUBLIC_KEY_VARIABLE + " : point P-256 non compressé de 65 octets attendu (base64url)");
            }
            return EcKeys.publicKey(raw);
        } catch (IllegalArgumentException e) {
            throw invalid(PUBLIC_KEY_VARIABLE + " : clé publique P-256 invalide (base64url attendu)");
        }
    }

    private static PrivateKey parsePrivateKey(String value) {
        // l'exception d'origine n'est pas chaînée : son message pourrait contenir un morceau de la clé
        try {
            byte[] raw = Base64.getUrlDecoder().decode(value);
            if (raw.length != EcKeys.PRIVATE_KEY_LENGTH) {
                throw invalid(PRIVATE_KEY_VARIABLE + " : clé privée P-256 de 32 octets attendue (base64url)");
            }
            return EcKeys.privateKey(raw);
        } catch (IllegalArgumentException e) {
            throw invalid(PRIVATE_KEY_VARIABLE + " : clé privée P-256 invalide (base64url attendu)");
        }
    }

    /** La clé privée signe ce que la clé publique vérifie. */
    private static boolean matches(KeyPair keys) {
        try {
            byte[] message = "coloc".getBytes(StandardCharsets.US_ASCII);
            Signature signer = Signature.getInstance("SHA256withECDSA");
            signer.initSign(keys.getPrivate());
            signer.update(message);
            byte[] signature = signer.sign();
            Signature verifier = Signature.getInstance("SHA256withECDSA");
            verifier.initVerify(keys.getPublic());
            verifier.update(message);
            return verifier.verify(signature);
        } catch (GeneralSecurityException e) {
            return false;
        }
    }

    private static String missing(@Nullable String value, String variable) {
        return value == null ? variable + " " : "";
    }

    private static @Nullable String blankToNull(@Nullable String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static IllegalStateException invalid(String detail) {
        return new IllegalStateException("Configuration VAPID invalide : " + detail);
    }
}
