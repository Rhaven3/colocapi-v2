package fr.coloc.api.features.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import fr.coloc.api.config.ColocProperties;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.Trigger;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.scheduling.support.SimpleTriggerContext;

class TaskReminderSchedulerTest {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");

    private final TaskReminderNotifier notifier = mock(TaskReminderNotifier.class);

    private final TaskReminderScheduler scheduler = new TaskReminderScheduler(
            notifier,
            new ColocProperties(
                    PARIS,
                    false,
                    null,
                    null,
                    null,
                    new ColocProperties.Notifications(LocalTime.of(9, 45), LocalTime.of(20, 0))));

    @Test
    void runsOnceADayJustAfterSendTime() {
        ScheduledTaskRegistrar registrar = new ScheduledTaskRegistrar();
        scheduler.configureTasks(registrar);

        assertThat(registrar.getTriggerTaskList()).hasSize(1);
        Trigger trigger = registrar.getTriggerTaskList().getFirst().getTrigger();
        Instant afterSendTime =
                ZonedDateTime.of(2026, 12, 8, 9, 46, 0, 0, PARIS).toInstant();
        Instant next = trigger.nextExecution(new SimpleTriggerContext(Clock.fixed(afterSendTime, PARIS)));

        assertThat(next)
                .isEqualTo(ZonedDateTime.of(2026, 12, 9, 9, 45, 30, 0, PARIS).toInstant());
    }

    @Test
    void catchesUpOnStartup() {
        scheduler.catchUpOnStartup();

        verify(notifier).sendReminders();
    }
}
