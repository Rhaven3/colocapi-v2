package fr.coloc.api.features.notification;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import fr.coloc.api.common.error.NotFoundException;
import fr.coloc.api.config.ColocProperties;
import fr.coloc.api.features.notification.models.Notification;
import fr.coloc.api.features.notification.models.PendingNotificationEntity;
import fr.coloc.api.features.notification.models.PushSubscriptionEntity;
import fr.coloc.api.features.notification.models.VapidPublicKey;
import fr.coloc.api.features.roommate.RoommateService;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Envoi des notifications Web Push aux appareils abonnés. Pendant la plage calme, les notifications sont retenues
 * puis envoyées à sa fin ({@link PendingNotificationScheduler}). L'envoi lui-même est asynchrone
 * ({@link PushDelivery}).
 */
@Service
@Transactional(readOnly = true)
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    /** Notification de test : immédiate, et sans intérêt au-delà de quelques minutes. */
    static final Notification TEST = new Notification(
            "Notifications activées",
            "Les notifications de la coloc arriveront sur cet appareil.",
            "/",
            "test",
            Duration.ofMinutes(5),
            "test");

    private final Optional<VapidKeys> vapidKeys;
    private final PushSubscriptionRepository subscriptions;
    private final PendingNotificationRepository pending;
    private final PushDelivery delivery;
    private final RoommateService roommateService;
    private final Clock clock;
    private final ColocProperties.Notifications settings;

    NotificationService(
            Optional<VapidKeys> vapidKeys,
            PushSubscriptionRepository subscriptions,
            PendingNotificationRepository pending,
            PushDelivery delivery,
            RoommateService roommateService,
            Clock clock,
            ColocProperties properties) {
        this.vapidKeys = vapidKeys;
        this.subscriptions = subscriptions;
        this.pending = pending;
        this.delivery = delivery;
        this.roommateService = roommateService;
        this.clock = clock;
        this.settings = properties.notifications();
    }

    /** Clé publique VAPID, dont les navigateurs ont besoin pour s'abonner. */
    public VapidPublicKey vapidPublicKey() {
        return new VapidPublicKey(
                vapidKeys.orElseThrow(NotificationsDisabledException::new).publicKey());
    }

    /** Notifie tous les appareils d'un colocataire. */
    @Transactional
    public void notifyRoommate(int roommateId, Notification notification) {
        notify(roommateId, notification);
    }

    /** Notifie tous les appareils de la coloc. */
    @Transactional
    public void notifyAll(Notification notification) {
        notify(null, notification);
    }

    /**
     * Envoie la notification de test à l'appareil, tout de suite, même pendant la plage calme : l'utilisateur
     * vient de la demander.
     */
    public void sendTest(String endpoint) {
        if (vapidKeys.isEmpty()) {
            throw new NotificationsDisabledException();
        }
        PushSubscriptionEntity subscription = subscriptions
                .findByEndpoint(endpoint)
                .orElseThrow(() -> new NotFoundException("Aucun abonnement pour cet appareil"));
        delivery.deliver(PushTarget.from(subscription), TEST);
    }

    /** Envoie les notifications retenues, une fois la plage calme terminée. */
    @Transactional
    public void sendPending() {
        if (vapidKeys.isEmpty() || isQuiet()) {
            return;
        }
        List<PendingNotificationEntity> notifications = pending.findAllInOrder();
        for (PendingNotificationEntity notification : notifications) {
            send(notification.getRoommateId(), notification.toNotification());
        }
        pending.deleteAll(notifications);
    }

    private void notify(@Nullable Integer roommateId, Notification notification) {
        if (vapidKeys.isEmpty()) {
            log.debug("Notifications désactivées : « {} » non envoyée", notification.title());
            return;
        }
        if (isQuiet()) {
            hold(roommateId, notification);
        } else {
            send(roommateId, notification);
        }
    }

    private boolean isQuiet() {
        return QuietHours.isQuiet(LocalTime.now(clock), settings.quietStart(), settings.sendTime());
    }

    /** Retient la notification ; elle remplace celle de même destinataire et de même topic. */
    private void hold(@Nullable Integer roommateId, Notification notification) {
        var now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
        String topic = notification.topic();
        Optional<PendingNotificationEntity> sameTopic = topic == null
                ? Optional.empty()
                : roommateId == null
                        ? pending.findForEveryoneByTopic(topic)
                        : pending.findByRoommateAndTopic(roommateId, topic);
        if (sameTopic.isPresent()) {
            sameTopic.get().replaceWith(notification, now);
            return;
        }
        pending.save(new PendingNotificationEntity(
                UUID.randomUUID(),
                roommateId == null ? null : roommateService.getReference(roommateId),
                notification,
                now));
    }

    private void send(@Nullable Integer roommateId, Notification notification) {
        List<PushSubscriptionEntity> targets =
                roommateId == null ? subscriptions.findAll() : subscriptions.findByRoommateId(roommateId);
        for (PushSubscriptionEntity subscription : targets) {
            delivery.deliver(PushTarget.from(subscription), notification);
        }
    }
}
