package fr.coloc.api.features.notification.webpush;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.Signature;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

import tools.jackson.databind.json.JsonMapper;

/**
 * Identification du serveur auprès des services de push (VAPID, RFC 8292) : un jeton JWT signé en ES256 avec
 * la clé privée VAPID, envoyé avec la clé publique dans l'en-tête {@code Authorization}.
 */
public final class Vapid {

    /** Durée de validité du jeton : la RFC 8292 en autorise 24 h au plus. */
    private static final Duration VALIDITY = Duration.ofHours(12);

    private static final Base64.Encoder BASE64_URL = Base64.getUrlEncoder().withoutPadding();

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static final String HEADER = encode(Map.of("typ", "JWT", "alg", "ES256"));

    private Vapid() {}

    /** Valeur de l'en-tête {@code Authorization} d'un envoi vers {@code endpoint}. */
    public static String authorization(URI endpoint, Instant now, String subject, KeyPair keys) {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("aud", endpoint.getScheme() + "://" + endpoint.getRawAuthority());
        claims.put("exp", now.plus(VALIDITY).getEpochSecond());
        claims.put("sub", subject);
        String unsigned = HEADER + "." + encode(claims);
        String token = unsigned + "." + BASE64_URL.encodeToString(sign(unsigned, keys));
        return "vapid t=" + token + ", k=" + BASE64_URL.encodeToString(EcKeys.raw(keys.getPublic()));
    }

    /** Signature ES256 au format JWS (r || s sur 64 octets), et non au format DER par défaut de Java. */
    private static byte[] sign(String unsigned, KeyPair keys) {
        try {
            Signature signature = Signature.getInstance("SHA256withECDSAinP1363Format");
            signature.initSign(keys.getPrivate());
            signature.update(unsigned.getBytes(StandardCharsets.US_ASCII));
            return signature.sign();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Signature VAPID impossible", e);
        }
    }

    private static String encode(Map<String, ?> json) {
        return BASE64_URL.encodeToString(JSON.writeValueAsBytes(json));
    }
}
