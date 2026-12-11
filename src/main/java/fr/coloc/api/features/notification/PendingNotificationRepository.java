package fr.coloc.api.features.notification;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import fr.coloc.api.features.notification.models.PendingNotificationEntity;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PendingNotificationRepository extends JpaRepository<PendingNotificationEntity, UUID> {

    /** Les plus anciennes d'abord, avec leur destinataire. */
    @Query("select p from PendingNotificationEntity p left join fetch p.roommate order by p.createdAt, p.id")
    List<PendingNotificationEntity> findAllInOrder();

    /** Retire la notification retenue de ce topic destinée à toute la coloc ; celles d'un colocataire restent. */
    @Modifying
    @Query("delete from PendingNotificationEntity p where p.roommate is null and p.topic = :topic")
    void deleteForEveryone(@Param("topic") String topic);

    /**
     * Retient une notification ; elle remplace celle de même destinataire et de même topic, en une seule requête
     * pour que deux appels simultanés n'en créent pas deux.
     */
    @Modifying
    @Query(nativeQuery = true, value = """
                    insert into pending_notification
                        (id, roommate_id, title, body, url, tag, topic, ttl_seconds, created_at)
                    values (:id, :roommateId, :title, :body, :url, :tag, :topic, :ttlSeconds, :createdAt)
                    on conflict (coalesce(roommate_id, 0), topic) where topic is not null do update set
                        title = excluded.title, body = excluded.body, url = excluded.url, tag = excluded.tag,
                        ttl_seconds = excluded.ttl_seconds, created_at = excluded.created_at
                    """)
    void hold(
            @Param("id") UUID id,
            @Param("roommateId") @Nullable Integer roommateId,
            @Param("title") String title,
            @Param("body") @Nullable String body,
            @Param("url") String url,
            @Param("tag") @Nullable String tag,
            @Param("topic") @Nullable String topic,
            @Param("ttlSeconds") long ttlSeconds,
            @Param("createdAt") Instant createdAt);
}
