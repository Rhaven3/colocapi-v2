package fr.coloc.api.features.notification.models;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class NotificationTest {

    private static Notification withTopic(@Nullable String topic) {
        return new Notification("Stock bas", null, "/products", null, Duration.ofHours(1), topic);
    }

    @Test
    void capsTheTimeToLiveAtTwentyEightDays() {
        Notification notification = new Notification("Rappel", null, "/reminders", null, Duration.ofDays(40), null);

        assertThat(notification.ttl()).isEqualTo(Duration.ofDays(28));
    }

    @Test
    void rejectsANonPositiveTimeToLive() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Notification("Rappel", null, "/reminders", null, Duration.ZERO, null));
    }

    @Test
    void acceptsATopicOfUpToThirtyTwoUrlSafeCharacters() {
        assertThat(withTopic("tasks-assigned_1").topic()).isEqualTo("tasks-assigned_1");
        assertThat(withTopic("a".repeat(32)).topic()).hasSize(32);
    }

    @Test
    void rejectsATopicTooLongOrWithAForbiddenCharacter() {
        assertThatIllegalArgumentException().isThrownBy(() -> withTopic("a".repeat(33)));
        assertThatIllegalArgumentException().isThrownBy(() -> withTopic("stock bas"));
        assertThatIllegalArgumentException().isThrownBy(() -> withTopic("stock.bas"));
        assertThatIllegalArgumentException().isThrownBy(() -> withTopic(""));
    }

    @Test
    void rejectsAnUrlOutsideTheApp() {
        assertThatIllegalArgumentException()
                .isThrownBy(() ->
                        new Notification("Stock bas", null, "https://example.com", null, Duration.ofHours(1), null));
        assertThatIllegalArgumentException()
                .isThrownBy(
                        () -> new Notification("Stock bas", null, "//example.com", null, Duration.ofHours(1), null));
    }

    @Test
    void rejectsABlankTitle() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Notification(" ", null, "/products", null, Duration.ofHours(1), null));
    }

    @Test
    void rejectsFieldsLongerThanTheirStorage() {
        Duration hour = Duration.ofHours(1);
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Notification("t".repeat(201), null, "/", null, hour, null));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Notification("t", "b".repeat(1001), "/", null, hour, null));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Notification("t", null, "/" + "u".repeat(500), null, hour, null));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Notification("t", null, "/", "g".repeat(101), hour, null));
    }
}
