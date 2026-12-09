package fr.coloc.api.features.notification.webpush;

import java.time.Duration;

import fr.coloc.api.config.ColocProperties;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class NotificationConfig {

    private static final Logger log = LoggerFactory.getLogger(NotificationConfig.class);

    /**
     * Clés VAPID ; absentes (bean {@code null}) quand les notifications sont désactivées. Des clés incomplètes ou
     * invalides empêchent le démarrage.
     */
    @Bean
    @Nullable
    VapidKeys vapidKeys(ColocProperties properties) {
        VapidKeys keys = VapidKeys.from(properties.vapid());
        if (keys == null) {
            log.warn("Notifications désactivées : COLOC_VAPID_PUBLIC_KEY, COLOC_VAPID_PRIVATE_KEY et"
                    + " COLOC_VAPID_SUBJECT ne sont pas configurées");
        }
        return keys;
    }

    @Bean
    PushSender pushSender() {
        return new HttpPushSender(Duration.ofSeconds(10));
    }
}
