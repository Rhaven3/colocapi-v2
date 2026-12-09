package fr.coloc.api.features.notification.webpush;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.Signature;
import java.time.Instant;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class VapidTest {

    private static final KeyPair KEYS = EcKeys.generate();

    private static final Instant NOW = Instant.parse("2026-12-09T09:00:00Z");

    private static final URI ENDPOINT = URI.create("https://fcm.googleapis.com/fcm/send/abc:def");

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static String authorization() {
        return Vapid.authorization(ENDPOINT, NOW, "mailto:coloc@example.com", KEYS);
    }

    private static String token() {
        String header = authorization();
        return header.substring("vapid t=".length(), header.indexOf(", k="));
    }

    private static JsonNode part(int index) {
        return JSON.readTree(Base64.getUrlDecoder().decode(token().split("\\.")[index]));
    }

    @Test
    void sendsTheTokenAndThePublicKeyInTheVapidScheme() {
        String publicKey = Base64.getUrlEncoder().withoutPadding().encodeToString(EcKeys.raw(KEYS.getPublic()));

        assertThat(authorization()).matches("vapid t=[\\w-]+\\.[\\w-]+\\.[\\w-]+, k=" + publicKey);
    }

    @Test
    void signsATokenForThePushServiceOriginValidForTwelveHours() {
        assertThat(part(0).path("alg").asString()).isEqualTo("ES256");
        assertThat(part(0).path("typ").asString()).isEqualTo("JWT");
        assertThat(part(1).path("aud").asString()).isEqualTo("https://fcm.googleapis.com");
        assertThat(part(1).path("exp").asLong())
                .isEqualTo(NOW.plusSeconds(12 * 3600).getEpochSecond());
        assertThat(part(1).path("sub").asString()).isEqualTo("mailto:coloc@example.com");
    }

    @Test
    void signatureIsVerifiableWithTheVapidPublicKey() throws Exception {
        String[] parts = token().split("\\.");
        Signature verifier = Signature.getInstance("SHA256withECDSAinP1363Format");
        verifier.initVerify(KEYS.getPublic());
        verifier.update((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));

        assertThat(verifier.verify(Base64.getUrlDecoder().decode(parts[2]))).isTrue();
    }
}
