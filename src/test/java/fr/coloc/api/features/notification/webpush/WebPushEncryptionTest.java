package fr.coloc.api.features.notification.webpush;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.util.Arrays;
import java.util.Base64;

import org.junit.jupiter.api.Test;

class WebPushEncryptionTest {

    private static byte[] base64Url(String value) {
        return Base64.getUrlDecoder().decode(value);
    }

    /** Exemple de la RFC 8291 (section 5 et annexe A) : mêmes clés, même sel, même message chiffré attendu. */
    @Test
    void reproducesTheExampleOfRfc8291() {
        byte[] plaintext = "When I grow up, I want to be a watermelon".getBytes(StandardCharsets.US_ASCII);
        byte[] userAgentPublicKey =
                base64Url("BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4");
        byte[] authSecret = base64Url("BTBZMqHH6r4Tts7J_aSIgg");
        KeyPair applicationServerKeys = new KeyPair(
                EcKeys.publicKey(base64Url(
                        "BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8")),
                EcKeys.privateKey(base64Url("yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw")));
        byte[] salt = base64Url("DGv6ra1nlYgDCS1FRnbzlw");

        byte[] body = WebPushEncryption.encrypt(plaintext, userAgentPublicKey, authSecret, applicationServerKeys, salt);

        assertThat(Base64.getUrlEncoder().withoutPadding().encodeToString(body))
                .isEqualTo("DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27ml"
                        + "mlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A_yl95bQpu6cVPT"
                        + "pK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj_Qulcy4a-fN");
    }

    /** Sel et clé éphémère aléatoires : en-tête aes128gcm (sel, taille d'enregistrement 4096, clé publique). */
    @Test
    void usesAFreshSaltAndKeyForEachMessage() {
        byte[] userAgentPublicKey = EcKeys.raw(EcKeys.generate().getPublic());
        byte[] authSecret = new byte[16];
        byte[] plaintext = "{\"title\":\"Coloc\"}".getBytes(StandardCharsets.UTF_8);

        byte[] first = WebPushEncryption.encrypt(plaintext, userAgentPublicKey, authSecret);
        byte[] second = WebPushEncryption.encrypt(plaintext, userAgentPublicKey, authSecret);

        // en-tête : sel (16) + taille d'enregistrement (4) + longueur de la clé (1) + clé publique (65)
        assertThat(first).hasSize(86 + plaintext.length + 1 + 16);
        assertThat(Arrays.copyOfRange(first, 16, 21)).containsExactly(0, 0, 0x10, 0, 65);
        assertThat(first[21]).isEqualTo((byte) 0x04);
        assertThat(Arrays.copyOfRange(first, 0, 16)).isNotEqualTo(Arrays.copyOfRange(second, 0, 16));
        assertThat(Arrays.copyOfRange(first, 21, 86)).isNotEqualTo(Arrays.copyOfRange(second, 21, 86));
    }
}
