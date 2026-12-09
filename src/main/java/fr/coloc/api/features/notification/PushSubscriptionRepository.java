package fr.coloc.api.features.notification;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import fr.coloc.api.features.notification.models.PushSubscriptionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface PushSubscriptionRepository extends JpaRepository<PushSubscriptionEntity, UUID> {

    Optional<PushSubscriptionEntity> findByEndpoint(String endpoint);

    List<PushSubscriptionEntity> findByRoommateId(int roommateId);

    @Modifying
    @Query("delete from PushSubscriptionEntity s where s.endpoint = :endpoint")
    void deleteByEndpoint(@Param("endpoint") String endpoint);

    /** Supprime l'abonnement ; sans effet s'il l'est déjà. */
    @Transactional
    @Modifying
    @Query("delete from PushSubscriptionEntity s where s.id = :id")
    void deleteSubscription(@Param("id") UUID id);

    @Transactional
    @Modifying
    @Query("update PushSubscriptionEntity s set s.lastSuccessAt = :at where s.id = :id")
    void markSuccess(@Param("id") UUID id, @Param("at") Instant at);
}
