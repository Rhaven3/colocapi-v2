package fr.coloc.api.features.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import fr.coloc.api.ColocAccessTestConfiguration;
import fr.coloc.api.TestcontainersConfiguration;
import fr.coloc.api.bootstrap.DataSeeder;
import fr.coloc.api.features.product.models.CreateProductCategoryRequest;
import fr.coloc.api.features.product.models.CreateProductRequest;
import fr.coloc.api.features.product.models.Product;
import fr.coloc.api.features.product.models.UpdateProductCategoryRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

/** Bascule de l'état « stock bas » d'une catégorie ({@link LowStockChangedEvent}), seuil 3. */
@SpringBootTest(properties = "coloc.access-code=" + ColocAccessTestConfiguration.ACCESS_CODE)
@Import({TestcontainersConfiguration.class, ColocAccessTestConfiguration.class})
@RecordApplicationEvents
class LowStockEventTest {

    private static final String NAME = "Éponges test";
    private static final String UNIT = "éponges";

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    DataSeeder dataSeeder;

    @Autowired
    ProductCategoryService categoryService;

    @Autowired
    ProductService productService;

    @Autowired
    ApplicationEvents applicationEvents;

    private int id;

    @BeforeEach
    void resetDatabase() {
        jdbcTemplate.execute("truncate table product, receipt, task, reminder, product_category, roommate cascade");
        dataSeeder.seed();
        id = categoryService
                .create(new CreateProductCategoryRequest(NAME, UNIT, 3))
                .id();
    }

    private Product buy(int categoryId, int quantity) {
        return productService.create(new CreateProductRequest(categoryId, quantity, 1, 100));
    }

    /** Événements publiés depuis le dernier {@code applicationEvents.clear()}. */
    private List<LowStockChangedEvent> events() {
        return applicationEvents.stream(LowStockChangedEvent.class).toList();
    }

    private LowStockChangedEvent low(long stock) {
        return new LowStockChangedEvent(id, NAME, UNIT, stock, true);
    }

    private LowStockChangedEvent restored(long stock) {
        return new LowStockChangedEvent(id, NAME, UNIT, stock, false);
    }

    private void changeThreshold(int threshold) {
        UpdateProductCategoryRequest request = new UpdateProductCategoryRequest();
        request.setThreshold(threshold);
        categoryService.update(id, request);
    }

    @Test
    void consumptionCrossingThresholdIsAnnounced() {
        buy(id, 5);
        applicationEvents.clear();

        categoryService.consume(id, 3);

        assertThat(events()).containsExactly(low(2));
    }

    @Test
    void consumptionStillLowAnnouncesNothing() {
        buy(id, 5);
        categoryService.consume(id, 3);
        applicationEvents.clear();

        categoryService.consume(id, 1);

        assertThat(events()).isEmpty();
    }

    @Test
    void refusedConsumptionAnnouncesNothing() {
        buy(id, 5);
        applicationEvents.clear();

        assertThatThrownBy(() -> categoryService.consume(id, 6)).isInstanceOf(InsufficientStockException.class);

        assertThat(events()).isEmpty();
    }

    @Test
    void raisingTheThresholdAboveStockIsAnnounced() {
        buy(id, 5);
        applicationEvents.clear();

        changeThreshold(6);

        assertThat(events()).containsExactly(low(5));
    }

    @Test
    void loweringTheThresholdBelowStockIsAnnounced() {
        buy(id, 2);
        applicationEvents.clear();

        changeThreshold(2);

        assertThat(events()).containsExactly(restored(2));
    }
}
