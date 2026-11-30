package fr.coloc.api.task;

import java.util.List;

import fr.coloc.api.common.error.NotFoundException;
import fr.coloc.api.roommate.Roommate;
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

    public Task findById(int id) {
        return repository.findById(id).orElseThrow(() -> notFound(id));
    }

    /** Applique un JSON Merge Patch : seuls les champs présents dans la requête sont modifiés. */
    public Task update(int id, UpdateTaskRequest request) {
        findById(id);
        if (request.getAssigneeId() != null) {
            roommateService.requireExisting(request.getAssigneeId());
        }
        return repository.update(id, task -> {
            Task updated = task;
            if (request.getDone() != null) {
                updated = updated.withDone(request.getDone());
            }
            if (request.getAssigneeId() != null) {
                updated = updated.withAssigneeId(request.getAssigneeId());
            }
            return updated;
        }).orElseThrow(() -> notFound(id));
    }

    /** Réinitialise et réassigne toutes les tâches ayant la récurrence donnée. */
    public void resetTasks(Recurrence recurrence) {
        log.info("Réinitialisation des tâches {}", recurrence);
        repository.findAll().stream()
                .filter(task -> task.recurrence() == recurrence)
                .forEach(task -> assignAndReset(task.id()));
    }

    /**
     * Si la tâche est faite : la remet à « non faite » et l'assigne au colocataire suivant.
     * Une tâche non faite garde son assignation.
     */
    public void assignAndReset(int id) {
        List<Integer> roommateIds = roommateService.findAll().stream().map(Roommate::id).sorted().toList();
        if (roommateIds.isEmpty()) {
            log.warn("Aucun colocataire : tâche n°{} non réassignée", id);
            return;
        }
        boolean[] updated = {false};
        repository.update(id, task -> {
            if (!task.done()) {
                return task;
            }
            updated[0] = true;
            return task.withDone(false).withAssigneeId(nextAssignee(task.assigneeId(), roommateIds));
        });
        log.info(updated[0] ? "Tâche n°{} réinitialisée et réassignée" : "Tâche n°{} non faite : pas de réassignation", id);
    }

    /**
     * Colocataire suivant dans l'ordre des identifiants (1 → 2 → 3 → 1…).
     * Si l'assigné n'existe plus (colocataire parti), la rotation repart du premier colocataire.
     *
     * @param roommateIds identifiants des colocataires, triés et non vides
     */
    static int nextAssignee(int currentAssignee, List<Integer> roommateIds) {
        int index = roommateIds.indexOf(currentAssignee);
        return index < 0 ? roommateIds.getFirst() : roommateIds.get((index + 1) % roommateIds.size());
    }

    private static NotFoundException notFound(int id) {
        return new NotFoundException("Tâche n°" + id + " introuvable");
    }
}
