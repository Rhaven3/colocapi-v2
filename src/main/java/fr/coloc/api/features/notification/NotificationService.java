package fr.coloc.api.features.notification;

import java.util.Optional;

import fr.coloc.api.features.notification.models.VapidPublicKey;
import org.springframework.stereotype.Service;

/** Envoi des notifications Web Push aux appareils abonnés. */
@Service
public class NotificationService {

    private final Optional<VapidKeys> vapidKeys;

    NotificationService(Optional<VapidKeys> vapidKeys) {
        this.vapidKeys = vapidKeys;
    }

    /** Clé publique VAPID, dont les navigateurs ont besoin pour s'abonner. */
    public VapidPublicKey vapidPublicKey() {
        return new VapidPublicKey(
                vapidKeys.orElseThrow(NotificationsDisabledException::new).publicKey());
    }
}
