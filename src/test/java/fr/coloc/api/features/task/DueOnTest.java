package fr.coloc.api.features.task;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import fr.coloc.api.features.task.models.Recurrence;
import org.junit.jupiter.api.Test;

class DueOnTest {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");

    private static final int WEDNESDAY = 3;

    private static ZonedDateTime at(int year, int month, int day, int hour) {
        return ZonedDateTime.of(year, month, day, hour, 0, 0, 0, PARIS);
    }

    @Test
    void weeklyTaskIsDueOnItsPreferredDayOfTheWeek() {
        // à faire depuis la réinitialisation du lundi 7 décembre 2026
        assertThat(TaskCalendar.dueOn(Recurrence.WEEKLY, WEDNESDAY, at(2026, 12, 7, 7)))
                .isEqualTo(LocalDate.of(2026, 12, 9));
    }

    @Test
    void taskWithoutPreferredDayIsDueOnTheLastDayOfItsPeriod() {
        assertThat(TaskCalendar.dueOn(Recurrence.WEEKLY, null, at(2026, 12, 7, 7)))
                .isEqualTo(LocalDate.of(2026, 12, 13));
        assertThat(TaskCalendar.dueOn(Recurrence.MONTHLY, null, at(2026, 12, 1, 1)))
                .isEqualTo(LocalDate.of(2026, 12, 31));
        // semaine de réinitialisation bi-hebdo : la période dure deux semaines
        assertThat(TaskCalendar.dueOn(Recurrence.BIWEEKLY, null, at(2026, 12, 7, 7)))
                .isEqualTo(LocalDate.of(2026, 12, 20));
    }

    @Test
    void aResetFiredSlightlyEarlyOpensTheNewPeriod() {
        // réinitialisation hebdo du lundi 7 décembre 2026, déclenchée à 6h59:59,9 au lieu de 7h
        Instant dueFrom = at(2026, 12, 7, 7).minusNanos(100_000_000).toInstant();

        assertThat(TaskCalendar.dueOn(Recurrence.WEEKLY, null, dueFrom, at(2026, 12, 7, 10)))
                .isEqualTo(LocalDate.of(2026, 12, 13));
    }

    @Test
    void dailyTaskIsDueTheSameDayWhateverItsPreferredDay() {
        assertThat(TaskCalendar.dueOn(Recurrence.DAILY, WEDNESDAY, at(2026, 12, 7, 6)))
                .isEqualTo(LocalDate.of(2026, 12, 7));
    }
}
