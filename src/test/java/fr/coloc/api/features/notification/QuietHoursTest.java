package fr.coloc.api.features.notification;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalTime;

import org.junit.jupiter.api.Test;

class QuietHoursTest {

    private static final LocalTime QUIET_START = LocalTime.of(20, 0);

    private static final LocalTime SEND_TIME = LocalTime.of(10, 0);

    private static boolean quietAt(int hour, int minute) {
        return QuietHours.isQuiet(LocalTime.of(hour, minute), QUIET_START, SEND_TIME);
    }

    @Test
    void eveningAndNightAreQuiet() {
        assertThat(quietAt(21, 0)).isTrue();
        assertThat(quietAt(0, 30)).isTrue();
        assertThat(quietAt(7, 0)).isTrue();
    }

    @Test
    void dayTimeIsNotQuiet() {
        assertThat(quietAt(14, 0)).isFalse();
        assertThat(quietAt(19, 59)).isFalse();
    }

    @Test
    void quietPeriodStartsAtQuietStartAndEndsAtSendTime() {
        assertThat(quietAt(20, 0)).isTrue();
        assertThat(quietAt(9, 59)).isTrue();
        assertThat(quietAt(10, 0)).isFalse();
    }

    @Test
    void quietPeriodCanStayWithinTheDay() {
        LocalTime start = LocalTime.of(1, 0);
        LocalTime end = LocalTime.of(6, 0);

        assertThat(QuietHours.isQuiet(LocalTime.of(3, 0), start, end)).isTrue();
        assertThat(QuietHours.isQuiet(LocalTime.of(23, 0), start, end)).isFalse();
        assertThat(QuietHours.isQuiet(LocalTime.of(7, 0), start, end)).isFalse();
    }
}
