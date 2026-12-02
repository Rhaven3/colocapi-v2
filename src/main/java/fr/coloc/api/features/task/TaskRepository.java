package fr.coloc.api.features.task;

import java.util.List;

import fr.coloc.api.features.task.models.Recurrence;
import fr.coloc.api.features.task.models.TaskEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskRepository extends JpaRepository<TaskEntity, Integer> {

    List<TaskEntity> findByRecurrenceAndDoneTrue(Recurrence recurrence);

    List<TaskEntity> findByAssigneeId(int assigneeId);
}
