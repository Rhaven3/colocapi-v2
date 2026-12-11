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
import java.util.function.BooleanSupplier;

import fr.coloc.api.ColocAccessTestConfiguration;
import fr.coloc.api.TestcontainersConfiguration;
import fr.coloc.api.bootstrap.DataSeeder;
import fr.coloc.api.features.notification.webpush.EcKeys;
import fr.coloc.api.features.notification.webpush.PushRequest;
import fr.coloc.api.features.notification.webpush.PushSender;
import fr.coloc.api.features.notification.webpush.VapidTestKeys;
import fr.coloc.api.features.notification.webpush.WebPushDecryption;
import fr.coloc.api.features.task.TaskService;
import fr.coloc.api.features.task.models.Recurrence;
import fr.coloc.api.features.task.models.TaskDefinitionRequest;
import fr.coloc.api.features.task.models.UpdateTaskRequest;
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
 * Notification des tâches assignées, de la transaction métier jusqu'au service de push (mocké). Même contexte
 * Spring que {@link NotificationDeliveryTest}.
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
class TaskAssignedNotificationTest {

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
    TaskService taskService;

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

    @BeforeEach
    void resetDatabase() throws IOException {
        jdbcTemplate.execute("truncate table product, receipt, task, reminder, product_category, roommate cascade");
        dataSeeder.seed();
        // mercredi 9 décembre 2026, 14h
        at(9, 14);
        when(pushSender.send(any())).thenReturn(201);
    }

    private void at(int day, int hour) {
        clock.set(ZonedDateTime.of(2026, 12, day, hour, 0, 0, 0, PARIS));
    }

    private Device subscribe(int roommateId) throws Exception {
        KeyPair keys = EcKeys.generate();
        byte[] auth = new byte[16];
        auth[0] = (byte) ++deviceCount;
        String endpoint = "https://fcm.googleapis.com/fcm/send/taches-" + deviceCount;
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

    private void markDone(int... taskIds) {
        for (int id : taskIds) {
            jdbcTemplate.update("update task set done = true where id = ?", id);
        }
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
    void twoTasksForTheSameRoommateMakeOneNotification() throws Exception {
        Device nova = subscribe(2);
        // tâches hebdo 4 et 5 de Joya → Nova
        markDone(4, 5);

        taskService.resetTasks(Recurrence.WEEKLY);

        PushRequest request = sent(1).getFirst();
        assertThat(request.endpoint().toString()).isEqualTo(nova.endpoint());
        assertThat(request.headers()).containsEntry("Topic", "tasks-assigned");
        assertThat(body(request, nova)).contains("Poubelle ménagers", "Aspirateur");
    }

    @Test
    void tasksGoingToTwoRoommatesMakeOneNotificationEach() throws Exception {
        Device nova = subscribe(2);
        Device lila = subscribe(3);
        // tâche 5 de Joya → Nova, tâche 6 de Nova → Lila
        markDone(5, 6);

        taskService.resetTasks(Recurrence.WEEKLY);

        assertThat(sent(2))
                .extracting(request -> request.endpoint().toString())
                .containsExactlyInAnyOrder(nova.endpoint(), lila.endpoint());
    }

    @Test
    void aRolledBackReassignmentSendsNothing() throws Exception {
        subscribe(3);
        UpdateTaskRequest toLila = new UpdateTaskRequest();
        toLila.setAssigneeId(3);

        transaction.executeWithoutResult(status -> {
            taskService.update(5, toLila);
            status.setRollbackOnly();
        });

        sent(0);
    }

    @Test
    void theMondayResetIsSentAtTheEndOfQuietHoursWithEveryTask() throws Exception {
        Device nova = subscribe(2);
        // lundi 21 décembre 2026, 7h : semaine de réinitialisation bi-hebdo
        at(21, 7);
        // hebdo 4 et 5 et bi-hebdo 1 de Joya → Nova
        markDone(1, 4, 5);

        // comme TaskResetScheduler.weekly() : deux transactions, donc deux événements
        taskService.resetTasks(Recurrence.WEEKLY);
        taskService.resetTasks(Recurrence.BIWEEKLY);

        await(() ->
                jdbcTemplate
                        .queryForList("select body from pending_notification where roommate_id = 2", String.class)
                        .stream()
                        .anyMatch(body -> body.contains("Poubelle plastiques, Poubelle ménagers")));
        sent(0);

        at(21, 10);
        notificationService.sendPending();

        PushRequest request = sent(1).getFirst();
        assertThat(body(request, nova))
                .contains("Cette semaine : Poubelle ménagers, Aspirateur")
                .contains("Ces deux semaines : Poubelle plastiques, Poubelle ménagers");
        // jusqu'au lundi suivant 7h, compté depuis l'envoi
        assertThat(request.headers()).containsEntry("TTL", Long.toString(7 * 24 * 3600L));
    }

    @Test
    void aManualRotationAt3pmIsSentRightAway() throws Exception {
        Device nova = subscribe(2);
        at(9, 15);
        markDone(5);

        mvc.perform(post("/api/tasks/5/rotation")).andExpect(status().isOk());

        assertThat(body(sent(1).getFirst(), nova)).contains("À partir de lundi : Aspirateur");
    }

    @Test
    void aDailyTaskAssignedAt10amIsKeptUntil6amTheNextDay() throws Exception {
        subscribe(2);
        at(9, 10);

        taskService.create(new TaskDefinitionRequest("Vaisselle", "", Recurrence.DAILY, null, 2));

        assertThat(sent(1).getFirst().headers()).containsEntry("TTL", Long.toString(20 * 3600L));
    }

    @Test
    void anEveningRotationIsSentTheNextMorning() throws Exception {
        Device nova = subscribe(2);
        at(9, 21);
        jdbcTemplate.update("delete from task where assignee_id = 2");
        // la vaisselle de Joya, faite ce soir, passe à Nova : à faire à partir de demain 6h
        int dishes = taskService
                .create(new TaskDefinitionRequest("Vaisselle", "", Recurrence.DAILY, null, 1))
                .id();
        markDone(dishes);
        taskService.rotate(dishes);
        await(() -> !jdbcTemplate
                .queryForList("select title from pending_notification where roommate_id = 2", String.class)
                .isEmpty());

        at(10, 10);
        notificationService.sendPending();

        assertThat(body(sent(1).getFirst(), nova)).contains("Vaisselle");
    }

    @Test
    void listsALateTaskToo() throws Exception {
        Device nova = subscribe(2);
        // tâche 6 de Nova, non faite depuis la semaine dernière
        jdbcTemplate.update("update task set due_from = '2026-11-30T06:00:00Z' where id = 6");
        markDone(5);

        taskService.resetTasks(Recurrence.WEEKLY);

        assertThat(body(sent(1).getFirst(), nova)).contains("En retard : Toile (serpillière)");
    }
}
