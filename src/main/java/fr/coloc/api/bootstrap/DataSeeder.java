package fr.coloc.api.bootstrap;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;

import fr.coloc.api.features.product.ProductCategoryRepository;
import fr.coloc.api.features.product.models.ProductCategoryEntity;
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
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Données de départ d'une installation neuve ({@code classpath:seed/}) : colocataires, catégories,
 * tâches et rappels. Aucun produit ni ticket.
 */
@Component
public class DataSeeder {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    record SeedRoommate(int id, String name, String initial, String color) {}

    record SeedCategory(int id, String name, String unit, int threshold) {}

    record SeedTask(
            int id,
            String name,
            String description,
            Recurrence recurrence,
            @Nullable Integer preferredDayOfWeek,
            int assigneeId,
            boolean done) {}

    record SeedReminder(int id, String text) {}

    private final JsonMapper jsonMapper;
    private final RoommateRepository roommateRepository;
    private final ProductCategoryRepository categoryRepository;
    private final TaskRepository taskRepository;
    private final ReminderRepository reminderRepository;

    public DataSeeder(
            JsonMapper jsonMapper,
            RoommateRepository roommateRepository,
            ProductCategoryRepository categoryRepository,
            TaskRepository taskRepository,
            ReminderRepository reminderRepository) {
        this.jsonMapper = jsonMapper;
        this.roommateRepository = roommateRepository;
        this.categoryRepository = categoryRepository;
        this.taskRepository = taskRepository;
        this.reminderRepository = reminderRepository;
    }

    @Transactional
    public void seed() {
        roommateRepository.saveAll(read("roommates", SeedRoommate.class).stream()
                .map(r -> new RoommateEntity(r.id(), r.name(), r.initial(), r.color()))
                .toList());
        categoryRepository.saveAll(read("product-categories", SeedCategory.class).stream()
                .map(c -> new ProductCategoryEntity(c.id(), c.name(), c.unit(), c.threshold()))
                .toList());
        taskRepository.saveAll(read("tasks", SeedTask.class).stream()
                .map(t -> new TaskEntity(
                        t.id(),
                        t.name(),
                        t.description(),
                        t.recurrence(),
                        t.preferredDayOfWeek(),
                        roommateRepository.getReferenceById(t.assigneeId()),
                        t.done()))
                .toList());
        reminderRepository.saveAll(read("reminders", SeedReminder.class).stream()
                .map(r -> new ReminderEntity(r.id(), r.text()))
                .toList());
        log.info("Base initialisée avec les données de départ");
    }

    private <T> List<T> read(String name, Class<T> type) {
        try (InputStream in = new ClassPathResource("seed/" + name + ".json").getInputStream()) {
            return jsonMapper.readValue(in, jsonMapper.getTypeFactory().constructCollectionType(List.class, type));
        } catch (IOException e) {
            throw new UncheckedIOException("Lecture impossible de seed/" + name + ".json", e);
        }
    }
}
