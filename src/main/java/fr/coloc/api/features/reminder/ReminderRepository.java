package fr.coloc.api.features.reminder;

import fr.coloc.api.features.reminder.models.ReminderEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ReminderRepository extends JpaRepository<ReminderEntity, Integer> {

    /** Identifiant d'un nouveau rappel : le plus grand existant + 1. */
    @Query("select coalesce(max(r.id), 0) + 1 from ReminderEntity r")
    int findNextId();
}
