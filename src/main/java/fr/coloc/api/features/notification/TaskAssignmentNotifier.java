package fr.coloc.api.features.notification;

import java.time.Clock;
import java.time.ZonedDateTime;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import fr.coloc.api.features.task.TaskService;
import fr.coloc.api.features.task.TasksAssignedEvent;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Prévient les colocataires qui ont reçu des tâches : une notification par personne, listant toutes ses tâches non
 * faites ({@link TaskAssignmentNotification}).
 * <p>
 * Les événements sont traités un par un, dans l'ordre, sur un fil dédié (et non par {@code @Async}, dont les fils
 * travaillent en parallèle). Chaque traitement relit les tâches au moment où il passe : le dernier voit tous les
 * commits précédents, et sa notification, qui remplace les autres, est complète. En parallèle, le traitement d'une
 * première réinitialisation pourrait lire avant le commit d'une seconde (le lundi : hebdo puis bi-hebdo) et écraser
 * la notification complète.
 */
@Component
class TaskAssignmentNotifier {

    private static final Logger log = LoggerFactory.getLogger(TaskAssignmentNotifier.class);

    private final TaskService taskService;
    private final NotificationService notificationService;
    private final Clock clock;
    private final ExecutorService queue = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().name("task-notifications").factory());

    TaskAssignmentNotifier(TaskService taskService, NotificationService notificationService, Clock clock) {
        this.taskService = taskService;
        this.notificationService = notificationService;
        this.clock = clock;
    }

    /** Après le commit (rien si la transaction est annulée), en arrière-plan : la requête n'attend pas. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onTasksAssigned(TasksAssignedEvent event) {
        queue.execute(() -> notifyAssignees(event));
    }

    private void notifyAssignees(TasksAssignedEvent event) {
        for (int roommateId : event.roommateIds()) {
            try {
                TaskAssignmentNotification.of(taskService.findPendingFor(roommateId), ZonedDateTime.now(clock))
                        .ifPresent(notification -> notificationService.notifyRoommate(roommateId, notification));
            } catch (RuntimeException e) {
                log.warn("Notification des tâches du colocataire n°{} impossible : {}", roommateId, e.toString());
            }
        }
    }

    @PreDestroy
    void stop() {
        queue.shutdown();
    }
}
