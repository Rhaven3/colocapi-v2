package fr.coloc.api.features.notification;

import java.util.Optional;
import java.util.UUID;

import fr.coloc.api.features.notification.models.PushSubscriptionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PushSubscriptionRepository extends JpaRepository<PushSubscriptionEntity, UUID> {

    Optional<PushSubscriptionEntity> findByEndpoint(String endpoint);

    @Modifying
    @Query("delete from PushSubscriptionEntity s where s.endpoint = :endpoint")
    void deleteByEndpoint(@Param("endpoint") String endpoint);
}
