package fr.coloc.api.features.task;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import fr.coloc.api.ColocAccessTestConfiguration;
import fr.coloc.api.TestcontainersConfiguration;
import fr.coloc.api.bootstrap.DataSeeder;
import fr.coloc.api.features.roommate.RoommateService;
import fr.coloc.api.features.task.models.Recurrence;
import fr.coloc.api.features.task.models.TaskDefinitionRequest;
import fr.coloc.api.features.task.models.UpdateTaskRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

/** Publication de {@link TasksAssignedEvent} : seulement quand une tâche change vraiment d'assigné. */
@SpringBootTest(properties = "coloc.access-code=" + ColocAccessTestConfiguration.ACCESS_CODE)
@Import({TestcontainersConfiguration.class, ColocAccessTestConfiguration.class})
@RecordApplicationEvents
class TasksAssignedEventTest {

    @Autowired
    TaskService taskService;

    @Autowired
    RoommateService roommateService;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    DataSeeder dataSeeder;

    @Autowired
    ApplicationEvents events;

    @BeforeEach
    void resetDatabase() {
        jdbcTemplate.execute("truncate table product, receipt, task, reminder, product_category, roommate cascade");
        dataSeeder.seed();
        events.clear();
    }

    private List<Set<Integer>> published() {
        return events.stream(TasksAssignedEvent.class)
                .map(TasksAssignedEvent::roommateIds)
                .toList();
    }

    private void markDone(int... taskIds) {
        for (int id : taskIds) {
            jdbcTemplate.update("update task set done = true where id = ?", id);
        }
    }

    @Test
    void theScheduledResetPublishesOneEventWithEveryNewAssignee() {
        // tâches hebdo 4 et 5 de Joya (1) → Nova (2), 6 de Nova → Lila (3)
        markDone(4, 5, 6);

        taskService.resetTasks(Recurrence.WEEKLY);

        assertThat(published()).containsExactly(Set.of(2, 3));
    }

    @Test
    void aResetWithNothingDonePublishesNothing() {
        taskService.resetTasks(Recurrence.WEEKLY);

        assertThat(published()).isEmpty();
    }

    @Test
    void aResetKeepingTheSameAssigneePublishesNothing() {
        jdbcTemplate.update("update task set assignee_id = 1");
        jdbcTemplate.update("delete from roommate where id in (2, 3)");
        markDone(5);

        taskService.resetTasks(Recurrence.WEEKLY);

        assertThat(published()).isEmpty();
    }

    @Test
    void aManualRotationPublishesTheNextAssignee() {
        markDone(5);

        taskService.rotate(5);

        assertThat(published()).containsExactly(Set.of(2));
    }

    @Test
    void reassigningPublishesTheNewAssigneeOnly() {
        UpdateTaskRequest toLila = new UpdateTaskRequest();
        toLila.setAssigneeId(3);
        taskService.update(5, toLila);

        UpdateTaskRequest stillLila = new UpdateTaskRequest();
        stillLila.setAssigneeId(3);
        taskService.update(5, stillLila);

        UpdateTaskRequest done = new UpdateTaskRequest();
        done.setDone(true);
        taskService.update(5, done);

        assertThat(published()).containsExactly(Set.of(3));
    }

    @Test
    void redefiningWithAnotherAssigneePublishesIt() {
        taskService.replace(5, new TaskDefinitionRequest("Aspirateur", "", Recurrence.WEEKLY, 2, 1));
        taskService.replace(5, new TaskDefinitionRequest("Aspirateur", "", Recurrence.WEEKLY, 2, 2));

        assertThat(published()).containsExactly(Set.of(2));
    }

    @Test
    void creatingATaskPublishesItsAssignee() {
        taskService.create(new TaskDefinitionRequest("Vitres", "", Recurrence.MONTHLY, null, 3));

        assertThat(published()).containsExactly(Set.of(3));
    }

    @Test
    void aLeavingRoommateHandsTheirTasksToTheNextOne() {
        roommateService.delete(3);

        assertThat(published()).containsExactly(Set.of(1));
    }
}
