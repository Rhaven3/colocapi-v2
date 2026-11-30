package fr.coloc.api.features.task;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.IsoFields;
import java.time.temporal.TemporalAdjusters;

import org.junit.jupiter.api.Test;

class BiweeklyScheduleTest {

    @Test
    void referenceWeekIsAResetWeekAndTheNextOneIsNot() {
        assertThat(TaskResetScheduler.isBiweeklyWeek(LocalDate.of(2026, 1, 5))).isTrue();
        assertThat(TaskResetScheduler.isBiweeklyWeek(LocalDate.of(2026, 1, 12))).isFalse();
        assertThat(TaskResetScheduler.isBiweeklyWeek(LocalDate.of(2026, 1, 19))).isTrue();
    }

    @Test
    void anyDayOfTheWeekGivesTheSameAnswerAsItsMonday() {
        LocalDate monday = LocalDate.of(2026, 11, 30);
        for (int day = 0; day < 7; day++) {
            assertThat(TaskResetScheduler.isBiweeklyWeek(monday.plusDays(day)))
                    .isEqualTo(TaskResetScheduler.isBiweeklyWeek(monday));
        }
    }

    /** Pas de changement de calendrier en 2026 par rapport à l'ancienne règle des semaines ISO paires. */
    @Test
    void matchesEvenIsoWeeksThroughout2026() {
        for (LocalDate monday = LocalDate.of(2025, 12, 29);
                monday.isBefore(LocalDate.of(2027, 1, 1));
                monday = monday.plusWeeks(1)) {
            boolean evenIsoWeek = monday.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR) % 2 == 0;
            assertThat(TaskResetScheduler.isBiweeklyWeek(monday))
                    .as(monday.toString())
                    .isEqualTo(evenIsoWeek);
        }
    }

    /** 2026 compte 53 semaines ISO : la parité ISO aurait donné 4 semaines entre deux réinitialisations. */
    @Test
    void keepsTwoWeeksBetweenResetsAcrossA53WeekYear() {
        assertThat(LocalDate.of(2026, 12, 28).get(IsoFields.WEEK_OF_WEEK_BASED_YEAR))
                .isEqualTo(53);

        assertThat(TaskResetScheduler.isBiweeklyWeek(LocalDate.of(2026, 12, 21)))
                .isTrue();
        assertThat(TaskResetScheduler.isBiweeklyWeek(LocalDate.of(2026, 12, 28)))
                .isFalse();
        assertThat(TaskResetScheduler.isBiweeklyWeek(LocalDate.of(2027, 1, 4))).isTrue();
    }

    @Test
    void resetsAreAlwaysExactlyTwoWeeksApart() {
        LocalDate previousReset = null;
        LocalDate monday = LocalDate.of(2020, 1, 1).with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
        for (; monday.getYear() < 2040; monday = monday.plusWeeks(1)) {
            if (TaskResetScheduler.isBiweeklyWeek(monday)) {
                if (previousReset != null) {
                    assertThat(previousReset.plusWeeks(2)).as(monday.toString()).isEqualTo(monday);
                }
                previousReset = monday;
            }
        }
    }
}
