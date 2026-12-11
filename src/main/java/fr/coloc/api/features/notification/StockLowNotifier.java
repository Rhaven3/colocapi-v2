package fr.coloc.api.features.notification;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import fr.coloc.api.features.product.LowStockChangedEvent;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Prévient toute la coloc quand une catégorie passe sous son seuil ({@link StockLowNotification}) ; quand elle
 * repasse au-dessus, retire la notification encore retenue par la plage calme.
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
