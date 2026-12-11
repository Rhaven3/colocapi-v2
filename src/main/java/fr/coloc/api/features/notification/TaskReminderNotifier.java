package fr.coloc.api.features.notification;

import java.time.Clock;
import java.time.ZonedDateTime;

import fr.coloc.api.config.ColocProperties;
import fr.coloc.api.features.roommate.RoommateService;
import fr.coloc.api.features.task.TaskService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Rappelle à chaque colocataire, une fois par jour à partir de l'heure d'envoi, ses tâches du jour et en retard
 * ({@link TaskReminderNotification}).
 * <p>
 * L'envoi est réservé dans {@link NotificationLog} avant d'être fait : deux exécutions ne l'envoient pas deux fois,
 * et un envoi qui échoue n'est pas retenté le même jour (un rappel manqué plutôt qu'un doublon).
 */
@Component
class TaskReminderNotifier {

    private static final Logger log = LoggerFactory.getLogger(TaskReminderNotifier.class);

    private final TaskService taskService;
    private final RoommateService roommateService;
    private final NotificationService notificationService;
    private final NotificationLog notificationLog;
    private final Clock clock;
    private final ColocProperties.Notifications settings;

    TaskReminderNotifier(
            TaskService taskService,
            RoommateService roommateService,
            NotificationService notificationService,
            NotificationLog notificationLog,
            Clock clock,
            ColocProperties properties) {
        this.taskService = taskService;
        this.roommateService = roommateService;
        this.notificationService = notificationService;
        this.notificationLog = notificationLog;
        this.clock = clock;
        this.settings = properties.notifications();
    }

    /**
     * Envoie le rappel du jour aux colocataires qui ne l'ont pas encore reçu, de l'heure d'envoi au début de la plage
     * calme. Rien en dehors : retenu, le rappel partirait le lendemain avec le contenu de la veille. Rien non plus
     * quand les notifications sont désactivées (sans rien réserver : les activer plus tard dans la journée enverra
     * le rappel).
     */
    void sendReminders() {
        ZonedDateTime now = ZonedDateTime.now(clock);
        if (!notificationService.isEnabled()
                || QuietHours.isQuiet(now.toLocalTime(), settings.quietStart(), settings.sendTime())) {
            return;
        }
        for (int roommateId : roommateService.findAllIds()) {
            try {
                if (notificationLog.claim(
                        TaskReminderNotification.TOPIC, Integer.toString(roommateId), now.toLocalDate())) {
                    TaskReminderNotification.of(taskService.findDueFor(roommateId), now)
                            .ifPresent(notification -> notificationService.notifyRoommate(roommateId, notification));
                }
            } catch (RuntimeException e) {
                log.warn("Rappel des tâches du colocataire n°{} impossible : {}", roommateId, e.toString());
            }
        }
    }
}
