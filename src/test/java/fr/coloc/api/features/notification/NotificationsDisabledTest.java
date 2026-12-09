package fr.coloc.api.features.notification;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import fr.coloc.api.ColocAccessTestConfiguration;
import fr.coloc.api.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/** Sans clés VAPID, l'API démarre et les notifications sont désactivées. */
@SpringBootTest(properties = "coloc.access-code=" + ColocAccessTestConfiguration.ACCESS_CODE)
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, ColocAccessTestConfiguration.class})
class NotificationsDisabledTest {

    @Autowired
    MockMvc mvc;

    @Test
    void vapidPublicKeyIsUnavailable() throws Exception {
        mvc.perform(get("/api/notifications/vapid-public-key"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.type").value("urn:coloc:problem:notifications-disabled"));
    }
}
