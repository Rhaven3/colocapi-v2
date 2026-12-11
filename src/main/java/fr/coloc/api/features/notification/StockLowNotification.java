package fr.coloc.api.features.notification;

import java.time.Duration;

import fr.coloc.api.features.notification.models.Notification;
import fr.coloc.api.features.product.LowStockChangedEvent;

/**
 * Notification d'une catégorie passée sous son seuil, pour toute la coloc. Une par catégorie (tag et topic) : elle
 * remplace la précédente de la même catégorie.
 */
final class StockLowNotification {

    private static final Duration TTL = Duration.ofHours(24);

    private StockLowNotification() {}

    /** « Papier toilette (2 rouleaux) ». */
    static Notification of(LowStockChangedEvent event) {
        String topic = topic(event.categoryId());
        return new Notification(
                "🛒 Stock bas",
                "%s (%d %s)".formatted(event.categoryName(), event.stock(), event.unit()),
                "/",
                topic,
                TTL,
                topic);
    }

    /** Tag et topic des notifications de cette catégorie. */
    static String topic(int categoryId) {
        return "stock-low-" + categoryId;
    }
}
