package fr.coloc.api.config;

import java.time.LocalTime;
import java.time.ZoneId;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration applicative (préfixe {@code coloc}).
 *
 * @param timeZone        fuseau horaire de la coloc : heures des tâches planifiées et jours des filtres par date
 *                        (variable d'environnement {@code COLOC_TIME_ZONE}, {@code Europe/Paris} par défaut)
 * @param seedEmptyDatabase remplit une base vide avec les données de départ ({@code classpath:seed/}) ; activé
 *                        par le profil {@code dev}, ou en production pour le tout premier démarrage ;
 *                        désactivé par défaut
 *                        (variable d'environnement {@code COLOC_SEED_EMPTY_DATABASE})
 * @param adminPassword   mot de passe du compte {@code admin} (HTTP Basic) qui donne accès aux routes
 *                        d'administration ; {@code null} pour les fermer à tout le monde
 *                        (variable d'environnement {@code COLOC_ADMIN_PASSWORD})
 * @param accessCode      code d'accès partagé par les colocataires (lien d'invitation), échangé contre un cookie qui
 *                        ouvre l'API ; {@code null} pour fermer l'API à tout le monde
 *                        (variable d'environnement {@code COLOC_ACCESS_CODE})
 * @param vapid           clés VAPID des notifications Web Push ; {@code null} pour les désactiver
 * @param notifications   plage calme des notifications
 */
@ConfigurationProperties(prefix = "coloc")
public record ColocProperties(
        ZoneId timeZone,
        boolean seedEmptyDatabase,
        @Nullable String adminPassword,
        @Nullable String accessCode,
        @Nullable Vapid vapid,
        Notifications notifications) {

    /**
     * Plage calme : de {@code quietStart} à {@code sendTime}, dans le fuseau de la coloc, les notifications sont
     * retenues puis envoyées à {@code sendTime}.
     *
     * @param sendTime   fin de la plage calme (variable d'environnement {@code COLOC_NOTIFICATIONS_SEND_TIME},
     *                   {@code 10:00} par défaut)
     * @param quietStart début de la plage calme (variable d'environnement {@code COLOC_NOTIFICATIONS_QUIET_START},
     *                   {@code 20:00} par défaut)
     */
    public record Notifications(LocalTime sendTime, LocalTime quietStart) {}

    /**
     * Clés VAPID (RFC 8292) qui identifient le serveur auprès des services de push, au format de
     * {@code npx web-push generate-vapid-keys} (base64url). Toutes absentes ou vides : notifications désactivées ;
     * incomplètes ou invalides : l'application refuse de démarrer.
     *
     * @param publicKey  clé publique (variable d'environnement {@code COLOC_VAPID_PUBLIC_KEY})
     * @param privateKey clé privée, secrète (variable d'environnement {@code COLOC_VAPID_PRIVATE_KEY})
     * @param subject    contact du serveur pour les services de push, {@code mailto:…} ou {@code https://…}
     *                   (variable d'environnement {@code COLOC_VAPID_SUBJECT})
     */
    public record Vapid(
            @Nullable String publicKey,
            @Nullable String privateKey,
            @Nullable String subject) {

        /** Jamais la clé privée dans un log ou un message d'erreur. */
        @Override
        public String toString() {
            return "Vapid[publicKey=" + publicKey + ", subject=" + subject + "]";
        }
    }
}
