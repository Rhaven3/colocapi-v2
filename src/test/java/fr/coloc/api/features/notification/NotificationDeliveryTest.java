package fr.coloc.api.features.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.security.KeyPair;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Envoi des notifications : le service de push est remplacé par un mock, l'horloge est réglable. */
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
class NotificationDeliveryTest {

    static final String ADMIN_PASSWORD = "mot-de-passe-de-test";

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");

    private static final Base64.Encoder BASE64_URL = Base64.getUrlEncoder().withoutPadding();

    private static final Notification LOW_STOCK =
            new Notification("Stock bas", null, "/products", null, Duration.ofHours(1), "low-stock");

    @TestConfiguration(proxyBeanMethods = false)
    static class ClockConfiguration {

        @Bean
        @Primary
        MutableClock mutableClock() {
            return new MutableClock(Instant.now(), PARIS);
        }
    }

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
    TransactionTemplate transaction;

    /** La tâche planifiée réelle tournerait avec l'horloge du test, en même temps que les appels explicites. */
    @MockitoBean
    PendingNotificationScheduler scheduler;

    @MockitoBean
    TaskReminderScheduler reminderScheduler;

    @MockitoBean
    PushSender pushSender;

    private final JsonMapper json = JsonMapper.builder().build();

    private int deviceCount;

    @BeforeEach
    void resetDatabase() throws IOException {
        jdbcTemplate.execute("truncate table product, receipt, task, reminder, product_category, roommate cascade");
        dataSeeder.seed();
        at(14, 0);
        when(pushSender.send(any())).thenReturn(201);
    }

    private void at(int hour, int minute) {
        clock.set(ZonedDateTime.of(2026, 12, 9, hour, minute, 0, 0, PARIS));
    }

    private Device subscribe(int roommateId) throws Exception {
        KeyPair keys = EcKeys.generate();
        byte[] auth = new byte[16];
        auth[0] = (byte) ++deviceCount;
        String endpoint = "https://fcm.googleapis.com/fcm/send/appareil-" + deviceCount;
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

    /** Requêtes envoyées au service de push, attendues en asynchrone. */
    private List<PushRequest> sent(int count) throws IOException {
        ArgumentCaptor<PushRequest> captor = ArgumentCaptor.forClass(PushRequest.class);
        verify(pushSender, timeout(5000).times(count)).send(captor.capture());
        return captor.getAllValues();
    }

    private JsonNode payload(PushRequest request, Device device) throws Exception {
        return json.readTree(WebPushDecryption.decrypt(request.body(), device.keys(), device.auth()));
    }

    private int count(String table) {
        return Objects.requireNonNull(jdbcTemplate.queryForObject("select count(*) from " + table, Integer.class));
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
    void notifyRoommateSendsToEachOfTheirDevices() throws Exception {
        Device phone = subscribe(1);
        Device laptop = subscribe(1);
        subscribe(2);

        notificationService.notifyRoommate(1, LOW_STOCK);

        assertThat(sent(2))
                .extracting(request -> request.endpoint().toString())
                .containsExactlyInAnyOrder(phone.endpoint(), laptop.endpoint());
    }

    @Test
    void notifyAllSendsToEveryDevice() throws Exception {
        subscribe(1);
        subscribe(2);
        subscribe(3);

        notificationService.notifyAll(LOW_STOCK);

        sent(3);
    }

    @Test
    void sendsTheWebPushHeaders() throws Exception {
        subscribe(1);

        notificationService.notifyRoommate(1, LOW_STOCK);

        PushRequest request = sent(1).getFirst();
        assertThat(request.headers())
                .containsEntry("TTL", "3600")
                .containsEntry("Topic", "low-stock")
                .containsEntry("Urgency", "normal")
                .containsEntry("Content-Encoding", "aes128gcm")
                .containsEntry("Content-Type", "application/octet-stream");
        assertThat(request.headers().get("Authorization"))
                .startsWith("vapid t=")
                .endsWith(", k=" + VapidTestKeys.PUBLIC_KEY);
    }

    @Test
    void sendsTheNotificationEncryptedForTheDeviceWithoutNullFields() throws Exception {
        Device device = subscribe(1);

        notificationService.notifyRoommate(1, LOW_STOCK);

        JsonNode payload = payload(sent(1).getFirst(), device);
        assertThat(payload.path("title").asString()).isEqualTo("Stock bas");
        assertThat(payload.path("url").asString()).isEqualTo("/products");
        assertThat(payload.has("body")).isFalse();
        assertThat(payload.has("tag")).isFalse();
    }

    @Test
    void omitsTheTopicHeaderWithoutTopic() throws Exception {
        Device device = subscribe(1);

        notificationService.notifyRoommate(
                1,
                new Notification("Rappel", "Sortir le compost", "/reminders", "reminder", Duration.ofHours(2), null));

        PushRequest request = sent(1).getFirst();
        assertThat(request.headers()).doesNotContainKey("Topic").containsEntry("TTL", "7200");
        JsonNode payload = payload(request, device);
        assertThat(payload.path("body").asString()).isEqualTo("Sortir le compost");
        assertThat(payload.path("tag").asString()).isEqualTo("reminder");
    }

    @Test
    void deletesASubscriptionThatThePushServiceNoLongerKnows() throws Exception {
        subscribe(1);
        subscribe(2);
        when(pushSender.send(any())).thenReturn(410, 404);

        notificationService.notifyAll(LOW_STOCK);

        await(() -> count("push_subscription") == 0);
    }

    @Test
    void recordsTheLastSuccessfulSend() throws Exception {
        subscribe(1);

        notificationService.notifyRoommate(1, LOW_STOCK);

        await(() -> count("push_subscription where last_success_at is not null") == 1);
        assertThat(jdbcTemplate.queryForObject("select last_success_at from push_subscription", Instant.class))
                .isEqualTo(clock.instant());
    }

    @Test
    void keepsTheSubscriptionWhenThePushServiceFails() throws Exception {
        subscribe(1);
        subscribe(2);
        when(pushSender.send(any())).thenReturn(500).thenThrow(new IOException("délai dépassé"));

        notificationService.notifyAll(LOW_STOCK);

        sent(2);
        Thread.sleep(200);
        assertThat(count("push_subscription where last_success_at is null")).isEqualTo(2);
    }

    @Test
    void holdsNotificationsDuringQuietHours() throws Exception {
        subscribe(1);
        at(21, 0);

        notificationService.notifyRoommate(1, LOW_STOCK);

        verify(pushSender, after(300).never()).send(any());
        assertThat(count("pending_notification")).isEqualTo(1);
    }

    @Test
    void aHeldNotificationReplacesTheOneWithTheSameTopic() throws Exception {
        at(21, 0);
        notificationService.notifyRoommate(1, LOW_STOCK);
        notificationService.notifyRoommate(
                1, new Notification("Stock bas : éponges", null, "/products", null, Duration.ofHours(1), "low-stock"));
        notificationService.notifyRoommate(2, LOW_STOCK);
        notificationService.notifyAll(LOW_STOCK);
        notificationService.notifyRoommate(
                1, new Notification("Rappel", null, "/reminders", null, Duration.ofHours(1), null));
        notificationService.notifyRoommate(
                1, new Notification("Rappel", null, "/reminders", null, Duration.ofHours(1), null));

        // même colocataire et même topic : remplacée ; autre colocataire, toute la coloc ou sans topic : gardées
        assertThat(count("pending_notification")).isEqualTo(5);
        assertThat(jdbcTemplate.queryForList(
                        "select title from pending_notification where roommate_id = 1 and topic = 'low-stock'",
                        String.class))
                .containsExactly("Stock bas : éponges");
    }

    @Test
    void sendsHeldNotificationsOnceQuietHoursAreOver() throws Exception {
        Device device = subscribe(1);
        subscribe(2);
        at(21, 0);
        notificationService.notifyRoommate(1, LOW_STOCK);
        notificationService.notifyAll(
                new Notification("Courses", null, "/products", null, Duration.ofHours(1), "shopping"));

        at(7, 0);
        notificationService.sendPending();
        verify(pushSender, after(300).never()).send(any());

        at(10, 0);
        notificationService.sendPending();

        List<PushRequest> requests = sent(3);
        assertThat(requests)
                .filteredOn(request -> request.endpoint().toString().equals(device.endpoint()))
                .hasSize(2);
        assertThat(count("pending_notification")).isZero();
    }

    @Test
    void doesNotHoldTheNotificationsOfARoommateWhoLeft() throws Exception {
        at(21, 0);
        notificationService.notifyRoommate(3, LOW_STOCK);

        mvc.perform(delete("/api/roommates/3").with(httpBasic("admin", ADMIN_PASSWORD)))
                .andExpect(status().isNoContent());

        assertThat(count("pending_notification")).isZero();
    }

    @Test
    void testSendsANotificationToTheDeviceRightAwayEvenDuringQuietHours() throws Exception {
        Device device = subscribe(2);
        subscribe(2);
        at(23, 0);

        mvc.perform(post("/api/push-subscriptions/test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"endpoint\": \"" + device.endpoint() + "\"}"))
                .andExpect(status().isAccepted());

        PushRequest request = sent(1).getFirst();
        assertThat(request.endpoint().toString()).isEqualTo(device.endpoint());
        assertThat(request.headers()).containsEntry("TTL", "300").containsEntry("Topic", "test");
        assertThat(payload(request, device).path("title").asString()).isNotBlank();
    }

    @Test
    void testRejectsAnUnknownEndpoint() throws Exception {
        mvc.perform(post("/api/push-subscriptions/test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"endpoint\": \"https://fcm.googleapis.com/fcm/send/inconnu\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("urn:coloc:problem:not-found"));
    }

    /** Le colocataire a pu partir entre l'action et sa notification : la requête métier n'échoue jamais. */
    @Test
    void notifyingAnUnknownRoommateDoesNotFailTheCallerTransaction() {
        at(21, 0);
        assertThatCode(() ->
                        transaction.executeWithoutResult(status -> notificationService.notifyRoommate(99, LOW_STOCK)))
                .doesNotThrowAnyException();
        at(14, 0);
        assertThatCode(() ->
                        transaction.executeWithoutResult(status -> notificationService.notifyRoommate(99, LOW_STOCK)))
                .doesNotThrowAnyException();

        assertThat(count("pending_notification")).isZero();
    }

    @Test
    void concurrentHeldNotificationsOfTheSameTopicStayOne() throws Exception {
        at(21, 0);
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            for (int round = 0; round < 5; round++) {
                jdbcTemplate.update("delete from pending_notification");
                List<Future<?>> calls = new ArrayList<>();
                for (int i = 0; i < 8; i++) {
                    calls.add(pool.submit(() -> notificationService.notifyAll(LOW_STOCK)));
                }
                for (Future<?> call : calls) {
                    call.get();
                }
                notificationService.notifyAll(LOW_STOCK);

                assertThat(count("pending_notification")).isEqualTo(1);
            }
        } finally {
            pool.shutdownNow();
        }
    }

    /** Une notification retenue devenue invalide est abandonnée, sans bloquer ni renvoyer les autres. */
    @Test
    void anInvalidHeldNotificationIsDroppedWithoutResendingTheOthers() throws Exception {
        subscribe(1);
        at(21, 0);
        notificationService.notifyRoommate(1, LOW_STOCK);
        jdbcTemplate.update("insert into pending_notification (id, roommate_id, title, url, ttl_seconds, created_at)"
                + " values (gen_random_uuid(), 1, 'Ancienne', 'https://ailleurs.example.com', 60, now())");

        at(10, 0);
        notificationService.sendPending();
        notificationService.sendPending();

        sent(1);
        verify(pushSender, after(300).times(1)).send(any());
        assertThat(count("pending_notification")).isZero();
    }
}
