package fr.coloc.api.task;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.IsoFields;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Tâches planifiées de réinitialisation (équivalent de {@code cron/scheduler.ts}).
 * <p>
 * Contrairement à la v1, les tâches sont relues à chaque exécution : une tâche ajoutée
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
        taskService.resetTasks(Recurrence.QUOTIDIEN);
    }

    /** Tous les lundis à 7h ; les tâches bi-hebdo uniquement les semaines ISO paires. */
    @Scheduled(cron = "0 0 7 * * MON")
    void weekly() {
        taskService.resetTasks(Recurrence.HEBDO);
        if (isEvenIsoWeek()) {
            taskService.resetTasks(Recurrence.BI_HEBDO);
        }
    }

    /** Le 1er de chaque mois à 1h. */
    @Scheduled(cron = "0 0 1 1 * *")
    void monthly() {
        taskService.resetTasks(Recurrence.MENSUEL);
    }

    /** Le 1er janvier, avril, juillet et octobre à 1h. */
    @Scheduled(cron = "0 0 1 1 */3 *")
    void quarterly() {
        taskService.resetTasks(Recurrence.TRI_MENSUEL);
    }

    boolean isEvenIsoWeek() {
        return LocalDate.now(clock).get(IsoFields.WEEK_OF_WEEK_BASED_YEAR) % 2 == 0;
    }
}
