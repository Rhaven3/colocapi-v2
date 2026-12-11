package fr.coloc.api.features.task;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import fr.coloc.api.features.task.models.Recurrence;
import org.junit.jupiter.api.Test;

class ReminderDayTest {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");

    private static final int TUESDAY = 2;

    private static final int THURSDAY = 4;

    private static ZonedDateTime at(int year, int month, int day, int hour) {
        return ZonedDateTime.of(year, month, day, hour, 0, 0, 0, PARIS);
    }

    // semaine de la réinitialisation du lundi 7 décembre 2026

    @Test
    void weeklyTaskIsRemindedOnItsPreferredDay() {
        assertThat(TaskCalendar.reminderDay(Recurrence.WEEKLY, TUESDAY, null, at(2026, 12, 8, 10)))
                .contains(LocalDate.of(2026, 12, 8));
    }

    @Test
    void weeklyTaskIsStillRemindedOnceItsDayHasPassed() {
        assertThat(TaskCalendar.reminderDay(Recurrence.WEEKLY, TUESDAY, null, at(2026, 12, 9, 10)))
                .contains(LocalDate.of(2026, 12, 8));
    }

    @Test
    void taskWhoseDayIsStillAheadIsNotReminded() {
        assertThat(TaskCalendar.reminderDay(Recurrence.WEEKLY, THURSDAY, null, at(2026, 12, 8, 10)))
                .isEmpty();
    }

    @Test
    void taskWithoutPreferredDayIsRemindedOnTheLastDayOfItsPeriod() {
        assertThat(TaskCalendar.reminderDay(Recurrence.WEEKLY, null, null, at(2026, 12, 13, 10)))
                .contains(LocalDate.of(2026, 12, 13));
        assertThat(TaskCalendar.reminderDay(Recurrence.WEEKLY, null, null, at(2026, 12, 12, 10)))
                .isEmpty();
    }

    @Test
    void dailyTaskIsNeverReminded() {
        assertThat(TaskCalendar.reminderDay(Recurrence.DAILY, null, null, at(2026, 12, 8, 10)))
                .isEmpty();
    }

    @Test
    void taskPassedInAdvanceIsNotReminded() {
        // passée au suivant : à faire à partir du lundi 14 décembre
        assertThat(TaskCalendar.reminderDay(
                        Recurrence.WEEKLY, TUESDAY, at(2026, 12, 14, 7).toInstant(), at(2026, 12, 9, 10)))
                .isEmpty();
    }

    @Test
    void taskLeftFromAPreviousPeriodIsLateSinceItsOwnDueDay() {
        // à faire depuis le lundi 30 novembre, jamais faite
        assertThat(TaskCalendar.reminderDay(
                        Recurrence.WEEKLY, TUESDAY, at(2026, 11, 30, 7).toInstant(), at(2026, 12, 9, 10)))
                .contains(LocalDate.of(2026, 12, 1));
    }
}
