package fr.coloc.api.features.notification;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import fr.coloc.api.common.error.NotFoundException;
import fr.coloc.api.config.ColocProperties;
import fr.coloc.api.features.notification.models.Notification;
import fr.coloc.api.features.notification.models.PendingNotificationEntity;
import fr.coloc.api.features.notification.models.PushSubscriptionEntity;
import fr.coloc.api.features.notification.models.VapidPublicKey;
import fr.coloc.api.features.notification.webpush.VapidKeys;
import fr.coloc.api.features.roommate.RoommateService;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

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
    private final TransactionTemplate transaction;

    NotificationService(
            Optional<VapidKeys> vapidKeys,
            PushSubscriptionRepository subscriptions,
            PendingNotificationRepository pending,
            PushDelivery delivery,
            RoommateService roommateService,
            Clock clock,
            ColocProperties properties,
            TransactionTemplate transaction) {
        this.vapidKeys = vapidKeys;
        this.subscriptions = subscriptions;
        this.pending = pending;
        this.delivery = delivery;
        this.roommateService = roommateService;
        this.clock = clock;
        this.settings = properties.notifications();
        this.transaction = transaction;
    }

    /** Clé publique VAPID, dont les navigateurs ont besoin pour s'abonner. */
    public VapidPublicKey vapidPublicKey() {
        return new VapidPublicKey(
                vapidKeys.orElseThrow(NotificationsDisabledException::new).publicKey());
    }

    /** Notifications actives : clés VAPID configurées. */
    public boolean isEnabled() {
        return vapidKeys.isPresent();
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
     * Retire la notification de ce topic retenue pour toute la coloc pendant la plage calme : elle n'a plus lieu
     * d'être. Une notification déjà envoyée n'est pas retirée des appareils.
     */
    @Transactional
    public void cancelPendingForEveryone(String topic) {
        pending.deleteForEveryone(topic);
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

    /**
     * Envoie les notifications retenues, une fois la plage calme terminée. Elles sont d'abord retirées de la base
     * dans une transaction validée, puis envoyées : une erreur ne les renvoie pas toutes à la minute suivante, et
     * deux exécutions simultanées ne les envoient pas deux fois (la suppression de l'une échoue).
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void sendPending() {
        if (vapidKeys.isEmpty() || isQuiet()) {
            return;
        }
        List<Held> held = Objects.requireNonNull(transaction.execute(status -> claimPending()));
        for (Held notification : held) {
            try {
                transaction.executeWithoutResult(
                        status -> send(notification.roommateId(), notification.notification()));
            } catch (RuntimeException e) {
                log.warn(
                        "Notification retenue « {} » non envoyée : {}",
                        notification.notification().title(),
                        e.toString());
            }
        }
    }

    /** Notification retirée de la base, à envoyer ; {@code roommateId} {@code null} : toute la coloc. */
    private record Held(@Nullable Integer roommateId, Notification notification) {}

    private List<Held> claimPending() {
        List<PendingNotificationEntity> rows = pending.findAllInOrder();
        pending.deleteAll(rows);
        pending.flush();
        List<Held> held = new ArrayList<>();
        for (PendingNotificationEntity row : rows) {
            try {
                held.add(new Held(row.getRoommateId(), row.toNotification()));
            } catch (IllegalArgumentException e) {
                log.warn("Notification retenue invalide, abandonnée : {}", e.getMessage());
            }
        }
        return held;
    }

    private void notify(@Nullable Integer roommateId, Notification notification) {
        if (vapidKeys.isEmpty()) {
            log.debug("Notifications désactivées : « {} » non envoyée", notification.title());
            return;
        }
        if (roommateId != null && !roommateService.exists(roommateId)) {
            // parti entre l'action et sa notification : jamais d'exception vers la requête métier
            log.debug("Colocataire n°{} inexistant : « {} » non envoyée", roommateId, notification.title());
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
        pending.hold(
                UUID.randomUUID(),
                roommateId,
                notification.title(),
                notification.body(),
                notification.url(),
                notification.tag(),
                notification.topic(),
                notification.ttl().toSeconds(),
                clock.instant().truncatedTo(ChronoUnit.MILLIS));
    }

    private void send(@Nullable Integer roommateId, Notification notification) {
        List<PushSubscriptionEntity> targets =
                roommateId == null ? subscriptions.findAll() : subscriptions.findByRoommateId(roommateId);
        for (PushSubscriptionEntity subscription : targets) {
            delivery.deliver(PushTarget.from(subscription), notification);
        }
    }
}
