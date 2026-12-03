package fr.coloc.api.features.reminder.models;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(name = "CreateReminder", description = "Nouveau rappel de vie commune")
public record CreateReminderRequest(
        @Schema(example = "Sortir le compost le dimanche soir.", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank
        @Size(max = 500)
        String text) {}
