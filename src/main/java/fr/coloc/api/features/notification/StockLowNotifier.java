package fr.coloc.api.features.notification;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import fr.coloc.api.features.product.LowStockChangedEvent;
import fr.coloc.api.features.product.ProductCategoryDeletedEvent;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Prévient toute la coloc quand une catégorie passe sous son seuil ({@link StockLowNotification}) ; quand elle
 * repasse au-dessus, ou qu'elle est supprimée, retire la notification encore retenue par la plage calme.
 * <p>
 * Les événements sont traités un par un, dans l'ordre, sur un fil dédié : le retrait d'une notification ne passe
 * jamais avant sa mise en attente.
 */
@Component
class StockLowNotifier {

    private static final Logger log = LoggerFactory.getLogger(StockLowNotifier.class);

    private final NotificationService notificationService;
    private final ExecutorService queue = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().name("stock-notifications").factory());

    StockLowNotifier(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    /** Après le commit (rien si la transaction est annulée), en arrière-plan : la requête n'attend pas. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onLowStockChanged(LowStockChangedEvent event) {
        queue.execute(() -> handle(event));
    }

    /** Catégorie supprimée : sa notification encore retenue est retirée. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCategoryDeleted(ProductCategoryDeletedEvent event) {
        queue.execute(() -> cancel(event.categoryId()));
    }

    private void cancel(int categoryId) {
        try {
            notificationService.cancelPendingForEveryone(StockLowNotification.topic(categoryId));
        } catch (RuntimeException e) {
            log.warn(
                    "Retrait de la notification du stock de la catégorie n°{} impossible : {}",
                    categoryId,
                    e.toString());
        }
    }

    private void handle(LowStockChangedEvent event) {
        try {
            if (event.lowStock()) {
                notificationService.notifyAll(StockLowNotification.of(event));
            } else {
                notificationService.cancelPendingForEveryone(StockLowNotification.topic(event.categoryId()));
            }
        } catch (RuntimeException e) {
            log.warn("Notification du stock de la catégorie n°{} impossible : {}", event.categoryId(), e.toString());
        }
    }

    @PreDestroy
    void stop() {
        queue.shutdown();
    }
}
