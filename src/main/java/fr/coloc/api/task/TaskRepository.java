package fr.coloc.api.task;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskRepository extends JpaRepository<TaskEntity, Integer> {

    List<TaskEntity> findByRecurrenceAndDoneTrue(Recurrence recurrence);
}
