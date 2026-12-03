package fr.coloc.api.features.roommate;

import fr.coloc.api.features.roommate.models.RoommateEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RoommateRepository extends JpaRepository<RoommateEntity, Integer> {

    /** Identifiant d'un nouveau colocataire : le plus grand existant + 1 (il passe en fin de rotation). */
    @Query("select coalesce(max(r.id), 0) + 1 from RoommateEntity r")
    int findNextId();
}
