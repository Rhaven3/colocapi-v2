package fr.coloc.api.features.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.security.KeyPair;
import java.time.Duration;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Base64;
import java.util.List;
import java.util.function.BooleanSupplier;

import fr.coloc.api.ColocAccessTestConfiguration;
import fr.coloc.api.TestcontainersConfiguration;
import fr.coloc.api.bootstrap.DataSeeder;
import fr.coloc.api.features.notification.models.Notification;
import fr.coloc.api.features.notification.webpush.EcKeys;
import fr.coloc.api.features.notification.webpush.PushRequest;
import fr.coloc.api.features.notification.webpush.PushSender;
import fr.coloc.api.features.notification.webpush.VapidTestKeys;
import fr.coloc.api.features.notification.webpush.WebPushDecryption;
import fr.coloc.api.features.product.ProductCategoryService;
import fr.coloc.api.features.product.ProductService;
import fr.coloc.api.features.product.models.CreateProductCategoryRequest;
import fr.coloc.api.features.product.models.CreateProductRequest;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * Notification « stock bas », de la transaction métier jusqu'au service de push (mocké). Même contexte Spring que
 * {@link TaskAssignedNotificationTest}. Seuil 3.
 */
@SpringBootTest(
        properties = {
            "coloc.access-code=" + ColocAccessTestConfiguration.ACCESS_CODE,
            "coloc.admin-password=" + NotificationDeliveryTest.ADMIN_PASSWORD,
            "coloc.vapid.public-key=" + VapidTestKeys.PUBLIC_KEY,
            "coloc.vapid.private-key=" + VapidTestKeys.PRIVATE_KEY,
            "coloc.vapid.subject=" + VapidTestKeys.SUBJECT
        })
@AutoConfigureMockMvc
@Import({
    TestcontainersConfiguration.class,
    ColocAccessTestConfiguration.class,
    NotificationDeliveryTest.ClockConfiguration.class
})
class StockLowNotifiedTest {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");

    private static final Base64.Encoder BASE64_URL = Base64.getUrlEncoder().withoutPadding();

    /** Un appareil abonné : ses clés permettent de déchiffrer ce qu'il reçoit. */
    record Device(String endpoint, KeyPair keys, byte[] auth) {}

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    DataSeeder dataSeeder;

    @Autowired
    MutableClock clock;

    @Autowired
    NotificationService notificationService;

    @Autowired
    ProductCategoryService categoryService;

    @Autowired
    ProductService productService;

    @Autowired
    TransactionTemplate transaction;

    @MockitoBean
    PendingNotificationScheduler scheduler;

    @MockitoBean
    TaskReminderScheduler reminderScheduler;

    @MockitoBean
    PushSender pushSender;

    private final JsonMapper json = JsonMapper.builder().build();

    private int deviceCount;

    private int sponges;

    @BeforeEach
    void resetDatabase() throws IOException {
        jdbcTemplate.execute("truncate table product, receipt, task, reminder, product_category, roommate cascade");
        jdbcTemplate.execute("truncate table pending_notification");
        dataSeeder.seed();
        // mercredi 9 décembre 2026, 14h
        at(9, 14);
        sponges = category("Éponges test", "éponges");
        when(pushSender.send(any())).thenReturn(201);
    }

    private void at(int day, int hour) {
        clock.set(ZonedDateTime.of(2026, 12, day, hour, 0, 0, 0, PARIS));
    }

    private int category(String name, String unit) {
        return categoryService
                .create(new CreateProductCategoryRequest(name, unit, 3))
                .id();
    }

    private void buy(int categoryId, int quantity) {
        productService.create(new CreateProductRequest(categoryId, quantity, 1, 100));
    }

    private Device subscribe(int roommateId) throws Exception {
        KeyPair keys = EcKeys.generate();
        byte[] auth = new byte[16];
        auth[0] = (byte) ++deviceCount;
        String endpoint = "https://fcm.googleapis.com/fcm/send/stock-" + deviceCount;
        mvc.perform(post("/api/push-subscriptions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roommateId": %d, "endpoint": "%s", "keys": {"p256dh": "%s", "auth": "%s"}}""".formatted(
                                        roommateId,
                                        endpoint,
                                        BASE64_URL.encodeToString(EcKeys.raw(keys.getPublic())),
                                        BASE64_URL.encodeToString(auth))))
                .andExpect(status().isCreated());
        return new Device(endpoint, keys, auth);
    }

    /** Requêtes envoyées au service de push, attendues en asynchrone ; aucune autre ensuite. */
    private List<PushRequest> sent(int count) throws IOException {
        ArgumentCaptor<PushRequest> captor = ArgumentCaptor.forClass(PushRequest.class);
        verify(pushSender, timeout(5000).times(count)).send(captor.capture());
        verify(pushSender, after(300).times(count)).send(any());
        return captor.getAllValues();
    }

    private String body(PushRequest request, Device device) throws Exception {
        return json.readTree(WebPushDecryption.decrypt(request.body(), device.keys(), device.auth()))
                .path("body")
                .asString();
    }

    /** Topics des notifications retenues, avec leur destinataire (0 : toute la coloc). */
    private List<@Nullable String> held() {
        return jdbcTemplate.queryForList(
                "select coalesce(roommate_id, 0) || ':' || topic from pending_notification order by 1", String.class);
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 5000;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > deadline) {
                throw new AssertionError("Condition non remplie après 5 s");
            }
            Thread.sleep(20);
        }
    }

    @Test
    void crossingTheThresholdNotifiesTheWholeHouse() throws Exception {
        Device joya = subscribe(1);
        buy(sponges, 5);

        categoryService.consume(sponges, 3);

        PushRequest request = sent(1).getFirst();
        assertThat(request.headers()).containsEntry("Topic", "stock-low-" + sponges);
        assertThat(body(request, joya)).isEqualTo("Éponges test (2 éponges)");
    }

    @Test
    void stayingLowSendsNothingMore() throws Exception {
        subscribe(1);
        buy(sponges, 5);
        categoryService.consume(sponges, 3);

        categoryService.consume(sponges, 1);

        sent(1);
    }

    @Test
    void aRolledBackConsumptionSendsNothing() throws Exception {
        subscribe(1);
        buy(sponges, 5);

        transaction.executeWithoutResult(status -> {
            categoryService.consume(sponges, 3);
            status.setRollbackOnly();
        });

        sent(0);
    }

    @Test
    void restockingBefore10amRemovesTheHeldNotification() throws Exception {
        subscribe(1);
        buy(sponges, 5);
        at(9, 22);
        categoryService.consume(sponges, 3);
        await(() -> held().equals(List.of("0:stock-low-" + sponges)));

        at(10, 8);
        buy(sponges, 4);
        await(() -> held().isEmpty());

        at(10, 10);
        notificationService.sendPending();
        sent(0);
    }

    @Test
    void restockingOnlyRemovesItsOwnHeldNotification() throws Exception {
        int towels = category("Sopalin test", "rouleaux");
        buy(sponges, 5);
        buy(towels, 5);
        at(9, 22);
        // même topic, mais pour Joya seule
        notificationService.notifyRoommate(
                1, new Notification("Test", "test", "/", null, Duration.ofHours(1), "stock-low-" + sponges));
        categoryService.consume(sponges, 3);
        categoryService.consume(towels, 3);
        await(() -> held().size() == 3);

        buy(sponges, 4);

        await(() -> held().size() == 2);
        assertThat(held()).containsExactly("0:stock-low-" + towels, "1:stock-low-" + sponges);
    }

    @Test
    void deletingTheCategoryRemovesItsHeldNotification() throws Exception {
        subscribe(1);
        buy(sponges, 5);
        at(9, 22);
        categoryService.consume(sponges, 5);
        await(() -> held().equals(List.of("0:stock-low-" + sponges)));

        categoryService.delete(sponges);

        await(() -> held().isEmpty());
        at(10, 10);
        notificationService.sendPending();
        sent(0);
    }
}
