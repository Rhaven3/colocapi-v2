package fr.coloc.api.features.notification.webpush;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.SecureRandom;
import javax.crypto.Cipher;
import javax.crypto.KDF;
import javax.crypto.KeyAgreement;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.HKDFParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Chiffrement d'un message Web Push (RFC 8291), au codage {@code aes128gcm} de la RFC 8188 : un seul
 * enregistrement, précédé d'un en-tête qui porte le sel et la clé publique éphémère du serveur.
 */
public final class WebPushEncryption {

    private static final int SALT_LENGTH = 16;

    private static final int RECORD_SIZE = 4096;

    private static final int TAG_BITS = 128;

    /** Délimiteur du dernier (et seul) enregistrement, sans remplissage. */
    private static final byte LAST_RECORD = 0x02;

    private static final SecureRandom RANDOM = new SecureRandom();

    private WebPushEncryption() {}

    /** Chiffre le message avec une clé éphémère et un sel aléatoires, renouvelés à chaque message. */
    public static byte[] encrypt(byte[] plaintext, byte[] userAgentPublicKey, byte[] authSecret) {
        byte[] salt = new byte[SALT_LENGTH];
        RANDOM.nextBytes(salt);
        return encrypt(plaintext, userAgentPublicKey, authSecret, EcKeys.generate(), salt);
    }

    /** Chiffre le message avec la clé et le sel donnés (fixés par les tests pour reproduire la RFC). */
    static byte[] encrypt(
            byte[] plaintext,
            byte[] userAgentPublicKey,
            byte[] authSecret,
            KeyPair applicationServerKeys,
            byte[] salt) {
        byte[] applicationServerPublicKey = EcKeys.raw(applicationServerKeys.getPublic());
        try {
            KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
            agreement.init(applicationServerKeys.getPrivate());
            agreement.doPhase(EcKeys.publicKey(userAgentPublicKey), true);
            byte[] ecdhSecret = agreement.generateSecret();

            byte[] keyInfo = concat(ascii("WebPush: info\0"), userAgentPublicKey, applicationServerPublicKey);
            byte[] ikm = hkdf(authSecret, ecdhSecret, keyInfo, 32);
            byte[] contentEncryptionKey = hkdf(salt, ikm, ascii("Content-Encoding: aes128gcm\0"), 16);
            byte[] nonce = hkdf(salt, ikm, ascii("Content-Encoding: nonce\0"), 12);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(
                    Cipher.ENCRYPT_MODE,
                    new SecretKeySpec(contentEncryptionKey, "AES"),
                    new GCMParameterSpec(TAG_BITS, nonce));
            byte[] ciphertext = cipher.doFinal(concat(plaintext, new byte[] {LAST_RECORD}));

            return concat(
                    salt,
                    ByteBuffer.allocate(4).putInt(RECORD_SIZE).array(),
                    new byte[] {(byte) applicationServerPublicKey.length},
                    applicationServerPublicKey,
                    ciphertext);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Chiffrement Web Push impossible", e);
        }
    }

    /** HKDF-SHA256 : extraction avec {@code salt}, puis expansion de {@code length} octets avec {@code info}. */
    private static byte[] hkdf(byte[] salt, byte[] ikm, byte[] info, int length) throws GeneralSecurityException {
        return KDF.getInstance("HKDF-SHA256")
                .deriveData(
                        HKDFParameterSpec.ofExtract().addIKM(ikm).addSalt(salt).thenExpand(info, length));
    }

    private static byte[] ascii(String value) {
        return value.getBytes(StandardCharsets.US_ASCII);
    }

    private static byte[] concat(byte[]... parts) {
        int length = 0;
        for (byte[] part : parts) {
            length += part.length;
        }
        ByteBuffer buffer = ByteBuffer.allocate(length);
        for (byte[] part : parts) {
            buffer.put(part);
        }
        return buffer.array();
    }
}
