package fr.coloc.api.features.notification;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import fr.coloc.api.features.notification.models.Notification;
import fr.coloc.api.features.task.models.DueTask;

/**
 * Rappel quotidien d'un colocataire : ses tâches du jour puis ses tâches en retard, en une seule notification
 * (« Aujourd'hui : Aspirateur · En retard : Poubelles (2 j) »).
 */
final class TaskReminderNotification {

    static final String TOPIC = "tasks-today";

    private TaskReminderNotification() {}

    /**
     * Notification des tâches à rappeler, dans l'ordre donné. Gardée par le service de push jusqu'à minuit : le
     * lendemain, « Aujourd'hui » serait faux, et le rappel suivant la remplace. Vide s'il n'y a aucune tâche.
     */
    static Optional<Notification> of(List<DueTask> tasks, ZonedDateTime now) {
        if (tasks.isEmpty()) {
            return Optional.empty();
        }
        LocalDate today = now.toLocalDate();
        List<String> todays = new ArrayList<>();
        List<String> late = new ArrayList<>();
        for (DueTask task : tasks) {
            if (task.dueOn().isBefore(today)) {
                late.add(task.name() + " (" + ChronoUnit.DAYS.between(task.dueOn(), today) + " j)");
            } else {
                todays.add(task.name());
            }
        }
        List<String> groups = new ArrayList<>();
        if (!todays.isEmpty()) {
            groups.add("Aujourd'hui : " + String.join(", ", todays));
        }
        if (!late.isEmpty()) {
            groups.add("En retard : " + String.join(", ", late));
        }
        ZonedDateTime midnight = today.plusDays(1).atStartOfDay(now.getZone());
        return Optional.of(new Notification(
                "🧹 Tâches du jour",
                TaskAssignmentNotification.fit(String.join(" · ", groups)),
                "/",
                TOPIC,
                Duration.between(now, midnight),
                TOPIC));
    }
}
