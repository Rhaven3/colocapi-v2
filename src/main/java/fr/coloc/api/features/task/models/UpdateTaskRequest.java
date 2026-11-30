package fr.coloc.api.features.task.models;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import org.jspecify.annotations.Nullable;

/**
 * Corps de {@code PATCH /api/tasks/{id}} (JSON Merge Patch, RFC 7396) : seuls les champs présents sont appliqués.
 * <p>
 * Une tâche est toujours assignée : {@code "assigneeId": null} est refusé (400) au lieu de désassigner la tâche.
 * <p>
 * Classe à setters (et non record) : Jackson n'appelle un setter que si le champ est présent dans le JSON,
 * ce qui permet de refuser un {@code null} explicite sans rendre les champs obligatoires.
 */
@Schema(name = "UpdateTask", description = "Seuls les champs envoyés sont modifiés")
public final class UpdateTaskRequest {

    private @Nullable Boolean done;

    @Min(1)
    private @Nullable Integer assigneeId;

    @Schema(description = "Nouvel état de la tâche", example = "true")
    public @Nullable Boolean getDone() {
        return done;
    }

    @JsonSetter(nulls = Nulls.FAIL)
    public void setDone(Boolean done) {
        this.done = done;
    }

    @Schema(description = "Nouveau colocataire assigné (une tâche est toujours assignée)", example = "3")
    public @Nullable Integer getAssigneeId() {
        return assigneeId;
    }

    @JsonSetter(nulls = Nulls.FAIL)
    public void setAssigneeId(Integer assigneeId) {
        this.assigneeId = assigneeId;
    }
}
