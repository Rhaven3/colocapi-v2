package fr.coloc.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import fr.coloc.api.product.Product;
import fr.coloc.api.product.ProductService;
import fr.coloc.api.receipt.Receipt;
import fr.coloc.api.receipt.ReceiptService;
import fr.coloc.api.task.Task;
import fr.coloc.api.task.TaskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ColocapiApplicationTests {

    @TempDir
    static Path dataDir;

    @DynamicPropertySource
    static void dataDirProperty(DynamicPropertyRegistry registry) {
        registry.add("coloc.data-dir", () -> dataDir.toString());
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    ProductService productService;
    @Autowired
    ReceiptService receiptService;
    @Autowired
    TaskService taskService;

    /** Chaque test repart des données de seed. */
    @BeforeEach
    void resetData() throws IOException {
        for (Resource seed : new PathMatchingResourcePatternResolver().getResources("classpath:seed/*.json")) {
            try (InputStream in = seed.getInputStream()) {
                Files.copy(in, dataDir.resolve(seed.getFilename()), StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    @Test
    void healthz() throws Exception {
        mvc.perform(get("/healthz")).andExpect(status().isOk()).andExpect(content().string("ok"));
    }

    @Test
    void readOnlyEndpoints() throws Exception {
        mvc.perform(get("/api/roommates")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].name").value("Joya"))
                .andExpect(jsonPath("$[0].color").value("joya"));
        mvc.perform(get("/api/product-categories")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(10)))
                .andExpect(jsonPath("$[0].treshold").value(10))
                .andExpect(jsonPath("$[0].unite").value("rouleaux"));
        mvc.perform(get("/api/reminders")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(6)));
        mvc.perform(get("/api/receipts")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].productId").value("1"))
                .andExpect(jsonPath("$[0].price").value(8.9));
        mvc.perform(get("/api/products")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(12)))
                .andExpect(jsonPath("$[0].id").value("2"));
    }

    @Test
    void tasksOmitMissingFields() throws Exception {
        mvc.perform(get("/api/tasks")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].recurrence").value("bi-hebdo"))
                .andExpect(jsonPath("$[9].done").doesNotExist());
    }

    @Test
    void createProductAlsoCreatesReceipt() throws Exception {
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":6,\"price\":4.99,\"category\":3,\"buyer\":2}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$", hasSize(13)))
                .andExpect(jsonPath("$[12].quantity").value(6))
                .andExpect(jsonPath("$[12].buyer").value(2));

        Product created = productService.findAll().getLast();
        Receipt receipt = receiptService.findAll().getLast();
        assertThat(receipt.productId()).isEqualTo(created.id());
        assertThat(receipt.roommateId()).isEqualTo(2);
        assertThat(receipt.price()).isEqualByComparingTo("4.99");
        assertThat(receipt.date()).matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d{3}Z");
    }

    @Test
    void createProductRejectsInvalidBody() throws Exception {
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":6}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void consumeEmptiesBatchesInOrderAndRemovesEmptyOnes() throws Exception {
        // Catégorie 1 : lot "31092524…" (1 unité) puis lot "01ecbc64…" (50 unités)
        mvc.perform(patch("/api/products/1").contentType(MediaType.APPLICATION_JSON).content("{\"soustraction\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(11)))
                .andExpect(jsonPath("$[*].id", org.hamcrest.Matchers.not(hasItem("31092524-1111-463a-bee1-da3c03a63d46"))))
                .andExpect(jsonPath("$[?(@.id == '01ecbc64-76b1-4837-8736-3f3f6ec3f85b')].quantity").value(48));
    }

    @Test
    void createReceipt() throws Exception {
        mvc.perform(post("/api/receipts").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":\"abc\",\"roommateId\":1,\"price\":2.5,\"date\":\"2026-11-30\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$", hasSize(22)))
                .andExpect(jsonPath("$[21].date").value("2026-11-30"));
    }

    @Test
    void toggleTask() throws Exception {
        mvc.perform(patch("/api/tasks/10/toggle"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[9].done").value(true));
        mvc.perform(patch("/api/tasks/10/toggle"))
                .andExpect(jsonPath("$[9].done").value(false));
        mvc.perform(patch("/api/tasks/999/toggle"))
                .andExpect(status().isNotFound());
    }

    @Test
    void assignAndResetOnlyDoneTasks() {
        // Tâche 7 : faite, assignée à 3 -> ((3 + 1) % 3) + 1 = 2
        taskService.assignAndReset(7);
        // Tâche 1 : non faite -> inchangée
        taskService.assignAndReset(1);

        Task task7 = taskService.findAll().get(6);
        Task task1 = taskService.findAll().get(0);
        assertThat(task7.hasBeenDone()).isFalse();
        assertThat(task7.roommateAssigned()).isEqualTo(2);
        assertThat(task1.roommateAssigned()).isEqualTo(1);
    }
}
