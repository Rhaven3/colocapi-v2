package fr.coloc.api.features.notification;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;

import fr.coloc.api.features.notification.models.CreatePushSubscriptionRequest;
import fr.coloc.api.features.notification.models.NotificationSubscription;
import fr.coloc.api.features.notification.models.PushSubscriptionEntity;
import fr.coloc.api.features.roommate.RoommateService;
import fr.coloc.api.features.roommate.models.RoommateEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PushSubscriptionService {

    private final PushSubscriptionRepository repository;
    private final RoommateService roommateService;
    private final Clock clock;

    public PushSubscriptionService(
            PushSubscriptionRepository repository, RoommateService roommateService, Clock clock) {
        this.repository = repository;
        this.roommateService = roommateService;
        this.clock = clock;
    }

    /**
     * Abonnement d'un appareil.
     *
     * @param subscription l'abonnement enregistré
     * @param created      {@code false} si l'endpoint était déjà abonné (colocataire et clés mis à jour)
     */
    public record Subscribed(NotificationSubscription subscription, boolean created) {}

    /** Abonne l'appareil, ou met à jour son abonnement : un endpoint n'a qu'un abonnement. */
    @Transactional
    public Subscribed subscribe(CreatePushSubscriptionRequest request) {
        RoommateEntity roommate = roommateService.getReference(request.roommateId());
        Optional<PushSubscriptionEntity> existing = repository.findByEndpoint(request.endpoint());
        if (existing.isPresent()) {
            PushSubscriptionEntity subscription = existing.get();
            subscription.resubscribe(
                    roommate, request.keys().p256dh(), request.keys().auth());
            return new Subscribed(NotificationSubscription.from(subscription), false);
        }
        PushSubscriptionEntity subscription = repository.save(new PushSubscriptionEntity(
                UUID.randomUUID(),
                roommate,
                request.endpoint(),
                request.keys().p256dh(),
                request.keys().auth(),
                clock.instant().truncatedTo(ChronoUnit.MILLIS)));
        return new Subscribed(NotificationSubscription.from(subscription), true);
    }

    /** Désabonne l'appareil ; sans effet s'il ne l'était pas. */
    @Transactional
    public void unsubscribe(String endpoint) {
        repository.deleteByEndpoint(endpoint);
    }
}
