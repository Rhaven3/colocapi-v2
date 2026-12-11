package fr.coloc.api.features.task;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.ZoneId;
import java.time.ZonedDateTime;

import fr.coloc.api.features.task.models.AssignedTask.Timing;
import fr.coloc.api.features.task.models.Recurrence;
import org.junit.jupiter.api.Test;

class TimingTest {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");

    /** Mardi 8 décembre 2026, 10h : semaine du lundi 7. */
    private static final ZonedDateTime TUESDAY = at(8, 10);

    private static ZonedDateTime at(int day, int hour) {
        return ZonedDateTime.of(2026, 12, day, hour, 0, 0, 0, PARIS);
    }

    @Test
    void aTaskNeverHandedOverIsForTheCurrentPeriod() {
        assertThat(TaskCalendar.timing(Recurrence.WEEKLY, null, TUESDAY)).isEqualTo(Timing.CURRENT);
    }

    @Test
    void aTaskHandedOverAtTheLatestResetIsForTheCurrentPeriod() {
        assertThat(TaskCalendar.timing(Recurrence.WEEKLY, at(7, 7).toInstant(), TUESDAY))
                .isEqualTo(Timing.CURRENT);
        assertThat(TaskCalendar.timing(Recurrence.DAILY, at(8, 6).toInstant().plusMillis(3), TUESDAY))
                .isEqualTo(Timing.CURRENT);
    }

    @Test
    void aResetFiredSlightlyEarlyIsStillForTheCurrentPeriod() {
        assertThat(TaskCalendar.timing(Recurrence.WEEKLY, at(7, 7).toInstant().minusMillis(5), TUESDAY))
                .isEqualTo(Timing.CURRENT);
    }

    @Test
    void aTaskFromAnEarlierPeriodIsLate() {
        assertThat(TaskCalendar.timing(Recurrence.WEEKLY, at(1, 7).toInstant(), TUESDAY))
                .isEqualTo(Timing.LATE);
        assertThat(TaskCalendar.timing(Recurrence.DAILY, at(7, 6).toInstant(), TUESDAY))
                .isEqualTo(Timing.LATE);
    }

    @Test
    void aTaskHandedOverInAdvanceIsUpcoming() {
        assertThat(TaskCalendar.timing(Recurrence.WEEKLY, at(14, 7).toInstant(), TUESDAY))
                .isEqualTo(Timing.UPCOMING);
    }
}
