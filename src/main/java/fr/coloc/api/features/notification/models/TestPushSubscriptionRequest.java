package fr.coloc.api.features.notification.models;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(name = "TestPushSubscription", description = "Appareil auquel envoyer une notification de test")
public record TestPushSubscriptionRequest(
        @Schema(
                description = "Endpoint de l'abonnement du navigateur",
                example = "https://fcm.googleapis.com/fcm/send/dQw4w9WgXcQ:APA91b",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank
        String endpoint) {}
