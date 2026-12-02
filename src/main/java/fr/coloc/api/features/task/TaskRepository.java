package fr.coloc.api.features.task;

import java.util.List;

import fr.coloc.api.features.task.models.Recurrence;
import fr.coloc.api.features.task.models.TaskEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TaskRepository extends JpaRepository<TaskEntity, Integer> {

    List<TaskEntity> findByRecurrenceAndDoneTrue(Recurrence recurrence);

    List<TaskEntity> findByAssigneeId(int assigneeId);

    /** Identifiant d'une nouvelle tâche : le plus grand existant + 1. */
    @Query("select coalesce(max(t.id), 0) + 1 from TaskEntity t")
    int findNextId();
}
