package fr.coloc.api.features.task.models;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * Définition complète d'une tâche : corps de {@code POST /api/tasks} et de {@code PUT /api/tasks/{id}}.
 * <p>
 * Un seul DTO pour les deux routes (écart au nommage {@code Create/Update<X>Request}) : le corps est identique, et
 * {@code UpdateTaskRequest} désigne déjà le JSON Merge Patch public. L'état {@code done} n'en fait pas partie :
 * une tâche créée n'est pas faite, et un {@code PUT} le conserve.
 */
@Schema(name = "TaskDefinition", description = "Définition d'une tâche (sans son état `done`)")
public record TaskDefinitionRequest(
        @Schema(example = "Plantes", requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 100)
        String name,

        @Schema(description = "Facultative, vide par défaut", example = "Arroser le salon") @Size(max = 500) @Nullable
        String description,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull
        Recurrence recurrence,

        @Schema(
                description = "Jour suggéré (1 = lundi … 7 = dimanche) ; absent ou `null` si aucun",
                types = {"integer", "null"},
                example = "6")
        @Min(1)
        @Max(7)
        @Nullable
        Integer preferredDayOfWeek,

        @Schema(example = "3", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Min(1)
        Integer assigneeId) {}
