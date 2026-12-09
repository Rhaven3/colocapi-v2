package fr.coloc.api.features.notification;

import java.io.IOException;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import fr.coloc.api.features.notification.models.Notification;
import fr.coloc.api.features.notification.webpush.PushRequest;
import fr.coloc.api.features.notification.webpush.PushSender;
import fr.coloc.api.features.notification.webpush.Vapid;
import fr.coloc.api.features.notification.webpush.VapidKeys;
import fr.coloc.api.features.notification.webpush.WebPushEncryption;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Envoi d'une notification à un appareil, en arrière-plan : une panne ou une lenteur du service de push ne fait
 * jamais échouer ni attendre la requête qui l'a déclenchée. Les erreurs sont seulement journalisées.
 */
@Component
class PushDelivery {

    private static final Logger log = LoggerFactory.getLogger(PushDelivery.class);

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final PushSender sender;
    private final PushSubscriptionRepository subscriptions;
    private final Optional<VapidKeys> vapidKeys;
    private final Clock clock;

    PushDelivery(
            PushSender sender, PushSubscriptionRepository subscriptions, Optional<VapidKeys> vapidKeys, Clock clock) {
        this.sender = sender;
        this.subscriptions = subscriptions;
        this.vapidKeys = vapidKeys;
        this.clock = clock;
    }

    @Async
    public void deliver(PushTarget target, Notification notification) {
        VapidKeys keys = vapidKeys.orElse(null);
        if (keys == null) {
            return;
        }
        // l'endpoint identifie l'appareil : seul l'hôte du service de push est journalisé
        String host = target.endpoint().getHost();
        try {
            int status = sender.send(request(target, notification, keys));
            if (status >= 200 && status < 300) {
                subscriptions.markSuccess(
                        target.subscriptionId(), clock.instant().truncatedTo(ChronoUnit.MILLIS));
            } else if (status == 404 || status == 410) {
                log.info("Abonnement expiré chez {} (statut {}) : supprimé", host, status);
                subscriptions.deleteSubscription(target.subscriptionId());
            } else {
                log.warn("Notification refusée par {} : statut {}", host, status);
            }
        } catch (IOException | RuntimeException e) {
            log.warn("Envoi de notification vers {} impossible : {}", host, e.toString());
        }
    }

    private PushRequest request(PushTarget target, Notification notification, VapidKeys keys) {
        byte[] body = WebPushEncryption.encrypt(
                JSON.writeValueAsBytes(PushPayload.from(notification)),
                Base64.getUrlDecoder().decode(target.p256dh()),
                Base64.getUrlDecoder().decode(target.auth()));
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Content-Encoding", "aes128gcm");
        headers.put("Content-Type", "application/octet-stream");
        headers.put("TTL", Long.toString(notification.ttl().toSeconds()));
        headers.put("Urgency", "normal");
        String topic = notification.topic();
        if (topic != null) {
            headers.put("Topic", topic);
        }
        headers.put(
                "Authorization", Vapid.authorization(target.endpoint(), clock.instant(), keys.subject(), keys.keys()));
        return new PushRequest(target.endpoint(), headers, body);
    }
}
