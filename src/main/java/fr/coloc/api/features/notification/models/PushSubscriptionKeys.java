package fr.coloc.api.features.notification.models;

import fr.coloc.api.features.notification.webpush.Base64UrlBytes;
import fr.coloc.api.features.notification.webpush.P256PublicKey;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/** Clés de chiffrement fournies par le navigateur ({@code PushSubscription.getKey()}), en base64url. */
@Schema(name = "PushSubscriptionKeys", description = "Clés de chiffrement de l'appareil")
public record PushSubscriptionKeys(
        @Schema(
                description = "Clé publique P-256 du navigateur (point non compressé de 65 octets)",
                example = "BDgJb8LCEDBc5UsaDQ_MvsQejrh-aofhS37TmV0EOFvTF_2dynOAyH-KHOyfpIOa6cepiNpZVQSl7mbq3mncfA8",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull
        @P256PublicKey
        String p256dh,

        @Schema(
                description = "Secret d'authentification (16 octets)",
                example = "d207TuRf63gZAO82GmHKyg",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull
        @Base64UrlBytes(16)
        String auth) {}
