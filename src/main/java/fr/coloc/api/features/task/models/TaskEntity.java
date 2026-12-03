package fr.coloc.api.features.task.models;

import fr.coloc.api.common.persistence.AssignedIdEntity;
import fr.coloc.api.features.roommate.models.RoommateEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.jspecify.annotations.Nullable;

/** Tâche ménagère récurrente ; toujours assignée à un colocataire. */
@Entity
@Table(name = "task")
public class TaskEntity extends AssignedIdEntity<Integer> {

    @Id
    private Integer id;

    private String name;
    private String description;

    @Enumerated(EnumType.STRING)
    private Recurrence recurrence;

    private @Nullable Integer preferredDayOfWeek;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assignee_id")
    private RoommateEntity assignee;

    private boolean done;

    protected TaskEntity() {}

    public TaskEntity(
            int id,
            String name,
            String description,
            Recurrence recurrence,
            @Nullable Integer preferredDayOfWeek,
            RoommateEntity assignee,
            boolean done) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.recurrence = recurrence;
        this.preferredDayOfWeek = preferredDayOfWeek;
        this.assignee = assignee;
        this.done = done;
    }

    public void setDone(boolean done) {
        this.done = done;
    }

    public void assignTo(RoommateEntity roommate) {
        this.assignee = roommate;
    }

    /** Remplace la définition de la tâche ; son état {@code done} est conservé. */
    public void redefine(
            String name,
            String description,
            Recurrence recurrence,
            @Nullable Integer preferredDayOfWeek,
            RoommateEntity assignee) {
        this.name = name;
        this.description = description;
        this.recurrence = recurrence;
        this.preferredDayOfWeek = preferredDayOfWeek;
        this.assignee = assignee;
    }

    @Override
    public Integer getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public Recurrence getRecurrence() {
        return recurrence;
    }

    public @Nullable Integer getPreferredDayOfWeek() {
        return preferredDayOfWeek;
    }

    public RoommateEntity getAssignee() {
        return assignee;
    }

    public boolean isDone() {
        return done;
    }
}
