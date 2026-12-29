package fr.coloc.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.Objects;

import fr.coloc.api.bootstrap.DataSeeder;
import fr.coloc.api.features.notification.TaskReminderScheduler;
import fr.coloc.api.features.notification.webpush.VapidTestKeys;
import fr.coloc.api.features.task.TaskService;
import fr.coloc.api.features.task.models.Recurrence;
import fr.coloc.api.features.task.models.Task;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(
        properties = {
            "coloc.admin-password=" + ApiIntegrationTest.ADMIN_PASSWORD,
            "coloc.access-code=" + ColocAccessTestConfiguration.ACCESS_CODE,
            "coloc.vapid.public-key=" + VapidTestKeys.PUBLIC_KEY,
            "coloc.vapid.private-key=" + VapidTestKeys.PRIVATE_KEY,
            "coloc.vapid.subject=" + VapidTestKeys.SUBJECT
        })
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, ColocAccessTestConfiguration.class})
class ApiIntegrationTest {

    static final String ADMIN_PASSWORD = "mot-de-passe-de-test";

    @Autowired
    MockMvc mvc;

    @Autowired
    JsonMapper jsonMapper;

    @Autowired
    TaskService taskService;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    DataSeeder dataSeeder;

    @Autowired
    Clock clock;

    /** Le rappel quotidien réel enverrait des notifications aux abonnements de test, à l'heure réelle. */
    @MockitoBean
    TaskReminderScheduler reminderScheduler;

    /** Chaque test repart d'une base contenant uniquement les données de départ (aucun produit, aucun ticket). */
    @BeforeEach
    void resetDatabase() {
        jdbcTemplate.execute("truncate table product, receipt, task, reminder, product_category, roommate cascade");
        dataSeeder.seed();
    }

    /** Achète un lot. Une courte pause garantit des dates d'achat distinctes (ordre « plus ancien d'abord »). */
    JsonNode buy(int categoryId, int quantity, int buyerId, int priceCents) throws Exception {
        Thread.sleep(5);
        String body = mvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId": %d, "quantity": %d, "buyerId": %d, "priceCents": %d}""".formatted(categoryId, quantity, buyerId, priceCents)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return jsonMapper.readTree(body);
    }

    /** Identifiants du compte admin, pour les routes {@code @AdminOnly}. */
    static RequestPostProcessor admin() {
        return httpBasic("admin", ADMIN_PASSWORD);
    }

    @Test
    void clockUsesTheColocTimeZoneRatherThanTheJvmOne() {
        assertThat(clock.getZone()).isEqualTo(ZoneId.of("Europe/Paris"));
    }

    @Test
    void apiRejectsRequestsWithoutAValidAccessCookie() throws Exception {
        mvc.perform(get("/api/roommates").cookie(new Cookie("coloc_access", "invalide")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("urn:coloc:problem:unauthorized"));
    }

    @Test
    void joiningWithTheAccessCodeOpensTheApi() throws Exception {
        Cookie cookie = Objects.requireNonNull(
                mvc.perform(post("/api/access")
                                .cookie(new Cookie("coloc_access", "invalide"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"code\":\"" + ColocAccessTestConfiguration.ACCESS_CODE + "\"}"))
                        .andExpect(status().isNoContent())
                        .andReturn()
                        .getResponse()
                        .getCookie("coloc_access"),
                "cookie coloc_access absent");

        mvc.perform(get("/api/roommates").cookie(cookie)).andExpect(status().isOk());
    }

    @Test
    void healthz() throws Exception {
        mvc.perform(get("/healthz"))
                .andExpect(status().isOk())
                .andExpect(content().string("ok"));
    }

    @Nested
    class Roommates {

        @Test
        void listAndDetail() throws Exception {
            mvc.perform(get("/api/roommates")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(3)));
            mvc.perform(get("/api/roommates/2"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("Nova"));
        }

        @Test
        void unknownRoommateIsProblem404() throws Exception {
            mvc.perform(get("/api/roommates/99"))
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.type").value("urn:coloc:problem:not-found"))
                    .andExpect(jsonPath("$.status").value(404));
        }

        @Test
        void createRequiresAdmin() throws Exception {
            mvc.perform(post("/api/roommates")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Milo\",\"initial\":\"M\",\"color\":\"milo\"}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.type").value("urn:coloc:problem:unauthorized"));
        }

        @Test
        void createAssignsNextIdAfterTheHighest() throws Exception {
            var response = mvc.perform(post("/api/roommates")
                            .with(admin())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Milo\",\"initial\":\"M\",\"color\":\"milo\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").value(4))
                    .andExpect(jsonPath("$.name").value("Milo"))
                    .andReturn()
                    .getResponse();
            assertThat(response.getHeader("Location")).endsWith("/api/roommates/4");

            mvc.perform(get("/api/roommates/4"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.initial").value("M"))
                    .andExpect(jsonPath("$.color").value("milo"));
        }

        @Test
        void createRejectsBlankFields() throws Exception {
            mvc.perform(post("/api/roommates")
                            .with(admin())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"\",\"initial\":\"M\",\"color\":\"milo\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("urn:coloc:problem:validation"))
                    .andExpect(jsonPath("$.errors[0].field").value("name"));
        }

        @Test
        void updateRequiresAdmin() throws Exception {
            mvc.perform(patch("/api/roommates/2")
                            .contentType("application/merge-patch+json")
                            .content("{\"name\":\"Novella\"}"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void updateChangesOnlyTheGivenFields() throws Exception {
            mvc.perform(patch("/api/roommates/2")
                            .with(admin())
                            .contentType("application/merge-patch+json")
                            .content("{\"name\":\"Novella\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("Novella"))
                    .andExpect(jsonPath("$.initial").value("N"))
                    .andExpect(jsonPath("$.color").value("nova"));
            mvc.perform(get("/api/roommates/2")).andExpect(jsonPath("$.name").value("Novella"));
        }

        @Test
        void deleteRequiresAdmin() throws Exception {
            mvc.perform(delete("/api/roommates/2")).andExpect(status().isUnauthorized());
        }

        @Test
        void deleteRemovesTheRoommate() throws Exception {
            mvc.perform(post("/api/roommates")
                            .with(admin())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Milo\",\"initial\":\"M\",\"color\":\"milo\"}"))
                    .andExpect(status().isCreated());

            mvc.perform(delete("/api/roommates/4").with(admin())).andExpect(status().isNoContent());
            mvc.perform(get("/api/roommates/4")).andExpect(status().isNotFound());
            mvc.perform(delete("/api/roommates/4").with(admin())).andExpect(status().isNotFound());
        }

        @Test
        void deleteHandsTheirTasksToTheNextRoommateInRotation() throws Exception {
            mvc.perform(get("/api/tasks/10")).andExpect(jsonPath("$.assigneeId").value(2));

            mvc.perform(delete("/api/roommates/2").with(admin())).andExpect(status().isNoContent());

            mvc.perform(get("/api/tasks/10")).andExpect(jsonPath("$.assigneeId").value(3));
        }

        @Test
        void deleteKeepsTheirPurchasesWithoutBuyer() throws Exception {
            JsonNode product = buy(3, 6, 2, 499);
            String productId = product.get("id").asString();
            String receiptId = product.get("receiptId").asString();

            mvc.perform(delete("/api/roommates/2").with(admin())).andExpect(status().isNoContent());

            mvc.perform(get("/api/products/" + productId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.quantity").value(6))
                    .andExpect(jsonPath("$.buyerId").isEmpty());
            mvc.perform(get("/api/receipts/" + receiptId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.priceCents").value(499))
                    .andExpect(jsonPath("$.roommateId").isEmpty());
        }

        @Test
        void lastRoommateCannotLeaveWhileTasksRemain() throws Exception {
            mvc.perform(delete("/api/roommates/1").with(admin())).andExpect(status().isNoContent());
            mvc.perform(delete("/api/roommates/2").with(admin())).andExpect(status().isNoContent());

            mvc.perform(delete("/api/roommates/3").with(admin()))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.type").value("urn:coloc:problem:last-roommate-with-tasks"));
            mvc.perform(get("/api/roommates/3")).andExpect(status().isOk());
        }
    }

    @Nested
    class ProductCategories {

        static final String NEW_CATEGORY = """
                {"name": "Éponges", "unit": "éponges", "threshold": 3}""";

        @Test
        void managementRequiresAdmin() throws Exception {
            mvc.perform(post("/api/product-categories")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(NEW_CATEGORY))
                    .andExpect(status().isUnauthorized());
            mvc.perform(patch("/api/product-categories/1")
                            .contentType("application/merge-patch+json")
                            .content("{\"threshold\":20}"))
                    .andExpect(status().isUnauthorized());
            mvc.perform(delete("/api/product-categories/1")).andExpect(status().isUnauthorized());
        }

        @Test
        void createAssignsNextIdWithEmptyStock() throws Exception {
            var response = mvc.perform(post("/api/product-categories")
                            .with(admin())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(NEW_CATEGORY))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").value(11))
                    .andExpect(jsonPath("$.name").value("Éponges"))
                    .andExpect(jsonPath("$.stock").value(0))
                    .andExpect(jsonPath("$.lowStock").value(true))
                    .andReturn()
                    .getResponse();
            assertThat(response.getHeader("Location")).endsWith("/api/product-categories/11");

            mvc.perform(get("/api/product-categories/11"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.unit").value("éponges"))
                    .andExpect(jsonPath("$.threshold").value(3));
        }

        @Test
        void createRejectsNegativeThreshold() throws Exception {
            mvc.perform(post("/api/product-categories")
                            .with(admin())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Éponges\",\"unit\":\"éponges\",\"threshold\":-1}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("urn:coloc:problem:validation"))
                    .andExpect(jsonPath("$.errors[0].field").value("threshold"));
        }

        @Test
        void updateThresholdRecomputesLowStock() throws Exception {
            buy(1, 5, 1, 300);
            mvc.perform(get("/api/product-categories/1"))
                    .andExpect(jsonPath("$.lowStock").value(true));

            mvc.perform(patch("/api/product-categories/1")
                            .with(admin())
                            .contentType("application/merge-patch+json")
                            .content("{\"threshold\":4}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("Papier toilette"))
                    .andExpect(jsonPath("$.threshold").value(4))
                    .andExpect(jsonPath("$.stock").value(5))
                    .andExpect(jsonPath("$.lowStock").value(false));
        }

        @Test
        void deleteRemovesAnEmptyCategory() throws Exception {
            mvc.perform(delete("/api/product-categories/1").with(admin())).andExpect(status().isNoContent());
            mvc.perform(get("/api/product-categories/1")).andExpect(status().isNotFound());
            mvc.perform(delete("/api/product-categories/1").with(admin())).andExpect(status().isNotFound());
        }

        @Test
        void deleteIsRejectedWhileStockRemains() throws Exception {
            buy(1, 5, 1, 300);

            mvc.perform(delete("/api/product-categories/1").with(admin()))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.type").value("urn:coloc:problem:category-not-empty"));
            mvc.perform(get("/api/product-categories/1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.stock").value(5));
        }

        @Test
        void stockValueSumsThePurchasePriceOfLotsInStock() throws Exception {
            buy(1, 2, 1, 300);
            buy(1, 10, 2, 450);

            mvc.perform(get("/api/product-categories/1"))
                    .andExpect(jsonPath("$.stockValueCents").value(750));
            mvc.perform(get("/api/product-categories/2"))
                    .andExpect(jsonPath("$.stockValueCents").value(0));

            // Le premier lot est épuisé et supprimé ; le second, entamé, compte pour son prix d'achat complet
            mvc.perform(post("/api/product-categories/1/consumptions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"quantity\":3}"))
                    .andExpect(status().isCreated());

            mvc.perform(get("/api/product-categories"))
                    .andExpect(jsonPath("$[0].id").value(1))
                    .andExpect(jsonPath("$[0].stockValueCents").value(450))
                    .andExpect(jsonPath("$[1].stockValueCents").value(0));
        }
    }

    @Nested
    class Products {

        @Test
        void purchaseCreatesLotAndReceipt() throws Exception {
            var response = mvc.perform(post("/api/products")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"categoryId\":3,\"quantity\":6,\"buyerId\":2,\"priceCents\":499}"))
                    .andExpect(status().isCreated())
                    .andReturn()
                    .getResponse();
            JsonNode product = jsonMapper.readTree(response.getContentAsString());
            String id = product.get("id").asString();
            assertThat(response.getHeader("Location")).endsWith("/api/products/" + id);

            mvc.perform(get("/api/products/" + id))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.categoryId").value(3))
                    .andExpect(jsonPath("$.quantity").value(6))
                    .andExpect(jsonPath("$.buyerId").value(2))
                    .andExpect(jsonPath("$.purchasedAt").isString());

            String receiptId = product.get("receiptId").asString();
            mvc.perform(get("/api/receipts/" + receiptId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.productId").value(id))
                    .andExpect(jsonPath("$.roommateId").value(2))
                    .andExpect(jsonPath("$.priceCents").value(499));

            mvc.perform(get("/api/product-categories/3"))
                    .andExpect(jsonPath("$.stock").value(6))
                    .andExpect(jsonPath("$.lowStock").value(false));
        }

        /** « Non assigné » : produit que personne n'a avancé, avec {@code buyerId} absent ou {@code null}. */
        @ParameterizedTest
        @ValueSource(strings = {"", "\"buyerId\":null,"})
        void purchaseWithoutBuyerCreatesUnassignedLotAndReceipt(String buyer) throws Exception {
            String body = mvc.perform(post("/api/products")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"categoryId\":3,\"quantity\":6," + buyer + "\"priceCents\":499}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.buyerId").value(nullValue()))
                    .andReturn()
                    .getResponse()
                    .getContentAsString();

            String receiptId = jsonMapper.readTree(body).get("receiptId").asString();
            mvc.perform(get("/api/receipts/" + receiptId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.roommateId").value(nullValue()))
                    .andExpect(jsonPath("$.priceCents").value(499));

            mvc.perform(get("/api/product-categories/3"))
                    .andExpect(jsonPath("$.stock").value(6))
                    .andExpect(jsonPath("$.stockValueCents").value(499));
        }

        @Test
        void filterByCategory() throws Exception {
            buy(1, 4, 1, 300);
            buy(2, 6, 1, 500);
            mvc.perform(get("/api/products").param("categoryId", "2"))
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].quantity").value(6));
        }

        @Test
        void invalidBodyListsFieldErrors() throws Exception {
            mvc.perform(post("/api/products")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"categoryId\":3,\"quantity\":0,\"buyerId\":0}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("urn:coloc:problem:validation"))
                    .andExpect(jsonPath("$.errors", hasSize(3)))
                    .andExpect(jsonPath("$.errors[?(@.field == 'quantity')]").exists())
                    .andExpect(jsonPath("$.errors[?(@.field == 'buyerId')]").exists())
                    .andExpect(jsonPath("$.errors[?(@.field == 'priceCents')]").exists());
        }

        @Test
        void unknownBuyerOrCategoryIs422() throws Exception {
            mvc.perform(post("/api/products")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"categoryId\":3,\"quantity\":1,\"buyerId\":9,\"priceCents\":100}"))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.type").value("urn:coloc:problem:unknown-reference"));
            mvc.perform(post("/api/products")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"categoryId\":99,\"quantity\":1,\"buyerId\":1,\"priceCents\":100}"))
                    .andExpect(status().isUnprocessableContent());
            mvc.perform(get("/api/products")).andExpect(jsonPath("$", hasSize(0)));
        }

        @Test
        void malformedIdIs400() throws Exception {
            mvc.perform(get("/api/products/not-a-uuid")).andExpect(status().isBadRequest());
        }

        @Test
        void correctionRequiresAdmin() throws Exception {
            String id = buy(3, 6, 2, 499).get("id").asString();

            mvc.perform(patch("/api/products/" + id)
                            .contentType("application/merge-patch+json")
                            .content("{\"quantity\":4}"))
                    .andExpect(status().isUnauthorized());
            mvc.perform(delete("/api/products/" + id)).andExpect(status().isUnauthorized());
        }

        @Test
        void updateCorrectsCategoryAndQuantity() throws Exception {
            JsonNode product = buy(3, 6, 2, 499);
            String id = product.get("id").asString();

            mvc.perform(patch("/api/products/" + id)
                            .with(admin())
                            .contentType("application/merge-patch+json")
                            .content("{\"categoryId\":2,\"quantity\":4}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.categoryId").value(2))
                    .andExpect(jsonPath("$.quantity").value(4))
                    .andExpect(jsonPath("$.buyerId").value(2));

            mvc.perform(get("/api/product-categories/3"))
                    .andExpect(jsonPath("$.stock").value(0));
            mvc.perform(get("/api/product-categories/2"))
                    .andExpect(jsonPath("$.stock").value(4));
            mvc.perform(get("/api/receipts/" + product.get("receiptId").asString()))
                    .andExpect(jsonPath("$.priceCents").value(499));
        }

        @Test
        void deleteRemovesTheLotButKeepsTheReceipt() throws Exception {
            JsonNode product = buy(3, 6, 2, 499);
            String id = product.get("id").asString();

            mvc.perform(delete("/api/products/" + id).with(admin())).andExpect(status().isNoContent());

            mvc.perform(get("/api/products/" + id)).andExpect(status().isNotFound());
            mvc.perform(get("/api/product-categories/3"))
                    .andExpect(jsonPath("$.stock").value(0));
            mvc.perform(get("/api/receipts/" + product.get("receiptId").asString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.priceCents").value(499));
            mvc.perform(delete("/api/products/" + id).with(admin())).andExpect(status().isNotFound());
        }
    }

    @Nested
    class Consumptions {

        @Test
        void consumesOldestLotsFirstAndRemovesEmptyOnes() throws Exception {
            String oldest = buy(1, 2, 1, 100).get("id").asString();
            String newest = buy(1, 50, 2, 2000).get("id").asString();

            mvc.perform(post("/api/product-categories/1/consumptions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"quantity\":5}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.categoryId").value(1))
                    .andExpect(jsonPath("$.consumed").value(5))
                    .andExpect(jsonPath("$.stock").value(47))
                    .andExpect(jsonPath("$.lowStock").value(false));

            mvc.perform(get("/api/products/" + oldest)).andExpect(status().isNotFound());
            mvc.perform(get("/api/products/" + newest))
                    .andExpect(jsonPath("$.quantity").value(47));
        }

        @Test
        void insufficientStockIsRejectedWithoutChanges() throws Exception {
            buy(1, 51, 1, 1000);

            mvc.perform(post("/api/product-categories/1/consumptions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"quantity\":60}"))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.type").value("urn:coloc:problem:insufficient-stock"))
                    .andExpect(jsonPath("$.requested").value(60))
                    .andExpect(jsonPath("$.available").value(51));

            mvc.perform(get("/api/product-categories/1"))
                    .andExpect(jsonPath("$.stock").value(51));
        }

        @Test
        void lowStockFlag() throws Exception {
            buy(1, 12, 1, 1000); // seuil = 10
            mvc.perform(post("/api/product-categories/1/consumptions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"quantity\":3}"))
                    .andExpect(jsonPath("$.stock").value(9))
                    .andExpect(jsonPath("$.lowStock").value(true));
        }

        @Test
        void unknownCategoryIs404AndInvalidQuantityIs400() throws Exception {
            mvc.perform(post("/api/product-categories/99/consumptions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"quantity\":1}"))
                    .andExpect(status().isNotFound());
            mvc.perform(post("/api/product-categories/1/consumptions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"quantity\":0}"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    class Receipts {

        @Test
        void correctionRequiresAdmin() throws Exception {
            String receiptId = buy(3, 6, 2, 499).get("receiptId").asString();

            mvc.perform(patch("/api/receipts/" + receiptId)
                            .contentType("application/merge-patch+json")
                            .content("{\"priceCents\":450}"))
                    .andExpect(status().isUnauthorized());
            mvc.perform(delete("/api/receipts/" + receiptId)).andExpect(status().isUnauthorized());
        }

        @Test
        void updateCorrectsThePrice() throws Exception {
            String receiptId = buy(3, 6, 2, 499).get("receiptId").asString();

            mvc.perform(patch("/api/receipts/" + receiptId)
                            .with(admin())
                            .contentType("application/merge-patch+json")
                            .content("{\"priceCents\":450}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.priceCents").value(450))
                    .andExpect(jsonPath("$.roommateId").value(2));
            mvc.perform(get("/api/receipts/" + receiptId))
                    .andExpect(jsonPath("$.priceCents").value(450));
        }

        @Test
        void updateBuyerAlsoCorrectsTheLotInStock() throws Exception {
            JsonNode product = buy(3, 6, 2, 499);
            String receiptId = product.get("receiptId").asString();

            mvc.perform(patch("/api/receipts/" + receiptId)
                            .with(admin())
                            .contentType("application/merge-patch+json")
                            .content("{\"roommateId\":1}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.roommateId").value(1))
                    .andExpect(jsonPath("$.priceCents").value(499));
            mvc.perform(get("/api/products/" + product.get("id").asString()))
                    .andExpect(jsonPath("$.buyerId").value(1));
        }

        @Test
        void deleteCancelsThePurchaseWithItsLot() throws Exception {
            JsonNode product = buy(3, 6, 2, 499);
            String receiptId = product.get("receiptId").asString();

            mvc.perform(delete("/api/receipts/" + receiptId).with(admin())).andExpect(status().isNoContent());

            mvc.perform(get("/api/receipts/" + receiptId)).andExpect(status().isNotFound());
            mvc.perform(get("/api/products/" + product.get("id").asString())).andExpect(status().isNotFound());
            mvc.perform(get("/api/product-categories/3"))
                    .andExpect(jsonPath("$.stock").value(0));
            mvc.perform(delete("/api/receipts/" + receiptId).with(admin())).andExpect(status().isNotFound());
        }

        @Test
        void receiptOfAConsumedLotCanStillBeCorrectedAndCancelled() throws Exception {
            String receiptId = buy(3, 6, 2, 499).get("receiptId").asString();
            mvc.perform(post("/api/product-categories/3/consumptions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"quantity\":6}"))
                    .andExpect(status().isCreated());

            mvc.perform(patch("/api/receipts/" + receiptId)
                            .with(admin())
                            .contentType("application/merge-patch+json")
                            .content("{\"roommateId\":1}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.roommateId").value(1));
            mvc.perform(delete("/api/receipts/" + receiptId).with(admin())).andExpect(status().isNoContent());
        }

        @Test
        void pagedNewestFirstAndFiltered() throws Exception {
            buy(1, 1, 1, 100);
            buy(2, 1, 2, 200);
            buy(3, 1, 1, 300);

            mvc.perform(get("/api/receipts").param("size", "2"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(2)))
                    .andExpect(jsonPath("$.content[0].priceCents").value(300))
                    .andExpect(jsonPath("$.page.totalElements").value(3))
                    .andExpect(jsonPath("$.page.totalPages").value(2));

            mvc.perform(get("/api/receipts").param("roommateId", "1")).andExpect(jsonPath("$.content", hasSize(2)));

            mvc.perform(get("/api/receipts").param("to", "2000-01-01")).andExpect(jsonPath("$.content", hasSize(0)));
        }

        @Test
        void invalidPaginationIs400() throws Exception {
            mvc.perform(get("/api/receipts").param("size", "0"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("size"));
        }

        @Test
        void receiptsAreReadOnly() throws Exception {
            mvc.perform(post("/api/receipts")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isMethodNotAllowed());
        }
    }

    @Nested
    class Tasks {

        static final String NEW_TASK = """
                {"name": "Plantes", "description": "Arroser le salon", "recurrence": "WEEKLY",
                 "preferredDayOfWeek": 6, "assigneeId": 3}""";

        @Test
        void managementRequiresAdmin() throws Exception {
            mvc.perform(post("/api/tasks")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(NEW_TASK))
                    .andExpect(status().isUnauthorized());
            mvc.perform(put("/api/tasks/10")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(NEW_TASK))
                    .andExpect(status().isUnauthorized());
            mvc.perform(delete("/api/tasks/10")).andExpect(status().isUnauthorized());
        }

        @Test
        void createAssignsNextIdAndIsNotDone() throws Exception {
            var response = mvc.perform(post("/api/tasks")
                            .with(admin())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(NEW_TASK))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").value(11))
                    .andExpect(jsonPath("$.name").value("Plantes"))
                    .andExpect(jsonPath("$.recurrence").value("WEEKLY"))
                    .andExpect(jsonPath("$.preferredDayOfWeek").value(6))
                    .andExpect(jsonPath("$.assigneeId").value(3))
                    .andExpect(jsonPath("$.done").value(false))
                    .andReturn()
                    .getResponse();
            assertThat(response.getHeader("Location")).endsWith("/api/tasks/11");

            mvc.perform(post("/api/tasks")
                            .with(admin())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Vitres\",\"recurrence\":\"MONTHLY\",\"assigneeId\":1}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").value(12))
                    .andExpect(jsonPath("$.description").value(""))
                    .andExpect(jsonPath("$.preferredDayOfWeek").isEmpty());
        }

        @Test
        void replaceOverwritesTheDefinitionButKeepsDone() throws Exception {
            mvc.perform(patch("/api/tasks/10")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"done\":true}"))
                    .andExpect(status().isOk());

            mvc.perform(put("/api/tasks/10")
                            .with(admin())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"name": "Salle de bain", "recurrence": "BIWEEKLY", "assigneeId": 1}"""))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(10))
                    .andExpect(jsonPath("$.name").value("Salle de bain"))
                    .andExpect(jsonPath("$.description").value(""))
                    .andExpect(jsonPath("$.recurrence").value("BIWEEKLY"))
                    .andExpect(jsonPath("$.preferredDayOfWeek").isEmpty())
                    .andExpect(jsonPath("$.assigneeId").value(1))
                    .andExpect(jsonPath("$.done").value(true));
            mvc.perform(get("/api/tasks/10")).andExpect(jsonPath("$.name").value("Salle de bain"));
        }

        @Test
        void definitionErrors() throws Exception {
            mvc.perform(put("/api/tasks/999")
                            .with(admin())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(NEW_TASK))
                    .andExpect(status().isNotFound());
            mvc.perform(post("/api/tasks")
                            .with(admin())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(NEW_TASK.replace("\"assigneeId\": 3", "\"assigneeId\": 99")))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.type").value("urn:coloc:problem:unknown-reference"));
            mvc.perform(post("/api/tasks")
                            .with(admin())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(NEW_TASK.replace("\"preferredDayOfWeek\": 6", "\"preferredDayOfWeek\": 8")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("preferredDayOfWeek"));
        }

        @Test
        void deleteRemovesTheTask() throws Exception {
            mvc.perform(delete("/api/tasks/10").with(admin())).andExpect(status().isNoContent());
            mvc.perform(get("/api/tasks/10")).andExpect(status().isNotFound());
            mvc.perform(delete("/api/tasks/10").with(admin())).andExpect(status().isNotFound());
        }

        @Test
        void listUsesNewFormat() throws Exception {
            mvc.perform(get("/api/tasks/1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.recurrence").value("BIWEEKLY"))
                    .andExpect(jsonPath("$.preferredDayOfWeek").value(3))
                    .andExpect(jsonPath("$.assigneeId").value(1))
                    .andExpect(jsonPath("$.done").value(false));
        }

        @Test
        void patchIsIdempotent() throws Exception {
            for (int i = 0; i < 2; i++) {
                mvc.perform(patch("/api/tasks/10")
                                .contentType("application/merge-patch+json")
                                .content("{\"done\":true}"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.done").value(true))
                        .andExpect(jsonPath("$.assigneeId").value(2));
            }
        }

        @Test
        void patchReassignsButCannotUnassign() throws Exception {
            mvc.perform(patch("/api/tasks/10")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"assigneeId\":3}"))
                    .andExpect(jsonPath("$.assigneeId").value(3))
                    .andExpect(jsonPath("$.done").value(false));
            mvc.perform(patch("/api/tasks/10")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"assigneeId\":null}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("urn:coloc:problem:validation"))
                    .andExpect(jsonPath("$.errors[0].field").value("assigneeId"));
            mvc.perform(get("/api/tasks/10")).andExpect(jsonPath("$.assigneeId").value(3));
        }

        @Test
        void patchErrors() throws Exception {
            mvc.perform(patch("/api/tasks/999")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"done\":true}"))
                    .andExpect(status().isNotFound());
            mvc.perform(patch("/api/tasks/10")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"assigneeId\":9}"))
                    .andExpect(status().isUnprocessableContent());
            mvc.perform(patch("/api/tasks/10")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"assigneeId\":0}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void rotationPassesDoneTaskToNextRoommate() throws Exception {
            mvc.perform(patch("/api/tasks/7")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"done\":true}"));

            // faite, assignée à 3 -> retour au n°1
            mvc.perform(post("/api/tasks/7/rotation"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(7))
                    .andExpect(jsonPath("$.done").value(false))
                    .andExpect(jsonPath("$.assigneeId").value(1));

            Task task7 = taskService.findById(7);
            assertThat(task7.done()).isFalse();
            assertThat(task7.assigneeId()).isEqualTo(1);
        }

        /**
         * Passée au suivant avant la réinitialisation, une tâche hebdo n'est à faire qu'à partir de la prochaine
         * réinitialisation (lundi 7h) : le suivant n'a pas à la refaire dans la semaine en cours.
         */
        @Test
        void rotationMakesTheTaskDueFromTheNextReset() throws Exception {
            mvc.perform(get("/api/tasks/10")).andExpect(jsonPath("$.dueFrom").isEmpty());
            mvc.perform(patch("/api/tasks/10")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"done\":true}"));

            String body = mvc.perform(post("/api/tasks/10/rotation"))
                    .andExpect(status().isOk())
                    .andReturn()
                    .getResponse()
                    .getContentAsString();

            Instant nextMonday = Objects.requireNonNull(
                            CronExpression.parse("0 0 7 * * MON").next(ZonedDateTime.now(clock)))
                    .toInstant();
            assertThat(Instant.parse(jsonMapper.readTree(body).get("dueFrom").asString()))
                    .isEqualTo(nextMonday);
        }

        /**
         * Faite en avance par le suivant, la tâche tourne à la réinitialisation, qui ouvre une nouvelle période : elle
         * est à faire à partir de cette réinitialisation, que garde {@code dueFrom} pour compter un éventuel retard.
         */
        @Test
        void scheduledResetMakesTheTaskDueNow() throws Exception {
            mvc.perform(patch("/api/tasks/10")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"done\":true}"));
            mvc.perform(post("/api/tasks/10/rotation"))
                    .andExpect(jsonPath("$.dueFrom").isNotEmpty());
            mvc.perform(patch("/api/tasks/10")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"done\":true}"));

            Instant before = clock.instant().truncatedTo(ChronoUnit.MILLIS);
            taskService.resetTasks(Recurrence.WEEKLY);

            Task task10 = taskService.findById(10);
            assertThat(task10.dueFrom()).isBetween(before, clock.instant());
            assertThat(task10.assigneeId()).isEqualTo(1); // 2 -> 3 (rotation) -> 1 (réinitialisation)
        }

        /** Hebdo du samedi passée au suivant en avance : à faire le samedi de la semaine où elle est à faire. */
        @Test
        void dueOnIsThePreferredDayOfThePeriodTheTaskIsDueFrom() throws Exception {
            mvc.perform(post("/api/tasks")
                    .with(admin())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(NEW_TASK));
            mvc.perform(patch("/api/tasks/11")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"done\":true}"));

            ZonedDateTime nextMonday =
                    Objects.requireNonNull(CronExpression.parse("0 0 7 * * MON").next(ZonedDateTime.now(clock)));
            mvc.perform(post("/api/tasks/11/rotation"))
                    .andExpect(jsonPath("$.dueOn")
                            .value(nextMonday.toLocalDate().plusDays(5).toString()));
        }

        /** Jamais passée au suivant ({@code dueFrom} vide) : à faire dans la période en cours. */
        @Test
        void taskNeverHandedOverIsDueInTheCurrentPeriod() throws Exception {
            ZonedDateTime now = ZonedDateTime.now(clock);
            ZonedDateTime monday = now.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    .truncatedTo(ChronoUnit.DAYS)
                    .withHour(7);
            if (monday.isAfter(now)) {
                monday = monday.minusWeeks(1);
            }

            mvc.perform(post("/api/tasks")
                            .with(admin())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(NEW_TASK))
                    .andExpect(jsonPath("$.dueFrom").isEmpty())
                    .andExpect(jsonPath("$.dueOn")
                            .value(monday.toLocalDate().plusDays(5).toString()));
        }

        @Test
        void rotationOfUndoneTaskIs422AndChangesNothing() throws Exception {
            mvc.perform(post("/api/tasks/1/rotation"))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.type").value("urn:coloc:problem:task-not-done"));

            Task task1 = taskService.findById(1);
            assertThat(task1.done()).isFalse();
            assertThat(task1.assigneeId()).isEqualTo(1);
        }

        /** Une seconde rotation sans que la tâche soit refaite est refusée : pas de double passage au suivant. */
        @Test
        void rotationTwiceInARowIsRefused() throws Exception {
            mvc.perform(patch("/api/tasks/10")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"done\":true}"));

            mvc.perform(post("/api/tasks/10/rotation")).andExpect(status().isOk());
            mvc.perform(post("/api/tasks/10/rotation")).andExpect(status().isUnprocessableContent());

            assertThat(taskService.findById(10).assigneeId()).isEqualTo(3);
        }

        @Test
        void rotationOfUnknownTaskIs404() throws Exception {
            mvc.perform(post("/api/tasks/999/rotation")).andExpect(status().isNotFound());
        }

        @Test
        void scheduledResetOnlyAffectsDoneTasks() throws Exception {
            mvc.perform(patch("/api/tasks/3")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"done\":true}"));

            taskService.resetTasks(Recurrence.WEEKLY);

            Task task3 = taskService.findById(3);
            assertThat(task3.done()).isFalse();
            assertThat(task3.assigneeId()).isEqualTo(1); // faite, assignée à 3 -> retour au n°1
            assertThat(taskService.findById(10).assigneeId()).isEqualTo(2); // non faite -> inchangée
        }
    }

    @Nested
    class Reminders {

        @Test
        void reminders() throws Exception {
            mvc.perform(get("/api/reminders"))
                    .andExpect(jsonPath("$", hasSize(6)))
                    .andExpect(jsonPath("$[0].id").value(1))
                    .andExpect(jsonPath("$[0].text").isString());
        }

        @Test
        void managementRequiresAdmin() throws Exception {
            mvc.perform(post("/api/reminders")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"text\":\"Sortir le compost\"}"))
                    .andExpect(status().isUnauthorized());
            mvc.perform(patch("/api/reminders/1")
                            .contentType("application/merge-patch+json")
                            .content("{\"text\":\"Sortir le compost\"}"))
                    .andExpect(status().isUnauthorized());
            mvc.perform(delete("/api/reminders/1")).andExpect(status().isUnauthorized());
        }

        @Test
        void createAssignsNextIdAndIsReadable() throws Exception {
            var response = mvc.perform(post("/api/reminders")
                            .with(admin())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"text\":\"Sortir le compost\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").value(7))
                    .andExpect(jsonPath("$.text").value("Sortir le compost"))
                    .andReturn()
                    .getResponse();
            assertThat(response.getHeader("Location")).endsWith("/api/reminders/7");

            mvc.perform(get("/api/reminders/7"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.text").value("Sortir le compost"));
            mvc.perform(get("/api/reminders/99")).andExpect(status().isNotFound());
        }

        @Test
        void updateChangesTheText() throws Exception {
            mvc.perform(patch("/api/reminders/1")
                            .with(admin())
                            .contentType("application/merge-patch+json")
                            .content("{\"text\":\"Sortir le compost\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(1))
                    .andExpect(jsonPath("$.text").value("Sortir le compost"));
            mvc.perform(get("/api/reminders/1")).andExpect(jsonPath("$.text").value("Sortir le compost"));
        }

        @Test
        void deleteRemovesTheReminder() throws Exception {
            mvc.perform(delete("/api/reminders/1").with(admin())).andExpect(status().isNoContent());
            mvc.perform(get("/api/reminders/1")).andExpect(status().isNotFound());
            mvc.perform(delete("/api/reminders/1").with(admin())).andExpect(status().isNotFound());
        }

        @Test
        void textCannotBeBlankOrNull() throws Exception {
            mvc.perform(post("/api/reminders")
                            .with(admin())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"text\":\"  \"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("text"));
            mvc.perform(patch("/api/reminders/1")
                            .with(admin())
                            .contentType("application/merge-patch+json")
                            .content("{\"text\":null}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("text"));
        }
    }

    @Test
    void openApiDocumentsTheColocAccessCookie() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.coloc.type").value("apiKey"))
                .andExpect(jsonPath("$.components.securitySchemes.coloc.in").value("cookie"))
                .andExpect(jsonPath("$.components.securitySchemes.coloc.name").value("coloc_access"))
                .andExpect(jsonPath("$.security[0].coloc").exists())
                .andExpect(jsonPath("$.paths['/api/roommates'].get.responses['401']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/access'].post.security", hasSize(0)))
                .andExpect(
                        jsonPath("$.paths['/api/access'].post.responses['204']").exists())
                .andExpect(
                        jsonPath("$.paths['/api/access'].post.responses['401']").exists());
    }

    @Nested
    class PushSubscriptions {

        static final String ENDPOINT = "https://fcm.googleapis.com/fcm/send/appareil-1";

        /** Clé publique d'un navigateur (point P-256 non compressé) et secret d'authentification, en base64url. */
        static final String P256DH =
                "BDgJb8LCEDBc5UsaDQ_MvsQejrh-aofhS37TmV0EOFvTF_2dynOAyH-KHOyfpIOa6cepiNpZVQSl7mbq3mncfA8";

        static final String AUTH = "d207TuRf63gZAO82GmHKyg";

        static String subscription(int roommateId, String endpoint, String p256dh, String auth) {
            return """
                    {"roommateId": %d, "endpoint": "%s", "keys": {"p256dh": "%s", "auth": "%s"}}""".formatted(roommateId, endpoint, p256dh, auth);
        }

        ResultActions subscribe(int roommateId, String endpoint) throws Exception {
            return mvc.perform(post("/api/push-subscriptions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(subscription(roommateId, endpoint, P256DH, AUTH)));
        }

        int subscriptionCount() {
            return Objects.requireNonNull(
                    jdbcTemplate.queryForObject("select count(*) from push_subscription", Integer.class));
        }

        @Test
        void vapidPublicKeyIsTheConfiguredOne() throws Exception {
            mvc.perform(get("/api/notifications/vapid-public-key"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.publicKey").value(VapidTestKeys.PUBLIC_KEY));
        }

        @Test
        void subscribeCreatesTheSubscription() throws Exception {
            var response = subscribe(2, ENDPOINT)
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.roommateId").value(2))
                    .andExpect(jsonPath("$.endpoint").value(ENDPOINT))
                    .andExpect(jsonPath("$.createdAt").isString())
                    .andReturn()
                    .getResponse();

            assertThat(response.getHeader("Location")).isNull();
            assertThat(subscriptionCount()).isEqualTo(1);
        }

        @Test
        void subscribingAgainWithTheSameEndpointUpdatesIt() throws Exception {
            subscribe(1, ENDPOINT).andExpect(status().isCreated());
            String otherAuth = "AAAAAAAAAAAAAAAAAAAAAA";

            mvc.perform(post("/api/push-subscriptions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(subscription(2, ENDPOINT, P256DH, otherAuth)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.roommateId").value(2));

            assertThat(subscriptionCount()).isEqualTo(1);
            assertThat(jdbcTemplate.queryForObject("select auth from push_subscription", String.class))
                    .isEqualTo(otherAuth);
        }

        @Test
        void subscribeRejectsAnUnknownRoommate() throws Exception {
            subscribe(99, ENDPOINT)
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.type").value("urn:coloc:problem:unknown-reference"));
        }

        /** Le serveur n'envoie des requêtes qu'aux services de push connus, jamais à une adresse choisie (SSRF). */
        @Test
        void subscribeRejectsAnEndpointOutsideTheKnownPushServices() throws Exception {
            for (String endpoint : new String[] {
                "http://fcm.googleapis.com/fcm/send/1",
                "https://evil.example.com/push",
                "https://fcm.googleapis.com.evil.example.com/push",
                "https://fcm.googleapis.com@evil.example.com/push",
                "https://localhost:8080/push",
                "pas une url"
            }) {
                subscribe(1, endpoint)
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.type").value("urn:coloc:problem:validation"))
                        .andExpect(jsonPath("$.errors[0].field").value("endpoint"));
            }
            assertThat(subscriptionCount()).isZero();
        }

        @Test
        void subscribeAcceptsTheEndpointsOfTheMainBrowsers() throws Exception {
            subscribe(1, "https://web.push.apple.com/QGsdf2iZ").andExpect(status().isCreated());
            subscribe(1, "https://updates.push.services.mozilla.com/wpush/v2/gAAA")
                    .andExpect(status().isCreated());
            subscribe(1, "https://wns2-par02p.notify.windows.com/w/?token=BQYAAA")
                    .andExpect(status().isCreated());
        }

        @Test
        void subscribeRejectsInvalidKeys() throws Exception {
            mvc.perform(post("/api/push-subscriptions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(subscription(1, ENDPOINT, AUTH, AUTH)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("keys.p256dh"));
            mvc.perform(post("/api/push-subscriptions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(subscription(1, ENDPOINT, P256DH, P256DH)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("keys.auth"));
            // bonne longueur, mais pas un point de la courbe P-256
            String notOnTheCurve = "BA" + "A".repeat(85);
            mvc.perform(post("/api/push-subscriptions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(subscription(1, ENDPOINT, notOnTheCurve, AUTH)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("keys.p256dh"));
        }

        @Test
        void unsubscribeIsIdempotent() throws Exception {
            subscribe(1, ENDPOINT).andExpect(status().isCreated());

            mvc.perform(delete("/api/push-subscriptions").param("endpoint", ENDPOINT))
                    .andExpect(status().isNoContent());
            mvc.perform(delete("/api/push-subscriptions").param("endpoint", ENDPOINT))
                    .andExpect(status().isNoContent());

            assertThat(subscriptionCount()).isZero();
        }

        @Test
        void aLeavingRoommateLosesTheirSubscriptions() throws Exception {
            subscribe(3, ENDPOINT).andExpect(status().isCreated());
            subscribe(1, "https://fcm.googleapis.com/fcm/send/appareil-2").andExpect(status().isCreated());

            mvc.perform(delete("/api/roommates/3").with(admin())).andExpect(status().isNoContent());

            assertThat(jdbcTemplate.queryForList("select roommate_id from push_subscription", Integer.class))
                    .containsExactly(1);
        }
    }

    /**
     * Les controllers de test ({@code ProbeController} d'{@code AdminOnlyTest} et de {@code ColocAccessTest}) ne
     * doivent pas être ramassés par le scan du contexte complet : la spec exportée ne documenterait plus seulement
     * l'API.
     */
    @Test
    void openApiSpecDocumentsOnlyApplicationRoutes() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/probe']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/access-probe']").doesNotExist());
    }

    /** Vérifie la doc OpenAPI et l'exporte dans target/openapi.json (pour générer les types du frontend). */
    @Test
    void openApiSpecIsGeneratedAndExported() throws Exception {
        String spec = mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Coloc API"))
                .andExpect(jsonPath("$.paths['/api/product-categories/{categoryId}/consumptions'].post")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/tasks/{taskId}'].patch").exists())
                .andExpect(jsonPath("$.paths['/healthz']").doesNotExist())
                .andReturn()
                .getResponse()
                .getContentAsString();

        Path target = Path.of("target", "openapi.json");
        Files.createDirectories(target.getParent());
        Files.writeString(
                target, jsonMapper.writerWithDefaultPrettyPrinter().writeValueAsString(jsonMapper.readTree(spec)));

        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }
}
