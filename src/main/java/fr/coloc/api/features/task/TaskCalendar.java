package fr.coloc.api.features.task;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.Objects;

import fr.coloc.api.features.task.models.Recurrence;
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

    private static ZonedDateTime next(String cron, ZonedDateTime now) {
        // une expression cron valide a toujours une prochaine occurrence
        return Objects.requireNonNull(CronExpression.parse(cron).next(now));
    }
}
