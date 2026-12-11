package fr.coloc.api.features.notification;

import java.time.LocalTime;

import fr.coloc.api.config.ColocProperties;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.stereotype.Component;

/**
 * Rappel quotidien des tâches ({@link TaskReminderNotifier}) : une fois par jour à l'heure d'envoi, et au démarrage
 * pour rattraper un rappel manqué pendant que l'API était arrêtée ({@link NotificationLog} garantit un seul envoi
 * par jour).
 * <p>
 * Publique pour que les tests d'autres packages puissent la remplacer : elle tournerait avec l'horloge réelle.
 */
@Component
public class TaskReminderScheduler implements SchedulingConfigurer {

    private final TaskReminderNotifier notifier;
    private final ColocProperties properties;

    TaskReminderScheduler(TaskReminderNotifier notifier, ColocProperties properties) {
        this.notifier = notifier;
        this.properties = properties;
    }

    /**
     * À l'heure d'envoi et 30 secondes : déclenchée un peu en avance (dérive de l'horloge système), la tâche
     * tomberait encore dans la plage calme et le rappel du jour serait perdu.
     */
    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        LocalTime sendTime = properties.notifications().sendTime();
        String cron = "30 %d %d * * *".formatted(sendTime.getMinute(), sendTime.getHour());
        registrar.addTriggerTask(notifier::sendReminders, new CronTrigger(cron, properties.timeZone()));
    }

    /** Hors de la plage d'envoi, ou rappel déjà parti aujourd'hui, ne fait rien. */
    @EventListener(ApplicationReadyEvent.class)
    void catchUpOnStartup() {
        notifier.sendReminders();
    }
}
