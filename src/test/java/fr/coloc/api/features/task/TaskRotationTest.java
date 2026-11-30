package fr.coloc.api.features.task;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class TaskRotationTest {

    private static final List<Integer> ROOMMATES = List.of(1, 2, 3);

    @Test
    void rotatesInIdOrderAndWrapsAround() {
        assertThat(TaskService.nextAssignee(1, ROOMMATES)).isEqualTo(2);
        assertThat(TaskService.nextAssignee(2, ROOMMATES)).isEqualTo(3);
        assertThat(TaskService.nextAssignee(3, ROOMMATES)).isEqualTo(1);
    }

    @Test
    void unknownRoommateStartsFromFirst() {
        assertThat(TaskService.nextAssignee(4, ROOMMATES)).isEqualTo(1);
    }

    @Test
    void worksWithNonContiguousIds() {
        List<Integer> roommates = List.of(2, 5, 9);
        assertThat(TaskService.nextAssignee(5, roommates)).isEqualTo(9);
        assertThat(TaskService.nextAssignee(9, roommates)).isEqualTo(2);
    }
}
