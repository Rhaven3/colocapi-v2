package fr.coloc.api.features.reminder.models;

import io.swagger.v3.oas.annotations.media.Schema;

/** Rappel de vie commune. */
public record Reminder(
        @Schema(example = "1") int id,

        @Schema(example = "Nettoyer la plaque de cuisson après l'avoir utilisée.")
        String text) {

    public static Reminder from(ReminderEntity entity) {
        return new Reminder(entity.getId(), entity.getText());
    }
}
