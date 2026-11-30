package fr.coloc.api.features.roommate;

import fr.coloc.api.features.roommate.models.RoommateEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoommateRepository extends JpaRepository<RoommateEntity, Integer> {
}
