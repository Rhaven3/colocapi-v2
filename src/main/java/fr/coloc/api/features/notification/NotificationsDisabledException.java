package fr.coloc.api.features.notification;

import fr.coloc.api.common.error.ApiException;
import org.springframework.http.HttpStatus;

/** Notifications désactivées : clés VAPID non configurées (503). */
public class NotificationsDisabledException extends ApiException {

    public NotificationsDisabledException() {
        super(
                HttpStatus.SERVICE_UNAVAILABLE,
                "notifications-disabled",
                "Notifications désactivées",
                "Les notifications ne sont pas configurées sur ce serveur (clés VAPID absentes)");
    }
}
