package fr.coloc.api.features.notification;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import fr.coloc.api.features.notification.models.Notification;
import fr.coloc.api.features.task.models.AssignedTask;
import fr.coloc.api.features.task.models.AssignedTask.Timing;
import fr.coloc.api.features.task.models.Recurrence;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class TaskAssignmentNotificationTest {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");

    /** Mercredi 9 décembre 2026, 15h. */
    private static final ZonedDateTime NOW = ZonedDateTime.of(2026, 12, 9, 15, 0, 0, 0, PARIS);

    private static AssignedTask task(String name, Recurrence recurrence, Timing timing, Duration untilNextReset) {
        return task(name, recurrence, timing, null, untilNextReset);
    }

    private static AssignedTask task(
            String name, Recurrence recurrence, Timing timing, @Nullable LocalDate startsOn, Duration untilNextReset) {
        return new AssignedTask(
                name, recurrence, timing, startsOn, NOW.plus(untilNextReset).toInstant());
    }

    private static Notification notification(AssignedTask... tasks) {
        return TaskAssignmentNotification.of(List.of(tasks), NOW).orElseThrow();
    }

    @Test
    void listsTheTasksOfTheCurrentPeriodTogether() {
        Notification notification = notification(
                task("Aspirateur", Recurrence.WEEKLY, Timing.CURRENT, Duration.ofDays(5)),
                task("Poubelles", Recurrence.WEEKLY, Timing.CURRENT, Duration.ofDays(5)));

        assertThat(notification.title()).isEqualTo("🧹 Tâches à faire");
        assertThat(notification.body()).isEqualTo("Cette semaine : Aspirateur, Poubelles");
        assertThat(notification.url()).isEqualTo("/");
        assertThat(notification.tag()).isEqualTo("tasks-assigned");
        assertThat(notification.topic()).isEqualTo("tasks-assigned");
    }

    @Test
    void groupsByTimingThenRecurrence() {
        Notification notification = notification(
                task("Four", Recurrence.MONTHLY, Timing.CURRENT, Duration.ofDays(20)),
                task("Toile", Recurrence.WEEKLY, Timing.LATE, Duration.ofDays(5)),
                task("Aspirateur", Recurrence.WEEKLY, Timing.CURRENT, Duration.ofDays(5)),
                task("Vaisselle", Recurrence.DAILY, Timing.CURRENT, Duration.ofHours(15)),
                task("Poubelle plastiques", Recurrence.BIWEEKLY, Timing.CURRENT, Duration.ofDays(5)),
                task("Frigo", Recurrence.QUARTERLY, Timing.CURRENT, Duration.ofDays(20)),
                task("Lingettes", Recurrence.MONTHLY, Timing.LATE, Duration.ofDays(20)));

        assertThat(notification.body()).isEqualTo("""
                En retard : Toile, Lingettes
                Aujourd'hui : Vaisselle
                Cette semaine : Aspirateur
                Ces deux semaines : Poubelle plastiques
                Ce mois-ci : Four
                Ce trimestre : Frigo""");
    }

    @Test
    void namesTheDayAnUpcomingTaskStarts() {
        Notification notification = notification(
                task("Aspirateur", Recurrence.WEEKLY, Timing.UPCOMING, LocalDate.of(2026, 12, 14), Duration.ofDays(5)),
                task("Vaisselle", Recurrence.DAILY, Timing.UPCOMING, LocalDate.of(2026, 12, 10), Duration.ofHours(15)),
                task("Four", Recurrence.MONTHLY, Timing.UPCOMING, LocalDate.of(2027, 1, 1), Duration.ofDays(23)),
                task("Frigo", Recurrence.QUARTERLY, Timing.UPCOMING, LocalDate.of(2026, 12, 21), Duration.ofDays(23)),
                task("Toile", Recurrence.WEEKLY, Timing.UPCOMING, LocalDate.of(2026, 12, 14), Duration.ofDays(5)));

        assertThat(notification.body()).isEqualTo("""
                À partir de demain : Vaisselle
                À partir de lundi : Aspirateur, Toile
                À partir du 21 décembre : Frigo
                À partir du 1er janvier : Four""");
    }

    @Test
    void keepsTheNotificationUntilTheEarliestNextReset() {
        Notification notification = notification(
                task("Aspirateur", Recurrence.WEEKLY, Timing.CURRENT, Duration.ofDays(5)),
                task("Vaisselle", Recurrence.DAILY, Timing.CURRENT, Duration.ofHours(15)));

        assertThat(notification.ttl()).isEqualTo(Duration.ofHours(15));
    }

    @Test
    void cutsAVeryLongListToFitTheNotification() {
        String longName = "x".repeat(100);
        AssignedTask[] tasks = new AssignedTask[15];
        for (int i = 0; i < tasks.length; i++) {
            tasks[i] = task(longName + i, Recurrence.WEEKLY, Timing.CURRENT, Duration.ofDays(5));
        }

        String body = notification(tasks).body();

        assertThat(body)
                .hasSize(1000)
                .startsWith("Cette semaine : " + longName + "0")
                .endsWith("…");
    }

    @Test
    void nothingToSendWithoutTasks() {
        assertThat(TaskAssignmentNotification.of(List.of(), NOW)).isEmpty();
    }
}
