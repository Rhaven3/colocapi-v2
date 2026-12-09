package fr.coloc.api.features.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import fr.coloc.api.ColocAccessTestConfiguration;
import fr.coloc.api.TestcontainersConfiguration;
import fr.coloc.api.features.notification.models.Notification;
import fr.coloc.api.features.notification.webpush.PushSender;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Sans clés VAPID, l'API démarre et les notifications sont désactivées. */
@SpringBootTest(properties = "coloc.access-code=" + ColocAccessTestConfiguration.ACCESS_CODE)
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, ColocAccessTestConfiguration.class})
class NotificationsDisabledTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    NotificationService notificationService;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @MockitoBean
    PushSender pushSender;

    @Test
    void vapidPublicKeyIsUnavailable() throws Exception {
        mvc.perform(get("/api/notifications/vapid-public-key"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.type").value("urn:coloc:problem:notifications-disabled"));
    }

    @Test
    void testIsUnavailable() throws Exception {
        mvc.perform(post("/api/push-subscriptions/test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"endpoint\": \"https://fcm.googleapis.com/fcm/send/appareil-1\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.type").value("urn:coloc:problem:notifications-disabled"));
    }

    @Test
    void notificationsAreNeitherSentNorHeld() throws Exception {
        notificationService.notifyAll(
                new Notification("Stock bas", null, "/products", null, Duration.ofHours(1), "low-stock"));
        notificationService.notifyRoommate(
                1, new Notification("Stock bas", null, "/products", null, Duration.ofHours(1), "low-stock"));

        verify(pushSender, after(300).never()).send(any());
        assertThat(jdbcTemplate.queryForObject("select count(*) from pending_notification", Integer.class))
                .isZero();
    }
}
