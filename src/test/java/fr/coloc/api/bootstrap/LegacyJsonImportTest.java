package fr.coloc.api.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import fr.coloc.api.ColocAccessTestConfiguration;
import fr.coloc.api.TestcontainersConfiguration;
import fr.coloc.api.features.roommate.RoommateRepository;
import fr.coloc.api.features.task.TaskRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Démarre l'application sur une base vide avec les vraies données de l'ancien backend
 * ({@code src/test/resources/legacy}) et vérifie le résultat de l'import via l'API.
 */
@SpringBootTest(
        properties = {
            "coloc.legacy-import-dir=src/test/resources/legacy",
            "coloc.access-code=" + ColocAccessTestConfiguration.ACCESS_CODE
        })
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, ColocAccessTestConfiguration.class})
class LegacyJsonImportTest {

    private static final String UUID_PATTERN = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

    @Autowired
    MockMvc mvc;

    @Autowired
    DatabaseInitializer databaseInitializer;

    @Autowired
    RoommateRepository roommateRepository;

    @Autowired
    TaskRepository taskRepository;

    @Test
    void roommatesAreImported() throws Exception {
        mvc.perform(get("/api/roommates")).andExpect(jsonPath("$", hasSize(3)));
        mvc.perform(get("/api/roommates/3"))
                .andExpect(jsonPath("$.name").value("Lila"))
                .andExpect(jsonPath("$.color").value("lila"));
    }

    @Test
    void categoriesAreRenamedAndStockComputed() throws Exception {
        mvc.perform(get("/api/product-categories/1"))
                .andExpect(jsonPath("$.unit").value("rouleaux"))
                .andExpect(jsonPath("$.threshold").value(10))
                .andExpect(jsonPath("$.stock").value(51)); // lots de 1 + 50
    }

    @Test
    void productsGetUuidsAndAreLinkedToTheirReceipt() throws Exception {
        mvc.perform(get("/api/products"))
                .andExpect(jsonPath("$", hasSize(12)))
                .andExpect(jsonPath("$[*].id", everyItem(matchesPattern(UUID_PATTERN))));

        // Catégorie 2, du plus ancien au plus récent : ancien produit n°2, puis deux produits déjà en UUID
        String body = mvc.perform(get("/api/products").param("categoryId", "2"))
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].quantity").value(12))
                .andExpect(jsonPath("$[0].buyerId").value(1))
                .andExpect(jsonPath("$[0].purchasedAt").value("2026-09-23T00:00:00Z"))
                .andExpect(jsonPath("$[1].id").value("a4e3dc23-809f-4018-ab19-f76b9840d9d9"))
                .andExpect(jsonPath("$[1].purchasedAt").value("2026-09-28T14:53:01.757Z"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String receiptId = JsonPath.read(body, "$[0].receiptId");
        mvc.perform(get("/api/receipts/" + receiptId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priceCents").value(450));
    }

    @Test
    void receiptsAreConverted() throws Exception {
        mvc.perform(get("/api/receipts").param("size", "100"))
                .andExpect(jsonPath("$.page.totalElements").value(21))
                .andExpect(jsonPath("$.content[0].purchasedAt").value("2026-09-30T14:16:05.197Z"))
                .andExpect(jsonPath("$.content[0].priceCents").value(1000))
                .andExpect(jsonPath("$.content[0].productId").value("ffe7abc9-a4f0-4f00-b0fc-9a7883d45044"));
    }

    @Test
    void tasksAreConverted() throws Exception {
        mvc.perform(get("/api/tasks/7"))
                .andExpect(jsonPath("$.recurrence").value("MONTHLY"))
                .andExpect(jsonPath("$.preferredDayOfWeek").value(5)) // day 6 : vendredi
                .andExpect(jsonPath("$.assigneeId").value(3))
                .andExpect(jsonPath("$.done").value(true));
        mvc.perform(get("/api/tasks/10"))
                .andExpect(jsonPath("$.recurrence").value("WEEKLY"))
                .andExpect(jsonPath("$.done").value(false));
    }

    @Test
    void taskDaysAreShiftedToStartOnMonday() throws Exception {
        // L'ancien front affichait day 1 = dimanche … 7 = samedi ; l'API compte 1 = lundi … 7 = dimanche
        mvc.perform(get("/api/tasks/3"))
                .andExpect(jsonPath("$.preferredDayOfWeek").value(7)); // day 1 : dimanche
        mvc.perform(get("/api/tasks/4"))
                .andExpect(jsonPath("$.preferredDayOfWeek").value(6)); // day 7 : samedi
        mvc.perform(get("/api/tasks/5"))
                .andExpect(jsonPath("$.preferredDayOfWeek").value(1)); // day 2 : lundi
    }

    @Test
    void tasksAssignedToUnknownRoommateGoToFirstRoommate() throws Exception {
        // tâches 4 et 8 : colocataire n°4 inexistant
        mvc.perform(get("/api/tasks/4")).andExpect(jsonPath("$.assigneeId").value(1));
        mvc.perform(get("/api/tasks/8")).andExpect(jsonPath("$.assigneeId").value(1));
        mvc.perform(get("/api/tasks/5")).andExpect(jsonPath("$.assigneeId").value(1));
    }

    @Test
    void remindersAreConverted() throws Exception {
        mvc.perform(get("/api/reminders"))
                .andExpect(jsonPath("$", hasSize(6)))
                .andExpect(jsonPath("$[5].id").value(6))
                .andExpect(jsonPath("$[5].text").value("Tirer la chasse d'eau, même la nuit."));
    }

    @Test
    void importRunsOnlyOnce() {
        databaseInitializer.initialize();

        assertThat(roommateRepository.count()).isEqualTo(3);
        assertThat(taskRepository.count()).isEqualTo(10);
    }
}
