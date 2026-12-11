package fr.coloc.api.features.task;

import java.time.Clock;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import fr.coloc.api.common.error.NotFoundException;
import fr.coloc.api.features.roommate.RoommateLeavingEvent;
import fr.coloc.api.features.roommate.RoommateService;
import fr.coloc.api.features.task.models.AssignedTask;
import fr.coloc.api.features.task.models.DueTask;
import fr.coloc.api.features.task.models.Recurrence;
import fr.coloc.api.features.task.models.Task;
import fr.coloc.api.features.task.models.TaskDefinitionRequest;
import fr.coloc.api.features.task.models.TaskEntity;
import fr.coloc.api.features.task.models.UpdateTaskRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class TaskService {

    private static final Logger log = LoggerFactory.getLogger(TaskService.class);

    private final TaskRepository repository;
    private final RoommateService roommateService;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public TaskService(
            TaskRepository repository, RoommateService roommateService, Clock clock, ApplicationEventPublisher events) {
        this.repository = repository;
        this.roommateService = roommateService;
        this.clock = clock;
        this.events = events;
    }

    public List<Task> findAll() {
        return repository.findAll(Sort.by("id")).stream().map(this::toTask).toList();
    }

    public Task findById(int id) {
        return toTask(getTask(id));
    }

    /** Tâches non faites d'un colocataire, avec leur période par rapport à maintenant (par identifiant). */
    public List<AssignedTask> findPendingFor(int roommateId) {
        ZonedDateTime now = ZonedDateTime.now(clock);
        return repository.findByAssigneeId(roommateId).stream()
                .filter(task -> !task.isDone())
                .sorted((a, b) -> Integer.compare(a.getId(), b.getId()))
                .map(task -> assigned(task, now))
                .toList();
    }

    /**
     * Tâches non faites d'un colocataire à lui rappeler maintenant : à faire aujourd'hui ou en retard
     * ({@link TaskCalendar#reminderDay}), par identifiant.
     */
    public List<DueTask> findDueFor(int roommateId) {
        ZonedDateTime now = ZonedDateTime.now(clock);
        return repository.findByAssigneeId(roommateId).stream()
                .filter(task -> !task.isDone())
                .sorted((a, b) -> Integer.compare(a.getId(), b.getId()))
                .flatMap(task -> TaskCalendar.reminderDay(
                        task.getRecurrence(), task.getPreferredDayOfWeek(), task.getDueFrom(), now)
                        .map(dueOn -> new DueTask(task.getName(), dueOn))
                        .stream())
                .toList();
    }

    private static AssignedTask assigned(TaskEntity task, ZonedDateTime now) {
        AssignedTask.Timing timing = TaskCalendar.timing(task.getRecurrence(), task.getDueFrom(), now);
        Instant dueFrom = task.getDueFrom();
        return new AssignedTask(
                task.getName(),
                task.getRecurrence(),
                timing,
                timing == AssignedTask.Timing.UPCOMING && dueFrom != null
                        ? dueFrom.atZone(now.getZone()).toLocalDate()
                        : null,
                TaskCalendar.nextReset(task.getRecurrence(), now));
    }

    /**
     * Nouvelle tâche, non faite.
     *
     * @throws fr.coloc.api.common.error.UnknownReferenceException si le colocataire assigné n'existe pas (422)
     */
    @Transactional
    public Task create(TaskDefinitionRequest request) {
        TaskEntity task = new TaskEntity(
                repository.findNextId(),
                request.name(),
                descriptionOf(request),
                request.recurrence(),
                request.preferredDayOfWeek(),
                roommateService.getReference(request.assigneeId()),
                false);
        TaskEntity saved = repository.save(task);
        published(Set.of(request.assigneeId()));
        return toTask(saved);
    }

    /**
     * Remplace la définition d'une tâche (nom, description, récurrence, jour, assigné) ; son état {@code done}
     * est conservé.
     *
     * @throws fr.coloc.api.common.error.UnknownReferenceException si le colocataire assigné n'existe pas (422)
     */
    @Transactional
    public Task replace(int id, TaskDefinitionRequest request) {
        TaskEntity task = getTask(id);
        int previous = task.getAssignee().getId();
        task.redefine(
                request.name(),
                descriptionOf(request),
                request.recurrence(),
                request.preferredDayOfWeek(),
                roommateService.getReference(request.assigneeId()));
        if (request.assigneeId() != previous) {
            published(Set.of(request.assigneeId()));
        }
        return toTask(task);
    }

    @Transactional
    public void delete(int id) {
        repository.delete(getTask(id));
    }

    /** Description de la requête, vide si absente. */
    private static String descriptionOf(TaskDefinitionRequest request) {
        String description = request.description();
        return description != null ? description : "";
    }

    /** Applique un JSON Merge Patch : seuls les champs présents dans la requête sont modifiés. */
    @Transactional
    public Task update(int id, UpdateTaskRequest request) {
        TaskEntity task = getTask(id);
        Integer assigneeId = request.getAssigneeId();
        if (assigneeId != null && !assigneeId.equals(task.getAssignee().getId())) {
            task.assignTo(roommateService.getReference(assigneeId));
            published(Set.of(assigneeId));
        }
        Boolean done = request.getDone();
        if (done != null) {
            task.setDone(done);
        }
        return toTask(task);
    }

    /**
     * Pour chaque tâche faite ayant la récurrence donnée : la remet à « non faite », à faire dès maintenant, et
     * l'assigne au colocataire suivant. Les tâches non faites gardent leur assignation et leur {@code dueFrom} : leur
     * retard continue de courir.
     */
    @Transactional
    public void resetTasks(Recurrence recurrence) {
        List<TaskEntity> doneTasks = repository.findByRecurrenceAndDoneTrue(recurrence);
        log.info("Réinitialisation des tâches {} : {} tâche(s) faite(s)", recurrence, doneTasks.size());
        rotate(doneTasks, clock.instant().truncatedTo(ChronoUnit.MILLIS));
    }

    /**
     * Passe une tâche faite au colocataire suivant sans attendre la réinitialisation planifiée : elle est remise à
     * « non faite » et assignée au suivant dans l'ordre de rotation. Elle n'est à faire qu'à partir de la prochaine
     * réinitialisation de sa récurrence ({@code dueFrom}) : le suivant n'a pas à la refaire dans la période en cours.
     *
     * @throws TaskNotDoneException si la tâche n'est pas faite (422)
     */
    @Transactional
    public Task rotate(int id) {
        TaskEntity task = getTask(id);
        if (!task.isDone()) {
            throw new TaskNotDoneException(id);
        }
        Instant dueFrom = TaskCalendar.nextReset(task.getRecurrence(), ZonedDateTime.now(clock));
        rotate(List.of(task), dueFrom);
        return toTask(task);
    }

    private void rotate(List<TaskEntity> doneTasks, Instant dueFrom) {
        if (doneTasks.isEmpty()) {
            return;
        }
        List<Integer> roommateIds = roommateService.findAllIds();
        if (roommateIds.isEmpty()) {
            log.warn("Aucun colocataire : tâches non réassignées");
            return;
        }
        Set<Integer> newAssignees = new HashSet<>();
        for (TaskEntity task : doneTasks) {
            int previous = task.getAssignee().getId();
            int next = nextAssignee(previous, roommateIds);
            task.handOver(roommateService.getReference(next), dueFrom);
            log.info("Tâche n°{} réinitialisée et assignée au colocataire n°{}", task.getId(), next);
            if (next != previous) {
                newAssignees.add(next);
            }
        }
        published(newAssignees);
    }

    /** Prévient les autres features (notifications) que ces colocataires ont reçu des tâches. */
    private void published(Set<Integer> roommateIds) {
        if (!roommateIds.isEmpty()) {
            events.publishEvent(new TasksAssignedEvent(roommateIds));
        }
    }

    /**
     * Départ d'un colocataire : ses tâches passent au colocataire suivant dans l'ordre de rotation.
     *
     * @throws LastRoommateWithTasksException s'il est le dernier et que des tâches lui sont assignées (422)
     */
    @EventListener
    @Transactional
    public void onRoommateLeaving(RoommateLeavingEvent event) {
        int leaving = event.roommateId();
        List<TaskEntity> tasks = repository.findByAssigneeId(leaving);
        if (tasks.isEmpty()) {
            return;
        }
        int next = nextAssignee(leaving, roommateService.findAllIds());
        if (next == leaving) {
            throw new LastRoommateWithTasksException(leaving);
        }
        for (TaskEntity task : tasks) {
            task.assignTo(roommateService.getReference(next));
            log.info("Tâche n°{} réassignée au colocataire n°{} (départ du n°{})", task.getId(), next, leaving);
        }
        published(Set.of(next));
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

    private TaskEntity getTask(int id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Tâche n°" + id + " introuvable"));
    }

    /**
     * DTO de la tâche, avec le jour où la faire : dans la période qui commence à son {@code dueFrom}, ou dans la
     * période en cours si elle n'a jamais été passée au suivant.
     */
    private Task toTask(TaskEntity task) {
        return Task.from(
                task,
                TaskCalendar.dueOn(
                        task.getRecurrence(),
                        task.getPreferredDayOfWeek(),
                        task.getDueFrom(),
                        ZonedDateTime.now(clock)));
    }
}
