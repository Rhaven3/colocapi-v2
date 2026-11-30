package fr.coloc.api.features.reminder;

import fr.coloc.api.features.reminder.models.ReminderEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReminderRepository extends JpaRepository<ReminderEntity, Integer> {
}
