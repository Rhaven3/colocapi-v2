package fr.coloc.api.features.notification;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Base64;

import fr.coloc.api.ColocAccessTestConfiguration;
import fr.coloc.api.TestcontainersConfiguration;
import fr.coloc.api.bootstrap.DataSeeder;
import fr.coloc.api.features.notification.webpush.EcKeys;
import fr.coloc.api.features.notification.webpush.PushSender;
import fr.coloc.api.features.notification.webpush.VapidTestKeys;
import fr.coloc.api.features.task.TaskService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Un rappel qui échoue pour un colocataire n'empêche pas ceux des autres. Contexte Spring à part : {@link TaskService}
 * y est espionné.
 */
@SpringBootTest(
        properties = {
            "coloc.access-code=" + ColocAccessTestConfiguration.ACCESS_CODE,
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
class TaskReminderFailureTest {

    private static final Base64.Encoder BASE64_URL = Base64.getUrlEncoder().withoutPadding();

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

    @MockitoSpyBean
    TaskService taskService;

    @MockitoBean
    PendingNotificationScheduler scheduler;

    @MockitoBean
    TaskReminderScheduler reminderScheduler;

    @MockitoBean
    PushSender pushSender;

    @Test
    void aRoommateWhoseReminderFailsDoesNotStopTheOthers() throws Exception {
        jdbcTemplate.execute("truncate table product, receipt, task, reminder, product_category, roommate cascade");
        jdbcTemplate.execute("truncate table notification_log");
        dataSeeder.seed();
        when(pushSender.send(any())).thenReturn(201);
        // mardi 8 décembre 2026, 10h : Nova (2) a sa poubelle plastiques du lundi en retard (tâche 3 de Lila
        // réassignée)
        clock.set(ZonedDateTime.of(2026, 12, 8, 10, 0, 0, 0, ZoneId.of("Europe/Paris")));
        jdbcTemplate.update("update task set assignee_id = 2 where id = 3");
        mvc.perform(post("/api/push-subscriptions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roommateId": 2, "endpoint": "https://fcm.googleapis.com/fcm/send/echec", \
                                "keys": {"p256dh": "%s", "auth": "%s"}}""".formatted(
                                        BASE64_URL.encodeToString(
                                                EcKeys.raw(EcKeys.generate().getPublic())),
                                        BASE64_URL.encodeToString(new byte[16]))))
                .andExpect(status().isCreated());
        doThrow(new IllegalStateException("panne")).when(taskService).findDueFor(1);

        notifier.sendReminders();

        verify(pushSender, timeout(5000).times(1)).send(any());
    }
}
