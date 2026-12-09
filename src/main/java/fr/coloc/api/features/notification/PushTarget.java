package fr.coloc.api.features.notification;

import java.net.URI;
import java.util.UUID;

import fr.coloc.api.features.notification.models.PushSubscriptionEntity;

/** Appareil destinataire, lu dans la transaction de l'appelant et transmis à l'envoi asynchrone. */
record PushTarget(UUID subscriptionId, URI endpoint, String p256dh, String auth) {

    static PushTarget from(PushSubscriptionEntity subscription) {
        return new PushTarget(
                subscription.getId(),
                URI.create(subscription.getEndpoint()),
                subscription.getP256dh(),
                subscription.getAuth());
    }
}
