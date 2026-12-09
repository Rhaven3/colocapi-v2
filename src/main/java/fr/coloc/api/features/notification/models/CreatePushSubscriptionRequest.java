package fr.coloc.api.features.notification.models;

import fr.coloc.api.features.notification.webpush.PushServiceEndpoint;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(name = "CreatePushSubscription", description = "Abonnement d'un appareil aux notifications d'un colocataire")
public record CreatePushSubscriptionRequest(
        @Schema(
                description = "Colocataire choisi sur l'appareil (« je suis … »), sans vérification",
                example = "1",
                requiredMode = Schema.RequiredMode.REQUIRED)
        int roommateId,

        @Schema(
                description = "Endpoint de l'abonnement du navigateur : une URL https d'un service de push connu"
                        + " (Google, Apple, Mozilla, Microsoft)",
                example = "https://fcm.googleapis.com/fcm/send/dQw4w9WgXcQ:APA91b",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull
        @Size(max = 2048)
        @PushServiceEndpoint
        String endpoint,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Valid
        PushSubscriptionKeys keys) {}
