package fr.coloc.api.features.notification;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Envoie les notifications retenues pendant la plage calme. Toutes les minutes plutôt qu'une fois à l'heure
 * d'envoi : un redémarrage pendant la plage calme, ou à l'heure d'envoi, ne les perd pas.
 */
@Component
class PendingNotificationScheduler {

    private final NotificationService service;

    PendingNotificationScheduler(NotificationService service) {
        this.service = service;
    }

    @Scheduled(cron = "0 * * * * *", zone = "${coloc.time-zone}")
    void sendPending() {
        service.sendPending();
    }
}
