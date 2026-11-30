package fr.coloc.api.migration;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import fr.coloc.api.common.storage.DataInitializer;
import fr.coloc.api.common.storage.JsonFileStore;
import fr.coloc.api.product.Product;
import fr.coloc.api.product.ProductCategory;
import fr.coloc.api.product.ProductCategoryRepository;
import fr.coloc.api.product.ProductRepository;
import fr.coloc.api.receipt.Receipt;
import fr.coloc.api.receipt.ReceiptRepository;
import fr.coloc.api.reminder.Reminder;
import fr.coloc.api.reminder.ReminderRepository;
import fr.coloc.api.roommate.Roommate;
import fr.coloc.api.roommate.RoommateRepository;
import fr.coloc.api.task.Recurrence;
import fr.coloc.api.task.Task;
import fr.coloc.api.task.TaskRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Conversion unique des données de l'ancien backend Node.js vers le format actuel.
 * <p>
 * Les fichiers d'origine sont d'abord copiés dans {@code <dataDir>/backup-v1-<horodatage>/}.
 * <ul>
 *     <li>produits : identifiants numériques → UUID, {@code category}/{@code buyer} → {@code categoryId}/{@code buyerId},
 *     date d'achat et ticket retrouvés depuis les tickets ;</li>
 *     <li>tickets : ajout d'un {@code id}, {@code price} (euros) → {@code priceCents}, {@code date} → {@code purchasedAt} ;</li>
 *     <li>catégories : {@code unite}/{@code treshold} → {@code unit}/{@code threshold} ;</li>
 *     <li>tâches : récurrences en anglais, {@code day} → {@code preferredDayOfWeek},
 *     {@code roommateAssigned} → {@code assigneeId} (premier colocataire si absent ou inexistant),
 *     {@code done} toujours renseigné ;</li>
 *     <li>rappels : chaînes → objets {@code {id, text}}.</li>
 * </ul>
 * Les colocataires ne changent pas de format.
 */
@Component
public class LegacyDataMigration {

    private static final Logger log = LoggerFactory.getLogger(LegacyDataMigration.class);
    private static final DateTimeFormatter BACKUP_SUFFIX =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC);
    private static final Map<String, Recurrence> RECURRENCES = Map.of(
            "quotidien", Recurrence.DAILY,
            "hebdo", Recurrence.WEEKLY,
            "bi-hebdo", Recurrence.BIWEEKLY,
            "mensuel", Recurrence.MONTHLY,
            "tri-mensuel", Recurrence.QUARTERLY);

    record LegacyProduct(String id, int quantity, int category, int buyer) {
    }

    record LegacyReceipt(String productId, int roommateId, BigDecimal price, String date) {
    }

    record LegacyCategory(int id, String name, String unite, int treshold) {
    }

    record LegacyTask(int id, String name, String description, String recurrence, Integer day,
                      Integer roommateAssigned, Boolean done) {
    }

    private final JsonFileStore store;
    private final Clock clock;

    public LegacyDataMigration(JsonFileStore store, Clock clock) {
        this.store = store;
        this.clock = clock;
    }

    public void migrate() {
        Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
        Path backup = backup(now);
        log.warn("Données de l'ancien backend détectées : migration (sauvegarde dans {})", backup);

        try {
            migrateCategories();
            List<Receipt> receipts = migrateReceiptsAndProducts(now);
            migrateTasks();
            migrateReminders();
            log.warn("Migration terminée ({} tickets convertis)", receipts.size());
        } catch (RuntimeException e) {
            restore(backup);
            throw new IllegalStateException("Migration des anciennes données échouée, fichiers d'origine restaurés", e);
        }
    }

    private void restore(Path backupDir) {
        try (var files = Files.list(backupDir)) {
            for (Path file : files.toList()) {
                Files.copy(file, store.dataDir().resolve(file.getFileName()), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            log.error("Restauration impossible, les fichiers d'origine sont dans {}", backupDir, e);
        }
    }

    private Path backup(Instant now) {
        Path backupDir = store.dataDir().resolve("backup-v1-" + BACKUP_SUFFIX.format(now));
        try {
            Files.createDirectories(backupDir);
            for (String collection : DataInitializer.COLLECTIONS) {
                Path file = store.dataDir().resolve(collection + ".json");
                if (Files.exists(file)) {
                    Files.copy(file, backupDir.resolve(file.getFileName()));
                }
            }
            return backupDir;
        } catch (IOException e) {
            throw new UncheckedIOException("Sauvegarde des anciennes données impossible", e);
        }
    }

    private void migrateCategories() {
        if (!store.exists(ProductCategoryRepository.COLLECTION)) {
            return;
        }
        List<ProductCategory> categories = store.readAll(ProductCategoryRepository.COLLECTION, LegacyCategory.class).stream()
                .map(c -> new ProductCategory(c.id(), c.name(), c.unite(), c.treshold()))
                .toList();
        store.replaceAll(ProductCategoryRepository.COLLECTION, categories);
    }

    private List<Receipt> migrateReceiptsAndProducts(Instant now) {
        // Même ancien identifiant → même UUID, pour garder le lien produit ↔ ticket
        Map<String, UUID> productIds = new HashMap<>();

        List<Receipt> receipts = new ArrayList<>();
        if (store.exists(ReceiptRepository.COLLECTION)) {
            for (LegacyReceipt r : store.readAll(ReceiptRepository.COLLECTION, LegacyReceipt.class)) {
                receipts.add(new Receipt(UUID.randomUUID(), productIdFor(r.productId(), productIds),
                        r.roommateId(), toCents(r.price()), toInstant(r.date())));
            }
            store.replaceAll(ReceiptRepository.COLLECTION, receipts);
        }

        if (store.exists(ProductRepository.COLLECTION)) {
            List<Product> products = store.readAll(ProductRepository.COLLECTION, LegacyProduct.class).stream()
                    .map(p -> {
                        UUID id = productIdFor(p.id(), productIds);
                        Optional<Receipt> receipt = receipts.stream().filter(r -> r.productId().equals(id)).reduce((a, b) -> b);
                        return new Product(id, p.category(), p.quantity(), p.buyer(),
                                receipt.map(Receipt::purchasedAt).orElse(now),
                                receipt.map(Receipt::id).orElse(null));
                    })
                    .toList();
            store.replaceAll(ProductRepository.COLLECTION, products);
        }
        return receipts;
    }

    private void migrateTasks() {
        if (!store.exists(TaskRepository.COLLECTION)) {
            return;
        }
        Set<Integer> roommateIds = store.readAll(RoommateRepository.COLLECTION, Roommate.class).stream()
                .map(Roommate::id)
                .collect(Collectors.toSet());
        List<Task> tasks = store.readAll(TaskRepository.COLLECTION, LegacyTask.class).stream()
                .map(t -> new Task(t.id(), t.name(), t.description(), toRecurrence(t),
                        t.day() != null && t.day() >= 1 && t.day() <= 7 ? t.day() : null,
                        existingAssignee(t, roommateIds),
                        Boolean.TRUE.equals(t.done())))
                .toList();
        store.replaceAll(TaskRepository.COLLECTION, tasks);
    }

    private void migrateReminders() {
        if (!store.exists(ReminderRepository.COLLECTION)) {
            return;
        }
        List<String> texts = store.readAll(ReminderRepository.COLLECTION, String.class);
        List<Reminder> reminders = IntStream.range(0, texts.size())
                .mapToObj(i -> new Reminder(i + 1, texts.get(i)))
                .toList();
        store.replaceAll(ReminderRepository.COLLECTION, reminders);
    }

    /**
     * Une tâche est toujours assignée : un assigné absent ou inexistant est remplacé
     * par le premier colocataire (plus petit identifiant).
     */
    private static int existingAssignee(LegacyTask task, Set<Integer> roommateIds) {
        Integer assignee = task.roommateAssigned();
        if (assignee != null && roommateIds.contains(assignee)) {
            return assignee;
        }
        int first = roommateIds.stream().min(Integer::compare)
                .orElseThrow(() -> new IllegalStateException("Aucun colocataire : impossible d'assigner les tâches"));
        log.warn("Tâche n°{} : colocataire n°{} inexistant, tâche assignée au colocataire n°{}", task.id(), assignee, first);
        return first;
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

    private static Recurrence toRecurrence(LegacyTask task) {
        Recurrence recurrence = RECURRENCES.get(task.recurrence());
        if (recurrence == null) {
            throw new IllegalStateException(
                    "Tâche n°" + task.id() + " : récurrence inconnue « " + task.recurrence() + " », migration impossible");
        }
        return recurrence;
    }
}
