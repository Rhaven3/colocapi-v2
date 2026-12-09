package fr.coloc.api.features.notification.models;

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

/** Abonnement Web Push d'un appareil, identifié par son endpoint. */
@Entity
@Table(name = "push_subscription")
public class PushSubscriptionEntity extends AssignedIdEntity<UUID> {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "roommate_id")
    private RoommateEntity roommate;

    private String endpoint;
    private String p256dh;
    private String auth;
    private Instant createdAt;

    /** Dernier envoi accepté par le service de push ; {@code null} si aucun. */
    private @Nullable Instant lastSuccessAt;

    protected PushSubscriptionEntity() {}

    public PushSubscriptionEntity(
            UUID id, RoommateEntity roommate, String endpoint, String p256dh, String auth, Instant createdAt) {
        this.id = id;
        this.roommate = roommate;
        this.endpoint = endpoint;
        this.p256dh = p256dh;
        this.auth = auth;
        this.createdAt = createdAt;
    }

    /** Nouvel abonnement du même appareil : colocataire choisi et clés du navigateur. */
    public void resubscribe(RoommateEntity roommate, String p256dh, String auth) {
        this.roommate = roommate;
        this.p256dh = p256dh;
        this.auth = auth;
    }

    @Override
    public UUID getId() {
        return id;
    }

    public RoommateEntity getRoommate() {
        return roommate;
    }

    public String getEndpoint() {
        return endpoint;
    }

    public String getP256dh() {
        return p256dh;
    }

    public String getAuth() {
        return auth;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public @Nullable Instant getLastSuccessAt() {
        return lastSuccessAt;
    }
}
