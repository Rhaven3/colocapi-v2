package fr.coloc.api.features.notification.models;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import fr.coloc.api.common.persistence.AssignedIdEntity;
import fr.coloc.api.features.roommate.models.RoommateEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.jspecify.annotations.Nullable;

/** Notification retenue pendant la plage calme, envoyée à sa fin. */
@Entity
@Table(name = "pending_notification")
public class PendingNotificationEntity extends AssignedIdEntity<UUID> {

    @Id
    private UUID id;

    /** {@code null} : toute la coloc. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "roommate_id")
    private @Nullable RoommateEntity roommate;

    private String title;
    private @Nullable String body;
    private String url;
    private @Nullable String tag;
    private @Nullable String topic;
    private int ttlSeconds;
    private Instant createdAt;

    protected PendingNotificationEntity() {}

    public PendingNotificationEntity(
            UUID id, @Nullable RoommateEntity roommate, Notification notification, Instant createdAt) {
        this.id = id;
        this.roommate = roommate;
        this.title = notification.title();
        this.body = notification.body();
        this.url = notification.url();
        this.tag = notification.tag();
        this.topic = notification.topic();
        this.ttlSeconds = Math.toIntExact(notification.ttl().toSeconds());
        this.createdAt = createdAt;
    }

    /** Une notification plus récente de même topic remplace celle-ci. */
    public void replaceWith(Notification notification, Instant createdAt) {
        this.title = notification.title();
        this.body = notification.body();
        this.url = notification.url();
        this.tag = notification.tag();
        this.topic = notification.topic();
        this.ttlSeconds = Math.toIntExact(notification.ttl().toSeconds());
        this.createdAt = createdAt;
    }

    @Override
    public UUID getId() {
        return id;
    }

    /** Colocataire destinataire ; {@code null} pour toute la coloc. */
    public @Nullable Integer getRoommateId() {
        RoommateEntity recipient = roommate;
        return recipient == null ? null : recipient.getId();
    }

    public Notification toNotification() {
        return new Notification(title, body, url, tag, Duration.ofSeconds(ttlSeconds), topic);
    }
}
