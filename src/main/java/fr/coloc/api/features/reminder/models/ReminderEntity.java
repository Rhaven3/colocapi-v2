package fr.coloc.api.features.reminder.models;

import fr.coloc.api.common.persistence.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "reminder")
public class ReminderEntity extends AssignedIdEntity<Integer> {

    @Id
    private Integer id;

    private String text;

    protected ReminderEntity() {}

    public ReminderEntity(int id, String text) {
        this.id = id;
        this.text = text;
    }

    public void changeText(String text) {
        this.text = text;
    }

    @Override
    public Integer getId() {
        return id;
    }

    public String getText() {
        return text;
    }
}
