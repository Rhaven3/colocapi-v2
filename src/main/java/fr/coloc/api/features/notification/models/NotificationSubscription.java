package fr.coloc.api.features.notification.models;

import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Abonnement Web Push d'un appareil. Nommé ainsi, et non {@code PushSubscription}, pour ne pas entrer en collision
 * avec le type {@code PushSubscription} du navigateur, utilisé au même endroit dans le frontend.
 */
@Schema(description = "Abonnement d'un appareil aux notifications")
public record NotificationSubscription(
        @Schema(description = "Colocataire qui reçoit les notifications de cet appareil", example = "1")
        int roommateId,

        @Schema(
                description = "Adresse de l'appareil auprès de son service de push",
                example = "https://fcm.googleapis.com/fcm/send/dQw4w9WgXcQ:APA91b")
        String endpoint,

        @Schema(example = "2026-12-09T18:30:00Z") Instant createdAt) {

    public static NotificationSubscription from(PushSubscriptionEntity entity) {
        return new NotificationSubscription(entity.getRoommate().getId(), entity.getEndpoint(), entity.getCreatedAt());
    }
}
