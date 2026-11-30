package fr.coloc.api.task;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.IsoFields;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Tâches planifiées de réinitialisation (remplace le {@code cron/scheduler.ts} de l'ancien backend).
 * <p>
 * Les tâches sont relues à chaque exécution : une tâche ajoutée
 * dans le fichier est prise en compte sans redémarrage.
 */
@Component
public class TaskResetScheduler {

    private final TaskService taskService;
    private final Clock clock;

    public TaskResetScheduler(TaskService taskService, Clock clock) {
        this.taskService = taskService;
        this.clock = clock;
    }

    /** Tous les jours à 6h. */
    @Scheduled(cron = "0 0 6 * * *")
    void daily() {
        taskService.resetTasks(Recurrence.DAILY);
    }

    /** Tous les lundis à 7h ; les tâches bi-hebdo uniquement les semaines ISO paires. */
    @Scheduled(cron = "0 0 7 * * MON")
    void weekly() {
        taskService.resetTasks(Recurrence.WEEKLY);
        if (isEvenIsoWeek()) {
            taskService.resetTasks(Recurrence.BIWEEKLY);
        }
    }

    /** Le 1er de chaque mois à 1h. */
    @Scheduled(cron = "0 0 1 1 * *")
    void monthly() {
        taskService.resetTasks(Recurrence.MONTHLY);
    }

    /** Le 1er janvier, avril, juillet et octobre à 1h. */
    @Scheduled(cron = "0 0 1 1 */3 *")
    void quarterly() {
        taskService.resetTasks(Recurrence.QUARTERLY);
    }

    boolean isEvenIsoWeek() {
        return LocalDate.now(clock).get(IsoFields.WEEK_OF_WEEK_BASED_YEAR) % 2 == 0;
    }
}
