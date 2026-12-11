package fr.coloc.api.features.task;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Objects;
import java.util.Optional;

import fr.coloc.api.features.task.models.AssignedTask.Timing;
import fr.coloc.api.features.task.models.Recurrence;
import org.jspecify.annotations.Nullable;
import org.springframework.scheduling.support.CronExpression;

/**
 * Calendrier des réinitialisations planifiées des tâches : les expressions cron de {@link TaskResetScheduler}, et le
 * calcul de la prochaine réinitialisation d'une tâche à partir des mêmes expressions.
 */
final class TaskCalendar {

    /** Tous les jours à 6h. */
    static final String DAILY_CRON = "0 0 6 * * *";

    /** Tous les lundis à 7h (les tâches bi-hebdo une semaine sur deux, voir {@link TaskResetScheduler}). */
    static final String WEEKLY_CRON = "0 0 7 * * MON";

    /** Le 1er de chaque mois à 1h. */
    static final String MONTHLY_CRON = "0 0 1 1 * *";

    /** Le 1er janvier, avril, juillet et octobre à 1h. */
    static final String QUARTERLY_CRON = "0 0 1 1 */3 *";

    /** Avance possible d'une tâche planifiée sur son heure (dérive de l'horloge système). */
    static final Duration RESET_TOLERANCE = Duration.ofMinutes(1);

    private TaskCalendar() {}

    /**
     * Instant de la prochaine réinitialisation planifiée des tâches de cette récurrence, strictement après
     * {@code now} (dans le fuseau de {@code now}, celui de la coloc).
     */
    static Instant nextReset(Recurrence recurrence, ZonedDateTime now) {
        ZonedDateTime next = switch (recurrence) {
            case DAILY -> next(DAILY_CRON, now);
            case WEEKLY -> next(WEEKLY_CRON, now);
            case BIWEEKLY -> {
                ZonedDateTime monday = next(WEEKLY_CRON, now);
                yield TaskResetScheduler.isBiweeklyWeek(monday.toLocalDate()) ? monday : monday.plusWeeks(1);
            }
            case MONTHLY -> next(MONTHLY_CRON, now);
            case QUARTERLY -> next(QUARTERLY_CRON, now);
        };
        return next.toInstant();
    }

    /**
     * Dernière réinitialisation planifiée des tâches de cette récurrence, au plus tard à {@code now} : le début de la
     * période en cours.
     */
    static ZonedDateTime previousReset(Recurrence recurrence, ZonedDateTime now) {
        ZonedDateTime previous = now.minusDays(longestPeriodInDays(recurrence));
        ZonedDateTime next = next(previous, recurrence);
        while (!next.isAfter(now)) {
            previous = next;
            next = next(previous, recurrence);
        }
        return previous;
    }

    /**
     * Période d'une tâche non faite : à venir si elle a été passée en avance ({@code dueFrom} futur), en retard si
     * elle date d'avant la dernière réinitialisation de sa récurrence, sinon de la période en cours (y compris
     * quand elle n'a jamais été passée au suivant, {@code dueFrom} {@code null}). Une réinitialisation déclenchée
     * un peu avant son heure ({@link #RESET_TOLERANCE}) compte pour la période qu'elle ouvre.
     */
    static Timing timing(Recurrence recurrence, @Nullable Instant dueFrom, ZonedDateTime now) {
        if (dueFrom == null) {
            return Timing.CURRENT;
        }
        if (dueFrom.isAfter(now.toInstant())) {
            return Timing.UPCOMING;
        }
        Instant periodStart = previousReset(recurrence, now).toInstant();
        return dueFrom.isBefore(periodStart.minus(RESET_TOLERANCE)) ? Timing.LATE : Timing.CURRENT;
    }

    /** Durée maximale d'une période, en jours (un jour de plus pour les changements d'heure). */
    private static int longestPeriodInDays(Recurrence recurrence) {
        return switch (recurrence) {
            case DAILY -> 2;
            case WEEKLY -> 8;
            case BIWEEKLY -> 15;
            case MONTHLY -> 32;
            case QUARTERLY -> 93;
        };
    }

    private static ZonedDateTime next(ZonedDateTime after, Recurrence recurrence) {
        return nextReset(recurrence, after).atZone(after.getZone());
    }

    /**
     * Jour où faire une tâche à faire à partir de {@code start} (début de sa période) : son jour suggéré dans la
     * période, sinon le dernier jour de la période. Une tâche quotidienne est à faire le jour même.
     *
     * @param preferredDayOfWeek jour suggéré, 1 = lundi … 7 = dimanche
     */
    static LocalDate dueOn(Recurrence recurrence, @Nullable Integer preferredDayOfWeek, ZonedDateTime start) {
        if (preferredDayOfWeek == null || recurrence == Recurrence.DAILY) {
            return LocalDate.ofInstant(nextReset(recurrence, start), start.getZone())
                    .minusDays(1);
        }
        return start.toLocalDate().with(TemporalAdjusters.nextOrSame(DayOfWeek.of(preferredDayOfWeek)));
    }

    /**
     * Jour où faire une tâche, vu depuis {@code now} : dans la période qui commence à son {@code dueFrom}, ou dans la
     * période en cours si elle n'a jamais été passée au suivant ({@code dueFrom} {@code null}). C'est le jour affiché
     * par le front. Comme pour {@link #timing}, une réinitialisation déclenchée un peu avant son heure
     * ({@link #RESET_TOLERANCE}) ouvre la période qui suit.
     */
    static LocalDate dueOn(
            Recurrence recurrence, @Nullable Integer preferredDayOfWeek, @Nullable Instant dueFrom, ZonedDateTime now) {
        ZonedDateTime start =
                dueFrom != null ? dueFrom.plus(RESET_TOLERANCE).atZone(now.getZone()) : previousReset(recurrence, now);
        return dueOn(recurrence, preferredDayOfWeek, start);
    }

    /**
     * Jour à rappeler d'une tâche non faite : son jour où la faire ({@link #dueOn(Recurrence, Integer, Instant,
     * ZonedDateTime)}) s'il est aujourd'hui (tâche du jour) ou passé (en retard). Vide pour une tâche quotidienne,
     * passée en avance ou dont le jour est encore à venir.
     */
    static Optional<LocalDate> reminderDay(
            Recurrence recurrence, @Nullable Integer preferredDayOfWeek, @Nullable Instant dueFrom, ZonedDateTime now) {
        if (recurrence == Recurrence.DAILY || (dueFrom != null && dueFrom.isAfter(now.toInstant()))) {
            return Optional.empty();
        }
        LocalDate dueOn = dueOn(recurrence, preferredDayOfWeek, dueFrom, now);
        return dueOn.isAfter(now.toLocalDate()) ? Optional.empty() : Optional.of(dueOn);
    }

    private static ZonedDateTime next(String cron, ZonedDateTime now) {
        // une expression cron valide a toujours une prochaine occurrence
        return Objects.requireNonNull(CronExpression.parse(cron).next(now));
    }
}
