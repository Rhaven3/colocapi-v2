package fr.coloc.api.features.notification.models;

import java.time.Duration;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/**
 * Notification à envoyer aux appareils d'un ou de plusieurs colocataires. Validée à la construction : une
 * notification invalide est une erreur de programmation, pas une donnée utilisateur.
 *
 * @param title titre affiché (200 caractères au plus)
 * @param body texte sous le titre (1000 caractères au plus)
 * @param url page de l'application ouverte au clic : chemin absolu (500 caractères au plus)
 * @param tag sur l'appareil, une notification remplace celle de même tag déjà affichée (100 caractères au plus)
 * @param ttl durée pendant laquelle le service de push garde la notification d'un appareil hors ligne, plafonnée
 *     à 28 jours
 * @param topic une notification remplace celle de même topic encore en attente (service de push ou plage
 *     calme) : 32 caractères base64url au plus
 */
public record Notification(
        String title,
        @Nullable String body,
        String url,
        @Nullable String tag,
        Duration ttl,
        @Nullable String topic) {

    /** Durée de conservation maximale acceptée par les services de push. */
    public static final Duration MAX_TTL = Duration.ofDays(28);

    private static final Pattern TOPIC = Pattern.compile("[A-Za-z0-9_-]{1,32}");

    public Notification {
        if (title.isBlank()) {
            throw new IllegalArgumentException("Titre de notification vide");
        }
        requireMaxLength("title", title, 200);
        requireMaxLength("body", body, 1000);
        requireMaxLength("url", url, 500);
        requireMaxLength("tag", tag, 100);
        if (!url.startsWith("/") || url.startsWith("//")) {
            throw new IllegalArgumentException("L'url d'une notification est un chemin de l'application : " + url);
        }
        if (ttl.isNegative() || ttl.isZero()) {
            throw new IllegalArgumentException("Durée de conservation d'une notification non positive : " + ttl);
        }
        if (ttl.compareTo(MAX_TTL) > 0) {
            ttl = MAX_TTL;
        }
        if (topic != null && !TOPIC.matcher(topic).matches()) {
            throw new IllegalArgumentException("Topic invalide (1 à 32 caractères base64url) : " + topic);
        }
    }

    private static void requireMaxLength(String field, @Nullable String value, int max) {
        if (value != null && value.length() > max) {
            throw new IllegalArgumentException(field + " de notification trop long (" + max + " caractères au plus)");
        }
    }
}
