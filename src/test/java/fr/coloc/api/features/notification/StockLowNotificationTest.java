package fr.coloc.api.features.notification;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import fr.coloc.api.features.notification.models.Notification;
import fr.coloc.api.features.product.LowStockChangedEvent;
import org.junit.jupiter.api.Test;

class StockLowNotificationTest {

    @Test
    void describesTheCategoryAndItsStock() {
        Notification notification =
                StockLowNotification.of(new LowStockChangedEvent(1, "Papier toilette", "rouleaux", 2, true));

        assertThat(notification.title()).isEqualTo("🛒 Stock bas");
        assertThat(notification.body()).isEqualTo("Papier toilette (2 rouleaux)");
        assertThat(notification.url()).isEqualTo("/");
        assertThat(notification.tag()).isEqualTo("stock-low-1");
        assertThat(notification.topic()).isEqualTo("stock-low-1");
        assertThat(notification.ttl()).isEqualTo(Duration.ofHours(24));
    }
}
