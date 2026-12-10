package fr.coloc.api.features.notification;

import java.time.Clock;
import java.time.ZonedDateTime;

import fr.coloc.api.features.task.TaskService;
import fr.coloc.api.features.task.TasksAssignedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Prévient les colocataires qui ont reçu des tâches : une notification par personne, listant toutes ses tâches non
 * faites ({@link TaskAssignmentNotification}).
 */
@Component
class TaskAssignmentNotifier {

    private static final Logger log = LoggerFactory.getLogger(TaskAssignmentNotifier.class);

    private final TaskService taskService;
    private final NotificationService notificationService;
    private final Clock clock;

    TaskAssignmentNotifier(TaskService taskService, NotificationService notificationService, Clock clock) {
        this.taskService = taskService;
        this.notificationService = notificationService;
        this.clock = clock;
    }

    /** Après le commit (rien si la transaction est annulée), en arrière-plan : la requête n'attend pas. */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onTasksAssigned(TasksAssignedEvent event) {
        for (int roommateId : event.roommateIds()) {
            try {
                TaskAssignmentNotification.of(taskService.findPendingFor(roommateId), ZonedDateTime.now(clock))
                        .ifPresent(notification -> notificationService.notifyRoommate(roommateId, notification));
            } catch (RuntimeException e) {
                log.warn("Notification des tâches du colocataire n°{} impossible : {}", roommateId, e.toString());
            }
        }
    }
}
