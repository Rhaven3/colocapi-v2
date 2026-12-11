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
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Base64;
import java.util.List;

import fr.coloc.api.ColocAccessTestConfiguration;
import fr.coloc.api.TestcontainersConfiguration;
import fr.coloc.api.bootstrap.DataSeeder;
import fr.coloc.api.features.notification.webpush.EcKeys;
import fr.coloc.api.features.notification.webpush.PushRequest;
import fr.coloc.api.features.notification.webpush.PushSender;
import fr.coloc.api.features.notification.webpush.VapidTestKeys;
import fr.coloc.api.features.notification.webpush.WebPushDecryption;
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
import tools.jackson.databind.json.JsonMapper;

/**
 * Rappel quotidien des tâches du jour et en retard, jusqu'au service de push (mocké). Même contexte Spring que
 * {@link NotificationDeliveryTest}. Les tâches sont insérées en SQL : créées par {@code TaskService}, elles
 * enverraient aussi la notification d'attribution.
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
class TaskReminderTest {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");

    private static final Base64.Encoder BASE64_URL = Base64.getUrlEncoder().withoutPadding();

    private static final int NOVA = 2;

    private static final int MONDAY = 1;

    private static final int TUESDAY = 2;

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
    TaskReminderNotifier notifier;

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
        jdbcTemplate.execute("truncate table notification_log");
        dataSeeder.seed();
        jdbcTemplate.update("delete from task where assignee_id = ?", NOVA);
        // mardi 8 décembre 2026, 10h
        at(8, 10, 0);
        when(pushSender.send(any())).thenReturn(201);
    }

    private void at(int dayOfDecember, int hour, int minute) {
        clock.set(ZonedDateTime.of(2026, 12, dayOfDecember, hour, minute, 0, 0, PARIS));
    }

    private void addTask(int id, String name, String recurrence, @Nullable Integer preferredDayOfWeek) {
        jdbcTemplate.update(
                "insert into task (id, name, recurrence, preferred_day_of_week, assignee_id) values (?, ?, ?, ?, ?)",
                id,
                name,
                recurrence,
                preferredDayOfWeek,
                NOVA);
    }

    private Device subscribe(int roommateId) throws Exception {
        KeyPair keys = EcKeys.generate();
        byte[] auth = new byte[16];
        auth[0] = (byte) ++deviceCount;
        String endpoint = "https://fcm.googleapis.com/fcm/send/rappels-" + deviceCount;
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

    /** Notifications retenues pour la fin de la plage calme. */
    private @Nullable Integer held() {
        return jdbcTemplate.queryForObject("select count(*) from pending_notification", Integer.class);
    }

    private String body(PushRequest request, Device device) throws Exception {
        return json.readTree(WebPushDecryption.decrypt(request.body(), device.keys(), device.auth()))
                .path("body")
                .asString();
    }

    @Test
    void remindsTodaysAndLateTasksInOneNotification() throws Exception {
        Device nova = subscribe(NOVA);
        addTask(101, "Aspirateur", "WEEKLY", TUESDAY);
        addTask(102, "Poubelles", "WEEKLY", MONDAY);

        notifier.sendReminders();

        PushRequest request = sent(1).getFirst();
        assertThat(request.headers()).containsEntry("Topic", "tasks-today");
        assertThat(body(request, nova)).isEqualTo("Aujourd'hui : Aspirateur · En retard : Poubelles (1 j)");
    }

    @Test
    void nothingBeforeSendTime() throws Exception {
        subscribe(NOVA);
        addTask(101, "Aspirateur", "WEEKLY", TUESDAY);
        at(8, 9, 59);

        notifier.sendReminders();

        sent(0);
        assertThat(held()).isZero();
    }

    @Test
    void noCatchUpOnceQuietHoursStart() throws Exception {
        subscribe(NOVA);
        addTask(101, "Aspirateur", "WEEKLY", TUESDAY);
        // retenu à 20h, il partirait demain à 10h avec le contenu d'aujourd'hui
        at(8, 20, 0);

        notifier.sendReminders();

        sent(0);
        assertThat(held()).isZero();
        assertThat(jdbcTemplate.queryForObject("select count(*) from notification_log", Integer.class))
                .isZero();
    }

    @Test
    void runningTwiceTheSameDaySendsOnce() throws Exception {
        subscribe(NOVA);
        addTask(101, "Aspirateur", "WEEKLY", TUESDAY);

        notifier.sendReminders();
        at(8, 10, 1);
        notifier.sendReminders();

        sent(1);
    }

    @Test
    void theNextDayBothTasksAreLate() throws Exception {
        Device nova = subscribe(NOVA);
        addTask(101, "Aspirateur", "WEEKLY", TUESDAY);
        addTask(102, "Poubelles", "WEEKLY", MONDAY);

        notifier.sendReminders();
        at(9, 10, 0);
        notifier.sendReminders();

        assertThat(body(sent(2).getLast(), nova)).isEqualTo("En retard : Aspirateur (1 j), Poubelles (2 j)");
    }

    @Test
    void doneTasksAreNotReminded() throws Exception {
        subscribe(NOVA);
        addTask(101, "Aspirateur", "WEEKLY", TUESDAY);
        addTask(102, "Poubelles", "WEEKLY", MONDAY);
        jdbcTemplate.update("update task set done = true where assignee_id = ?", NOVA);

        notifier.sendReminders();

        sent(0);
    }

    @Test
    void stillAt10amParisTimeOnTheDayDaylightSavingStarts() throws Exception {
        subscribe(NOVA);
        addTask(101, "Aspirateur", "WEEKLY", 7);
        // dimanche 29 mars 2026 : passage à l'heure d'été à 2h
        clock.set(ZonedDateTime.of(2026, 3, 29, 9, 59, 0, 0, PARIS));
        notifier.sendReminders();
        sent(0);
        assertThat(held()).isZero();

        clock.set(ZonedDateTime.of(2026, 3, 29, 10, 0, 0, 0, PARIS));
        notifier.sendReminders();

        sent(1);
    }
}
