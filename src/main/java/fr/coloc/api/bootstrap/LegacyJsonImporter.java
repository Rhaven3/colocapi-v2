package fr.coloc.api.bootstrap;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

import fr.coloc.api.features.product.ProductCategoryRepository;
import fr.coloc.api.features.product.ProductRepository;
import fr.coloc.api.features.product.models.ProductCategoryEntity;
import fr.coloc.api.features.product.models.ProductEntity;
import fr.coloc.api.features.receipt.ReceiptRepository;
import fr.coloc.api.features.receipt.models.ReceiptEntity;
import fr.coloc.api.features.reminder.ReminderRepository;
import fr.coloc.api.features.reminder.models.ReminderEntity;
import fr.coloc.api.features.roommate.RoommateRepository;
import fr.coloc.api.features.roommate.models.RoommateEntity;
import fr.coloc.api.features.task.TaskRepository;
import fr.coloc.api.features.task.models.Recurrence;
import fr.coloc.api.features.task.models.TaskEntity;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Import unique des fichiers JSON de l'ancien backend Node.js dans la base.
 * <p>
 * Les fichiers sont seulement lus : ils restent intacts, ce qui permet de revenir à l'ancien backend.
 * Conversions appliquées :
 * <ul>
 *     <li>produits : identifiants numériques → UUID, date d'achat et ticket retrouvés depuis les tickets ;</li>
 *     <li>tickets : ajout d'un identifiant, {@code price} (euros) → {@code priceCents}, {@code date} → instant UTC ;</li>
 *     <li>catégories : {@code unite}/{@code treshold} → {@code unit}/{@code threshold} ;</li>
 *     <li>tâches : récurrences en anglais, {@code day} (1 = dimanche … 7 = samedi) → {@code preferredDayOfWeek}
 *     (1 = lundi … 7 = dimanche, vide hors de 1 à 7),
 *     assigné absent ou inexistant → premier colocataire ;</li>
 *     <li>rappels : chaînes → {@code {id, text}}.</li>
 * </ul>
 */
@Component
public class LegacyJsonImporter {

    private static final Logger log = LoggerFactory.getLogger(LegacyJsonImporter.class);
    private static final Map<String, Recurrence> RECURRENCES = Map.of(
            "quotidien", Recurrence.DAILY,
            "hebdo", Recurrence.WEEKLY,
            "bi-hebdo", Recurrence.BIWEEKLY,
            "mensuel", Recurrence.MONTHLY,
            "tri-mensuel", Recurrence.QUARTERLY);

    record LegacyRoommate(int id, String name, String initial, String color) {}

    record LegacyCategory(int id, String name, String unite, int treshold) {}

    record LegacyProduct(String id, int quantity, int category, int buyer) {}

    record LegacyReceipt(String productId, int roommateId, BigDecimal price, String date) {}

    record LegacyTask(
            int id,
            String name,
            String description,
            String recurrence,
            Integer day,
            Integer roommateAssigned,
            Boolean done) {}

    private final JsonMapper jsonMapper;
    private final Clock clock;
    private final RoommateRepository roommateRepository;
    private final ProductCategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final ReceiptRepository receiptRepository;
    private final TaskRepository taskRepository;
    private final ReminderRepository reminderRepository;

    public LegacyJsonImporter(
            JsonMapper jsonMapper,
            Clock clock,
            RoommateRepository roommateRepository,
            ProductCategoryRepository categoryRepository,
            ProductRepository productRepository,
            ReceiptRepository receiptRepository,
            TaskRepository taskRepository,
            ReminderRepository reminderRepository) {
        this.jsonMapper = jsonMapper;
        this.clock = clock;
        this.roommateRepository = roommateRepository;
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.receiptRepository = receiptRepository;
        this.taskRepository = taskRepository;
        this.reminderRepository = reminderRepository;
    }

    /** {@code true} si le répertoire contient des données de l'ancien backend. */
    public boolean hasLegacyData(Path dir) {
        return dir != null && Files.isRegularFile(dir.resolve("roommates.json"));
    }

    /** Importe tout le contenu du répertoire, dans une seule transaction (tout ou rien). */
    @Transactional
    public void importFrom(Path dir) {
        log.warn("Import des données de l'ancien backend depuis {}", dir);
        Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);

        List<RoommateEntity> roommates =
                roommateRepository.saveAll(read(dir, "roommates", LegacyRoommate.class).stream()
                        .map(r -> new RoommateEntity(r.id(), r.name(), r.initial(), r.color()))
                        .toList());
        Map<Integer, RoommateEntity> roommatesById = new HashMap<>();
        roommates.forEach(r -> roommatesById.put(r.getId(), r));

        Map<Integer, ProductCategoryEntity> categoriesById = new HashMap<>();
        categoryRepository
                .saveAll(read(dir, "product-categories", LegacyCategory.class).stream()
                        .map(c -> new ProductCategoryEntity(c.id(), c.name(), c.unite(), c.treshold()))
                        .toList())
                .forEach(c -> categoriesById.put(c.getId(), c));

        // Même ancien identifiant de produit → même UUID, pour garder le lien produit ↔ ticket
        Map<String, UUID> productIds = new HashMap<>();
        List<ReceiptEntity> receipts = new ArrayList<>();
        for (LegacyReceipt r : read(dir, "receipts", LegacyReceipt.class)) {
            receipts.add(new ReceiptEntity(
                    UUID.randomUUID(),
                    productIdFor(r.productId(), productIds),
                    require(roommatesById, r.roommateId(), "colocataire d'un ticket"),
                    toCents(r.price()),
                    toInstant(r.date())));
        }
        receiptRepository.saveAll(receipts);

        List<ProductEntity> products = read(dir, "products", LegacyProduct.class).stream()
                .map(p -> {
                    UUID id = productIdFor(p.id(), productIds);
                    Optional<ReceiptEntity> receipt = receipts.stream()
                            .filter(r -> r.getProductId().equals(id))
                            .reduce((first, last) -> last);
                    return new ProductEntity(
                            id,
                            require(categoriesById, p.category(), "catégorie d'un produit"),
                            p.quantity(),
                            require(roommatesById, p.buyer(), "acheteur d'un produit"),
                            receipt.map(ReceiptEntity::getPurchasedAt).orElse(now),
                            receipt.map(ReceiptEntity::getId).orElse(null));
                })
                .filter(p -> p.getQuantity() > 0)
                .toList();
        productRepository.saveAll(products);

        RoommateEntity firstRoommate = roommates.stream()
                .min((a, b) -> Integer.compare(a.getId(), b.getId()))
                .orElseThrow(() -> new IllegalStateException("Aucun colocataire : impossible d'assigner les tâches"));
        taskRepository.saveAll(read(dir, "tasks", LegacyTask.class).stream()
                .map(t -> new TaskEntity(
                        t.id(),
                        t.name(),
                        t.description() == null ? "" : t.description(),
                        toRecurrence(t),
                        toDayOfWeek(t.day()),
                        assigneeOf(t, roommatesById, firstRoommate),
                        Boolean.TRUE.equals(t.done())))
                .toList());

        List<String> texts = read(dir, "reminders", String.class);
        reminderRepository.saveAll(IntStream.range(0, texts.size())
                .mapToObj(i -> new ReminderEntity(i + 1, texts.get(i)))
                .toList());

        log.warn(
                "Import terminé : {} colocataires, {} produits, {} tickets, {} tâches, {} rappels",
                roommates.size(),
                products.size(),
                receipts.size(),
                taskRepository.count(),
                texts.size());
    }

    private <T> List<T> read(Path dir, String name, Class<T> type) {
        Path file = dir.resolve(name + ".json");
        if (!Files.isRegularFile(file) || file.toFile().length() == 0) {
            return List.of();
        }
        return jsonMapper.readValue(
                file.toFile(), jsonMapper.getTypeFactory().constructCollectionType(List.class, type));
    }

    private static <T> T require(Map<Integer, T> byId, int id, String what) {
        T entity = byId.get(id);
        if (entity == null) {
            throw new IllegalStateException(
                    "Import impossible : " + what + " fait référence à l'identifiant inconnu " + id);
        }
        return entity;
    }

    private static RoommateEntity assigneeOf(
            LegacyTask task, Map<Integer, RoommateEntity> roommatesById, RoommateEntity firstRoommate) {
        RoommateEntity assignee = task.roommateAssigned() == null ? null : roommatesById.get(task.roommateAssigned());
        if (assignee == null) {
            log.warn(
                    "Tâche n°{} : colocataire n°{} inexistant, tâche assignée au colocataire n°{}",
                    task.id(),
                    task.roommateAssigned(),
                    firstRoommate.getId());
            return firstRoommate;
        }
        return assignee;
    }

    private static UUID productIdFor(String legacyId, Map<String, UUID> productIds) {
        return productIds.computeIfAbsent(legacyId, id -> {
            try {
                return UUID.fromString(id);
            } catch (IllegalArgumentException notAUuid) {
                return UUID.randomUUID();
            }
        });
    }

    private static int toCents(BigDecimal euros) {
        return euros.movePointRight(2).setScale(0, RoundingMode.HALF_UP).intValueExact();
    }

    /** {@code 2026-09-23} (minuit UTC) ou {@code 2026-09-28T10:04:19.909Z}. */
    private static Instant toInstant(String date) {
        return date.length() == 10
                ? LocalDate.parse(date).atStartOfDay(ZoneOffset.UTC).toInstant()
                : Instant.parse(date);
    }

    /**
     * L'ancien front affichait {@code day} avec {@code days[day - 1]}, où {@code days} commence au dimanche : 1 =
     * dimanche … 7 = samedi. L'API compte de 1 = lundi à 7 = dimanche.
     */
    private static @Nullable Integer toDayOfWeek(@Nullable Integer day) {
        if (day == null || day < 1 || day > 7) {
            return null;
        }
        return day == 1 ? 7 : day - 1;
    }

    private static Recurrence toRecurrence(LegacyTask task) {
        Recurrence recurrence = RECURRENCES.get(task.recurrence());
        if (recurrence == null) {
            throw new IllegalStateException(
                    "Import impossible : tâche n°" + task.id() + ", récurrence inconnue « " + task.recurrence() + " »");
        }
        return recurrence;
    }
}
