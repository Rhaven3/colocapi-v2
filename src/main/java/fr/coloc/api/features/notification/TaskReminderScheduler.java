package fr.coloc.api.features.notification;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Rappel quotidien des tâches ({@link TaskReminderNotifier}). Toutes les minutes plutôt qu'une fois à l'heure
 * d'envoi : un redémarrage à cette heure-là ne fait pas sauter le rappel, et {@link NotificationLog} garantit un
 * seul envoi par jour.
 * <p>
 * Publique pour que les tests d'autres packages puissent la remplacer : elle tournerait avec l'horloge réelle.
 */
@Component
public class TaskReminderScheduler {

    private final TaskReminderNotifier notifier;

    TaskReminderScheduler(TaskReminderNotifier notifier) {
        this.notifier = notifier;
    }

    @Scheduled(cron = "0 * * * * *", zone = "${coloc.time-zone}")
    void sendReminders() {
        notifier.sendReminders();
    }
}
