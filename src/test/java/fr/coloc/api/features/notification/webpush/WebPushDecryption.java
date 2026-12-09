package fr.coloc.api.features.notification.webpush;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.interfaces.ECPublicKey;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.KDF;
import javax.crypto.KeyAgreement;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.HKDFParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** Déchiffrement d'un message Web Push côté navigateur (RFC 8291), pour lire ce que le serveur envoie. */
public final class WebPushDecryption {

    private WebPushDecryption() {}

    public static String decrypt(byte[] body, KeyPair userAgentKeys, byte[] authSecret) throws Exception {
        ByteBuffer buffer = ByteBuffer.wrap(body);
        byte[] salt = new byte[16];
        buffer.get(salt);
        buffer.getInt(); // taille d'enregistrement
        byte[] applicationServerPublicKey = new byte[buffer.get()];
        buffer.get(applicationServerPublicKey);
        byte[] ciphertext = new byte[buffer.remaining()];
        buffer.get(ciphertext);

        ECPublicKey serverKey = EcKeys.publicKey(applicationServerPublicKey);
        KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
        agreement.init(userAgentKeys.getPrivate());
        agreement.doPhase(serverKey, true);
        byte[] ecdhSecret = agreement.generateSecret();

        byte[] userAgentPublicKey = EcKeys.raw(userAgentKeys.getPublic());
        byte[] keyInfo = ByteBuffer.allocate(14 + 65 + 65)
                .put("WebPush: info\0".getBytes(StandardCharsets.US_ASCII))
                .put(userAgentPublicKey)
                .put(applicationServerPublicKey)
                .array();
        byte[] ikm = hkdf(authSecret, ecdhSecret, keyInfo, 32);
        byte[] key = hkdf(salt, ikm, "Content-Encoding: aes128gcm\0".getBytes(StandardCharsets.US_ASCII), 16);
        byte[] nonce = hkdf(salt, ikm, "Content-Encoding: nonce\0".getBytes(StandardCharsets.US_ASCII), 12);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
        byte[] record = cipher.doFinal(ciphertext);
        // dernier enregistrement : délimiteur 0x02, puis remplissage éventuel de zéros
        int end = record.length - 1;
        while (record[end] == 0) {
            end--;
        }
        if (record[end] != 0x02) {
            throw new IllegalStateException("Délimiteur de dernier enregistrement absent");
        }
        return new String(Arrays.copyOf(record, end), StandardCharsets.UTF_8);
    }

    private static byte[] hkdf(byte[] salt, byte[] ikm, byte[] info, int length) throws Exception {
        return KDF.getInstance("HKDF-SHA256")
                .deriveData(
                        HKDFParameterSpec.ofExtract().addIKM(ikm).addSalt(salt).thenExpand(info, length));
    }
}
