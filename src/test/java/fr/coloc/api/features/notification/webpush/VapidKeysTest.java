package fr.coloc.api.features.notification.webpush;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.security.KeyPair;
import java.security.interfaces.ECPrivateKey;
import java.util.Arrays;
import java.util.Base64;
import java.util.Objects;

import fr.coloc.api.config.ColocProperties;
import org.junit.jupiter.api.Test;

class VapidKeysTest {

    private static final Base64.Encoder BASE64_URL = Base64.getUrlEncoder().withoutPadding();

    private static final KeyPair PAIR = EcKeys.generate();

    private static final String PUBLIC_KEY = BASE64_URL.encodeToString(EcKeys.raw(PAIR.getPublic()));

    private static final String PRIVATE_KEY = privateKey(PAIR);

    private static final String SUBJECT = "mailto:coloc@example.com";

    private static String privateKey(KeyPair pair) {
        byte[] scalar = ((ECPrivateKey) pair.getPrivate()).getS().toByteArray();
        // scalaire sur 32 octets exactement, comme le produit `npx web-push generate-vapid-keys`
        byte[] raw = new byte[32];
        int length = Math.min(scalar.length, 32);
        System.arraycopy(scalar, scalar.length - length, raw, 32 - length, length);
        return BASE64_URL.encodeToString(raw);
    }

    private static ColocProperties.Vapid vapid(String publicKey, String privateKey, String subject) {
        return new ColocProperties.Vapid(publicKey, privateKey, subject);
    }

    @Test
    void readsTheKeysAndTheSubject() {
        VapidKeys keys = Objects.requireNonNull(VapidKeys.from(vapid(PUBLIC_KEY, PRIVATE_KEY, SUBJECT)));

        assertThat(keys.publicKey()).isEqualTo(PUBLIC_KEY);
        assertThat(keys.subject()).isEqualTo(SUBJECT);
        assertThat(EcKeys.raw(keys.keys().getPublic())).isEqualTo(EcKeys.raw(PAIR.getPublic()));
    }

    @Test
    void disablesNotificationsWithoutKeys() {
        assertThat(VapidKeys.from(null)).isNull();
        assertThat(VapidKeys.from(new ColocProperties.Vapid(null, null, null))).isNull();
        // variables d'environnement présentes mais vides (`${COLOC_VAPID_PUBLIC_KEY:-}` dans compose)
        assertThat(VapidKeys.from(vapid("", " ", ""))).isNull();
    }

    @Test
    void refusesToStartWithOnlySomeOfTheKeys() {
        assertThatIllegalStateException()
                .isThrownBy(() -> VapidKeys.from(vapid(PUBLIC_KEY, PRIVATE_KEY, "")))
                .withMessageContaining("COLOC_VAPID_SUBJECT");
        assertThatIllegalStateException()
                .isThrownBy(() -> VapidKeys.from(vapid(PUBLIC_KEY, "", SUBJECT)))
                .withMessageContaining("COLOC_VAPID_PRIVATE_KEY");
    }

    @Test
    void refusesToStartWithAnInvalidKeyWithoutShowingThePrivateKey() {
        String truncated = PRIVATE_KEY.substring(0, 20);

        assertThatIllegalStateException()
                .isThrownBy(() -> VapidKeys.from(vapid(PUBLIC_KEY, truncated, SUBJECT)))
                .withMessageContaining("COLOC_VAPID_PRIVATE_KEY")
                .withMessageNotContaining(truncated);
        assertThatIllegalStateException()
                .isThrownBy(() -> VapidKeys.from(vapid("pas-une-cle", PRIVATE_KEY, SUBJECT)))
                .withMessageContaining("COLOC_VAPID_PUBLIC_KEY");
        assertThatIllegalStateException()
                .isThrownBy(() -> VapidKeys.from(vapid(PUBLIC_KEY, "%%%", SUBJECT)))
                .withMessageContaining("COLOC_VAPID_PRIVATE_KEY");
    }

    @Test
    void refusesToStartWhenThePrivateKeyDoesNotMatchThePublicKey() {
        String otherPrivateKey = privateKey(EcKeys.generate());

        assertThatIllegalStateException()
                .isThrownBy(() -> VapidKeys.from(vapid(PUBLIC_KEY, otherPrivateKey, SUBJECT)))
                .withMessageContaining("ne correspondent pas")
                .withMessageNotContaining(otherPrivateKey);
    }

    @Test
    void refusesASubjectThatIsNeitherAMailtoNorAnHttpsUrl() {
        assertThatIllegalStateException()
                .isThrownBy(() -> VapidKeys.from(vapid(PUBLIC_KEY, PRIVATE_KEY, "coloc@example.com")))
                .withMessageContaining("COLOC_VAPID_SUBJECT");
        assertThat(VapidKeys.from(vapid(PUBLIC_KEY, PRIVATE_KEY, "https://coloc.example.com")))
                .isNotNull();
    }

    @Test
    void neverShowsThePrivateKeyWhenPrinted() {
        VapidKeys keys = Objects.requireNonNull(VapidKeys.from(vapid(PUBLIC_KEY, PRIVATE_KEY, SUBJECT)));

        assertThat(String.valueOf(keys)).doesNotContain(PRIVATE_KEY);
        assertThat(Arrays.toString(new Object[] {keys})).doesNotContain(PRIVATE_KEY);
    }
}
