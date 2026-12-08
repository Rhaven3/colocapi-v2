package fr.coloc.api.features.task;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;

import fr.coloc.api.features.task.models.Recurrence;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Tâches planifiées de réinitialisation (remplace le {@code cron/scheduler.ts} de l'ancien backend).
 * <p>
 * Les heures sont celles du fuseau de la coloc ({@code coloc.time-zone}), quel que soit le fuseau de la JVM.
 * Les tâches sont relues en base à chaque exécution : une tâche ajoutée est prise en compte sans redémarrage.
 */
@Component
public class TaskResetScheduler {

    private static final String ZONE = "${coloc.time-zone}";

    /**
     * Lundi de référence des tâches bi-hebdomadaires : elles sont réinitialisées une semaine sur deux à partir de
     * cette date. C'est le lundi de la semaine ISO 2 de 2026, ce qui garde le calendrier des anciennes
     * « semaines ISO paires » jusqu'à fin 2026, sans le décalage de 3 semaines des années à 53 semaines.
     */
    static final LocalDate BIWEEKLY_REFERENCE_MONDAY = LocalDate.of(2026, 1, 5);

    private final TaskService taskService;
    private final Clock clock;

    public TaskResetScheduler(TaskService taskService, Clock clock) {
        this.taskService = taskService;
        this.clock = clock;
    }

    /** Tous les jours à 6h. */
    @Scheduled(cron = TaskCalendar.DAILY_CRON, zone = ZONE)
    void daily() {
        taskService.resetTasks(Recurrence.DAILY);
    }

    /** Tous les lundis à 7h ; les tâches bi-hebdo une semaine sur deux. */
    @Scheduled(cron = TaskCalendar.WEEKLY_CRON, zone = ZONE)
    void weekly() {
        taskService.resetTasks(Recurrence.WEEKLY);
        if (isBiweeklyWeek(LocalDate.now(clock))) {
            taskService.resetTasks(Recurrence.BIWEEKLY);
        }
    }

    /** Le 1er de chaque mois à 1h. */
    @Scheduled(cron = TaskCalendar.MONTHLY_CRON, zone = ZONE)
    void monthly() {
        taskService.resetTasks(Recurrence.MONTHLY);
    }

    /** Le 1er janvier, avril, juillet et octobre à 1h. */
    @Scheduled(cron = TaskCalendar.QUARTERLY_CRON, zone = ZONE)
    void quarterly() {
        taskService.resetTasks(Recurrence.QUARTERLY);
    }

    /**
     * Indique si la semaine de {@code date} est une semaine de réinitialisation des tâches bi-hebdomadaires :
     * nombre pair de semaines écoulées depuis {@link #BIWEEKLY_REFERENCE_MONDAY}.
     */
    static boolean isBiweeklyWeek(LocalDate date) {
        LocalDate monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        long weeks = ChronoUnit.WEEKS.between(BIWEEKLY_REFERENCE_MONDAY, monday);
        return Math.floorMod(weeks, 2) == 0;
    }
}
