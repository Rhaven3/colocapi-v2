package fr.coloc.api.features.task;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.ZoneId;
import java.time.ZonedDateTime;

import fr.coloc.api.features.task.models.Recurrence;
import org.junit.jupiter.api.Test;

class NextResetTest {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");

    /** Mardi 8 décembre 2026, 10h : semaine du lundi 7, semaine de réinitialisation bi-hebdo. */
    private static final ZonedDateTime TUESDAY = at(2026, 12, 8, 10);

    private static ZonedDateTime at(int year, int month, int day, int hour) {
        return ZonedDateTime.of(year, month, day, hour, 0, 0, 0, PARIS);
    }

    @Test
    void dailyTasksResetAt6TheNextMorning() {
        assertThat(TaskCalendar.nextReset(Recurrence.DAILY, TUESDAY))
                .isEqualTo(at(2026, 12, 9, 6).toInstant());
    }

    @Test
    void dailyTasksDoneBefore6ResetTheSameMorning() {
        assertThat(TaskCalendar.nextReset(Recurrence.DAILY, at(2026, 12, 8, 5)))
                .isEqualTo(at(2026, 12, 8, 6).toInstant());
    }

    @Test
    void weeklyTasksResetNextMondayAt7() {
        assertThat(TaskCalendar.nextReset(Recurrence.WEEKLY, TUESDAY))
                .isEqualTo(at(2026, 12, 14, 7).toInstant());
    }

    @Test
    void biweeklyTasksSkipTheMondayOfAnOffWeek() {
        // lundi 14 : semaine sans réinitialisation bi-hebdo
        assertThat(TaskCalendar.nextReset(Recurrence.BIWEEKLY, TUESDAY))
                .isEqualTo(at(2026, 12, 21, 7).toInstant());
    }

    @Test
    void biweeklyTasksDuringAnOffWeekResetTheNextMonday() {
        assertThat(TaskCalendar.nextReset(Recurrence.BIWEEKLY, at(2026, 12, 15, 10)))
                .isEqualTo(at(2026, 12, 21, 7).toInstant());
    }

    @Test
    void monthlyTasksResetOnTheFirstAt1() {
        assertThat(TaskCalendar.nextReset(Recurrence.MONTHLY, TUESDAY))
                .isEqualTo(at(2027, 1, 1, 1).toInstant());
    }

    @Test
    void quarterlyTasksResetOnTheFirstDayOfTheNextQuarter() {
        assertThat(TaskCalendar.nextReset(Recurrence.QUARTERLY, TUESDAY))
                .isEqualTo(at(2027, 1, 1, 1).toInstant());
        assertThat(TaskCalendar.nextReset(Recurrence.QUARTERLY, at(2026, 2, 10, 10)))
                .isEqualTo(at(2026, 4, 1, 1).toInstant());
    }
}
