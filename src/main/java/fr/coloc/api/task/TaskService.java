package fr.coloc.api.task;

import java.util.List;

import fr.coloc.api.roommate.RoommateService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class TaskService {

    private static final Logger log = LoggerFactory.getLogger(TaskService.class);

    private final TaskRepository repository;
    private final RoommateService roommateService;

    public TaskService(TaskRepository repository, RoommateService roommateService) {
        this.repository = repository;
        this.roommateService = roommateService;
    }

    public List<Task> findAll() {
        return repository.findAll();
    }

    /**
     * Inverse l'état « fait » d'une tâche.
     *
     * @return la liste complète des tâches (comportement de la v1)
     */
    public List<Task> toggle(int id) {
        if (repository.findAll().stream().noneMatch(t -> t.id() == id)) {
            throw new TaskNotFoundException(id);
        }
        return repository.updateEach(task -> task.id() == id ? task.toggled() : task);
    }

    /** Réinitialise et réassigne toutes les tâches ayant la récurrence donnée. */
    public void resetTasks(Recurrence recurrence) {
        log.info("Réinitialisation des tâches « {} »", recurrence.value());
        repository.findAll().stream()
                .filter(task -> task.recurrence() == recurrence)
                .forEach(task -> assignAndReset(task.id()));
    }

    /**
     * Si la tâche est faite : la remet à « non faite » et l'assigne au colocataire suivant.
     * Une tâche non faite garde son assignation (comme en v1).
     */
    public void assignAndReset(int id) {
        int roommateCount = roommateService.findAll().size();
        if (roommateCount == 0) {
            log.warn("Aucun colocataire : tâche n°{} non réassignée", id);
            return;
        }
        boolean[] updated = {false};
        repository.updateEach(task -> {
            if (task.id() != id || !task.hasBeenDone()) {
                return task;
            }
            updated[0] = true;
            return task.resetAndAssignTo(nextRoommate(task.roommateAssigned(), roommateCount));
        });
        if (updated[0]) {
            log.info("Tâche n°{} réinitialisée et réassignée", id);
        } else {
            log.info("Tâche n°{} non faite : pas de réassignation", id);
        }
    }

    /** Formule de rotation reprise telle quelle de la v1. */
    static int nextRoommate(Integer currentRoommate, int roommateCount) {
        int current = currentRoommate == null ? -1 : currentRoommate;
        return ((current + 1) % roommateCount) + 1;
    }
}
