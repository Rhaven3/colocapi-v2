package fr.coloc.api.features.notification;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import fr.coloc.api.features.notification.models.Notification;
import fr.coloc.api.features.task.models.AssignedTask;
import fr.coloc.api.features.task.models.AssignedTask.Timing;
import fr.coloc.api.features.task.models.Recurrence;

/**
 * Notification des tâches d'un colocataire : toutes ses tâches non faites, et pas seulement celles qu'il vient de
 * recevoir. Elle remplace la précédente (même tag et même topic) sans rien perdre, même quand plusieurs
 * réinitialisations tombent avant la fin de la plage calme.
 */
final class TaskAssignmentNotification {

    static final String TOPIC = "tasks-assigned";

    private static final Locale FRENCH = Locale.FRENCH;

    /** Longueur maximale du corps d'une {@link Notification}. */
    private static final int MAX_BODY_LENGTH = 1000;

    private TaskAssignmentNotification() {}

    /**
     * Notification listant les tâches, regroupées : en retard, de la période en cours (par récurrence), puis à
     * venir (par jour). Gardée par le service de push jusqu'à la plus proche réinitialisation : elle n'a plus de sens
     * au-delà. Vide s'il n'y a aucune tâche.
     */
    static Optional<Notification> of(List<AssignedTask> tasks, ZonedDateTime now) {
        if (tasks.isEmpty()) {
            return Optional.empty();
        }
        Map<String, List<String>> groups = new LinkedHashMap<>();
        tasks.stream().filter(task -> task.timing() == Timing.LATE).forEach(task -> add(groups, "En retard", task));
        for (Recurrence recurrence : Recurrence.values()) {
            tasks.stream()
                    .filter(task -> task.timing() == Timing.CURRENT && task.recurrence() == recurrence)
                    .forEach(task -> add(groups, current(recurrence), task));
        }
        tasks.stream()
                .filter(task -> task.timing() == Timing.UPCOMING)
                .sorted(Comparator.comparing(task -> startsOn(task, now)))
                .forEach(task -> add(groups, upcoming(startsOn(task, now), now.toLocalDate()), task));

        List<String> lines = new ArrayList<>();
        groups.forEach((label, names) -> lines.add(label + " : " + String.join(", ", names)));
        Instant expiry = tasks.stream()
                .map(AssignedTask::nextReset)
                .min(Comparator.naturalOrder())
                .orElseThrow();
        return Optional.of(new Notification(
                "🧹 Tâches à faire",
                fit(String.join("\n", lines)),
                "/",
                TOPIC,
                Duration.between(now.toInstant(), expiry),
                TOPIC));
    }

    /** Coupe un corps trop long pour une notification, terminé par « … ». */
    private static String fit(String body) {
        if (body.length() <= MAX_BODY_LENGTH) {
            return body;
        }
        int end = MAX_BODY_LENGTH - 1;
        if (Character.isHighSurrogate(body.charAt(end - 1))) {
            end--;
        }
        return body.substring(0, end) + "…";
    }

    private static void add(Map<String, List<String>> groups, String label, AssignedTask task) {
        groups.computeIfAbsent(label, key -> new ArrayList<>()).add(task.name());
    }

    private static LocalDate startsOn(AssignedTask task, ZonedDateTime now) {
        return Objects.requireNonNullElse(task.startsOn(), now.toLocalDate());
    }

    private static String current(Recurrence recurrence) {
        return switch (recurrence) {
            case DAILY -> "Aujourd'hui";
            case WEEKLY -> "Cette semaine";
            case BIWEEKLY -> "Ces deux semaines";
            case MONTHLY -> "Ce mois-ci";
            case QUARTERLY -> "Ce trimestre";
        };
    }

    /** « À partir de demain », « de lundi » dans la semaine qui vient, sinon « du 1er janvier ». */
    private static String upcoming(LocalDate startsOn, LocalDate today) {
        long days = ChronoUnit.DAYS.between(today, startsOn);
        if (days <= 0) {
            return "À partir d'aujourd'hui";
        }
        if (days == 1) {
            return "À partir de demain";
        }
        if (days < 7) {
            return "À partir de " + startsOn.getDayOfWeek().getDisplayName(TextStyle.FULL, FRENCH);
        }
        int day = startsOn.getDayOfMonth();
        return "À partir du " + (day == 1 ? "1er" : Integer.toString(day)) + " "
                + startsOn.getMonth().getDisplayName(TextStyle.FULL, FRENCH);
    }
}
