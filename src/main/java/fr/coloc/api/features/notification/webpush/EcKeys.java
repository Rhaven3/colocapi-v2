package fr.coloc.api.features.notification.webpush;

import java.math.BigInteger;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECFieldFp;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPrivateKeySpec;
import java.security.spec.ECPublicKeySpec;
import java.util.Arrays;

/** Clés EC P-256 au format brut du Web Push (point non compressé de 65 octets, scalaire de 32 octets). */
public final class EcKeys {

    static final int PUBLIC_KEY_LENGTH = 65;

    static final int PRIVATE_KEY_LENGTH = 32;

    private static final int COORDINATE_LENGTH = 32;

    private static final ECParameterSpec P256 = p256();

    private EcKeys() {}

    /** Clé publique à partir d'un point non compressé ({@code 0x04 || x || y}). */
    static ECPublicKey publicKey(byte[] raw) {
        BigInteger x = new BigInteger(1, Arrays.copyOfRange(raw, 1, 1 + COORDINATE_LENGTH));
        BigInteger y = new BigInteger(1, Arrays.copyOfRange(raw, 1 + COORDINATE_LENGTH, PUBLIC_KEY_LENGTH));
        // le JDK construit la clé sans vérifier que le point est sur la courbe
        if (!isOnCurve(x, y)) {
            throw new IllegalArgumentException("Le point n'est pas sur la courbe P-256");
        }
        try {
            return (ECPublicKey) keyFactory().generatePublic(new ECPublicKeySpec(new ECPoint(x, y), P256));
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Clé publique P-256 invalide", e);
        }
    }

    /** {@code y² = x³ + ax + b (mod p)}, avec des coordonnées dans le corps. */
    private static boolean isOnCurve(BigInteger x, BigInteger y) {
        BigInteger p = ((ECFieldFp) P256.getCurve().getField()).getP();
        if (x.compareTo(p) >= 0 || y.compareTo(p) >= 0) {
            return false;
        }
        BigInteger left = y.multiply(y).mod(p);
        BigInteger right = x.pow(3)
                .add(P256.getCurve().getA().multiply(x))
                .add(P256.getCurve().getB())
                .mod(p);
        return left.equals(right);
    }

    /** Clé privée à partir de son scalaire (32 octets, big-endian). */
    static ECPrivateKey privateKey(byte[] raw) {
        try {
            return (ECPrivateKey) keyFactory().generatePrivate(new ECPrivateKeySpec(new BigInteger(1, raw), P256));
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Clé privée P-256 invalide", e);
        }
    }

    /** Point non compressé de la clé publique ({@code 0x04 || x || y}, 65 octets). */
    public static byte[] raw(PublicKey key) {
        ECPoint point = ((ECPublicKey) key).getW();
        byte[] raw = new byte[PUBLIC_KEY_LENGTH];
        raw[0] = 0x04;
        copyCoordinate(point.getAffineX(), raw, 1);
        copyCoordinate(point.getAffineY(), raw, 1 + COORDINATE_LENGTH);
        return raw;
    }

    /** Nouvelle paire de clés P-256 aléatoire. */
    public static KeyPair generate() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
            generator.initialize(P256);
            return generator.generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("P-256 indisponible dans le JDK", e);
        }
    }

    /** Coordonnée sur exactement 32 octets : {@link BigInteger#toByteArray()} ajoute ou retire des zéros en tête. */
    private static void copyCoordinate(BigInteger coordinate, byte[] target, int offset) {
        byte[] bytes = coordinate.toByteArray();
        int length = Math.min(bytes.length, COORDINATE_LENGTH);
        System.arraycopy(bytes, bytes.length - length, target, offset + COORDINATE_LENGTH - length, length);
    }

    private static KeyFactory keyFactory() throws GeneralSecurityException {
        return KeyFactory.getInstance("EC");
    }

    private static ECParameterSpec p256() {
        try {
            AlgorithmParameters parameters = AlgorithmParameters.getInstance("EC");
            parameters.init(new ECGenParameterSpec("secp256r1"));
            return parameters.getParameterSpec(ECParameterSpec.class);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("P-256 indisponible dans le JDK", e);
        }
    }
}
