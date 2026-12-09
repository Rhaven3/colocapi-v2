package fr.coloc.api.features.notification;

import com.fasterxml.jackson.annotation.JsonInclude;
import fr.coloc.api.features.notification.models.Notification;
import org.jspecify.annotations.Nullable;

/**
 * Contenu chiffré envoyé à l'appareil, lu par le service worker du frontend ({@code public/sw.js}).
 * <p>
 * Exception aux conventions (tous les champs présents, {@code null} compris) : ce JSON n'est pas une réponse de
 * l'API mais un message qui transite par le service de push ; les champs absents l'allègent, et le service worker
 * traite un champ absent comme vide.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
record PushPayload(
        String title,
        @Nullable String body,
        String url,
        @Nullable String tag) {

    static PushPayload from(Notification notification) {
        return new PushPayload(notification.title(), notification.body(), notification.url(), notification.tag());
    }
}
