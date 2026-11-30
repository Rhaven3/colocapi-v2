package fr.coloc.api.reminder;

import io.swagger.v3.oas.annotations.media.Schema;

/** Rappel de vie commune. */
public record Reminder(
        @Schema(example = "1") int id,
        @Schema(example = "Nettoyer la plaque de cuisson après l'avoir utilisée.") String text) {
}
