package fr.coloc.api.features.notification;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import fr.coloc.api.features.notification.models.PendingNotificationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PendingNotificationRepository extends JpaRepository<PendingNotificationEntity, UUID> {

    @Query("select p from PendingNotificationEntity p where p.roommate.id = :roommateId and p.topic = :topic")
    Optional<PendingNotificationEntity> findByRoommateAndTopic(
            @Param("roommateId") int roommateId, @Param("topic") String topic);

    @Query("select p from PendingNotificationEntity p where p.roommate is null and p.topic = :topic")
    Optional<PendingNotificationEntity> findForEveryoneByTopic(@Param("topic") String topic);

    /** Les plus anciennes d'abord, avec leur destinataire. */
    @Query("select p from PendingNotificationEntity p left join fetch p.roommate order by p.createdAt, p.id")
    List<PendingNotificationEntity> findAllInOrder();
}
