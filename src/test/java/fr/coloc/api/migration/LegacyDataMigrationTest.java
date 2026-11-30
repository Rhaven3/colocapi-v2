package fr.coloc.api.migration;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import fr.coloc.api.common.storage.DataInitializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Démarre l'application sur une copie des vraies données de l'ancien backend
 * ({@code src/test/resources/legacy}) et vérifie le résultat de la migration via l'API.
 */
@SpringBootTest
@AutoConfigureMockMvc
class LegacyDataMigrationTest {

    private static final String UUID_PATTERN = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

    @TempDir
    static Path dataDir;

    @DynamicPropertySource
    static void legacyDataDir(DynamicPropertyRegistry registry) {
        registry.add("coloc.data-dir", () -> {
            copyLegacyData();
            return dataDir.toString();
        });
    }

    static void copyLegacyData() {
        try {
            for (Resource file : new PathMatchingResourcePatternResolver().getResources("classpath:legacy/*.json")) {
                Path target = dataDir.resolve(file.getFilename());
                if (Files.notExists(target)) {
                    try (InputStream in = file.getInputStream()) {
                        Files.copy(in, target);
                    }
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Autowired
    MockMvc mvc;

    @Test
    void backupAndVersionMarkerAreWritten() throws IOException {
        assertThat(dataDir.resolve(DataInitializer.VERSION_FILE)).hasContent(DataInitializer.CURRENT_VERSION);
        try (Stream<Path> files = Files.list(dataDir)) {
            Path backup = files.filter(p -> p.getFileName().toString().startsWith("backup-v1-")).findFirst().orElseThrow();
            assertThat(backup.resolve("tasks.json")).content().contains("\"bi-hebdo\"");
        }
    }

    @Test
    void categories() throws Exception {
        mvc.perform(get("/api/product-categories/1"))
                .andExpect(jsonPath("$.unit").value("rouleaux"))
                .andExpect(jsonPath("$.threshold").value(10))
                .andExpect(jsonPath("$.stock").value(51)); // lots de 1 + 50
    }

    @Test
    void productsGetUuidsAndAreLinkedToTheirReceipt() throws Exception {
        mvc.perform(get("/api/products"))
                .andExpect(jsonPath("$", hasSize(12)))
                .andExpect(jsonPath("$[*].id", org.hamcrest.Matchers.everyItem(matchesPattern(UUID_PATTERN))))
                // ancien produit n°2 : ticket du 2026-09-23 à 4,50 €
                .andExpect(jsonPath("$[0].categoryId").value(2))
                .andExpect(jsonPath("$[0].buyerId").value(1))
                .andExpect(jsonPath("$[0].purchasedAt").value("2026-09-23T00:00:00Z"))
                // produit déjà en UUID : identifiant conservé
                .andExpect(jsonPath("$[8].id").value("a4e3dc23-809f-4018-ab19-f76b9840d9d9"))
                .andExpect(jsonPath("$[8].purchasedAt").value("2026-09-28T14:53:01.757Z"));

        String receiptId = com.jayway.jsonpath.JsonPath.read(
                mvc.perform(get("/api/products")).andReturn().getResponse().getContentAsString(), "$[0].receiptId");
        mvc.perform(get("/api/receipts/" + receiptId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priceCents").value(450));
    }

    @Test
    void receipts() throws Exception {
        mvc.perform(get("/api/receipts").param("size", "100"))
                .andExpect(jsonPath("$.page.totalElements").value(21))
                .andExpect(jsonPath("$.content[0].purchasedAt").value("2026-09-30T14:16:05.197Z"))
                .andExpect(jsonPath("$.content[0].priceCents").value(1000))
                .andExpect(jsonPath("$.content[0].productId").value("ffe7abc9-a4f0-4f00-b0fc-9a7883d45044"));
    }

    @Test
    void tasks() throws Exception {
        mvc.perform(get("/api/tasks/7"))
                .andExpect(jsonPath("$.recurrence").value("MONTHLY"))
                .andExpect(jsonPath("$.preferredDayOfWeek").value(6))
                .andExpect(jsonPath("$.assigneeId").value(3))
                .andExpect(jsonPath("$.done").value(true));
        mvc.perform(get("/api/tasks/10"))
                .andExpect(jsonPath("$.recurrence").value("WEEKLY"))
                .andExpect(jsonPath("$.done").value(false));
    }

    @Test
    void tasksAssignedToUnknownRoommateGoToFirstRoommate() throws Exception {
        // tâches 4 et 8 : colocataire n°4 inexistant
        mvc.perform(get("/api/tasks/4")).andExpect(jsonPath("$.assigneeId").value(1));
        mvc.perform(get("/api/tasks/8")).andExpect(jsonPath("$.assigneeId").value(1));
        mvc.perform(get("/api/tasks/5")).andExpect(jsonPath("$.assigneeId").value(1));
    }

    @Test
    void reminders() throws Exception {
        mvc.perform(get("/api/reminders"))
                .andExpect(jsonPath("$", hasSize(6)))
                .andExpect(jsonPath("$[5].id").value(6))
                .andExpect(jsonPath("$[5].text").value("Tirer la chasse d'eau, même la nuit."));
    }

    @Test
    void roommatesAreUnchanged() throws Exception {
        mvc.perform(get("/api/roommates/3"))
                .andExpect(jsonPath("$.name").value("Lila"))
                .andExpect(jsonPath("$.color").value("lila"));
    }
}
