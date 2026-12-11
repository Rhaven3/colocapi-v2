package fr.coloc.api.features.notification;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import fr.coloc.api.features.notification.models.Notification;
import fr.coloc.api.features.task.models.DueTask;
import org.junit.jupiter.api.Test;

class TaskReminderNotificationTest {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");

    /** Mardi 8 décembre 2026, 10h. */
    private static final ZonedDateTime NOW = ZonedDateTime.of(2026, 12, 8, 10, 0, 0, 0, PARIS);

    private static DueTask task(String name, int dayOfDecember) {
        return new DueTask(name, LocalDate.of(2026, 12, dayOfDecember));
    }

    private static Notification notification(DueTask... tasks) {
        return TaskReminderNotification.of(List.of(tasks), NOW).orElseThrow();
    }

    @Test
    void groupsTodaysTasksThenLateOnes() {
        Notification notification = notification(task("Aspirateur", 8), task("Poubelles", 6), task("Toile", 7));

        assertThat(notification.title()).isEqualTo("🧹 Tâches du jour");
        assertThat(notification.body())
                .isEqualTo("Aujourd'hui : Aspirateur · En retard : Poubelles (2 j), Toile (1 j)");
        assertThat(notification.url()).isEqualTo("/");
        assertThat(notification.tag()).isEqualTo("tasks-today");
        assertThat(notification.topic()).isEqualTo("tasks-today");
    }

    @Test
    void onlyLateTasks() {
        assertThat(notification(task("Poubelles", 7)).body()).isEqualTo("En retard : Poubelles (1 j)");
    }

    @Test
    void isKeptUntilMidnight() {
        assertThat(notification(task("Aspirateur", 8)).ttl()).isEqualTo(Duration.ofHours(14));
    }

    @Test
    void nothingToRemind() {
        assertThat(TaskReminderNotification.of(List.of(), NOW)).isEmpty();
    }
}
