package fr.coloc.api.features.task;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.ZoneId;
import java.time.ZonedDateTime;

import fr.coloc.api.features.task.models.Recurrence;
import org.junit.jupiter.api.Test;

class PreviousResetTest {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");

    /** Mardi 8 décembre 2026, 10h : semaine du lundi 7, semaine de réinitialisation bi-hebdo. */
    private static final ZonedDateTime TUESDAY = at(2026, 12, 8, 10);

    private static ZonedDateTime at(int year, int month, int day, int hour) {
        return ZonedDateTime.of(year, month, day, hour, 0, 0, 0, PARIS);
    }

    @Test
    void isTheLatestResetOfTheRecurrence() {
        assertThat(TaskCalendar.previousReset(Recurrence.DAILY, TUESDAY)).isEqualTo(at(2026, 12, 8, 6));
        assertThat(TaskCalendar.previousReset(Recurrence.WEEKLY, TUESDAY)).isEqualTo(at(2026, 12, 7, 7));
        assertThat(TaskCalendar.previousReset(Recurrence.MONTHLY, TUESDAY)).isEqualTo(at(2026, 12, 1, 1));
        assertThat(TaskCalendar.previousReset(Recurrence.QUARTERLY, TUESDAY)).isEqualTo(at(2026, 10, 1, 1));
    }

    @Test
    void biweeklyTasksDuringAnOffWeekWentBackToTheMondayBefore() {
        assertThat(TaskCalendar.previousReset(Recurrence.BIWEEKLY, at(2026, 12, 15, 10)))
                .isEqualTo(at(2026, 12, 7, 7));
    }

    @Test
    void includesAResetHappeningRightNow() {
        assertThat(TaskCalendar.previousReset(Recurrence.WEEKLY, at(2026, 12, 7, 7)))
                .isEqualTo(at(2026, 12, 7, 7));
    }
}
