package fr.coloc.api.features.roommate.models;

import fr.coloc.api.common.persistence.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "roommate")
public class RoommateEntity extends AssignedIdEntity<Integer> {

    @Id
    private Integer id;

    private String name;
    private String initial;
    private String color;

    protected RoommateEntity() {}

    public RoommateEntity(int id, String name, String initial, String color) {
        this.id = id;
        this.name = name;
        this.initial = initial;
        this.color = color;
    }

    public void rename(String name) {
        this.name = name;
    }

    public void changeInitial(String initial) {
        this.initial = initial;
    }

    public void changeColor(String color) {
        this.color = color;
    }

    @Override
    public Integer getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getInitial() {
        return initial;
    }

    public String getColor() {
        return color;
    }
}
