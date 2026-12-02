package fr.coloc.api.features.reminder.models;

import static fr.coloc.api.common.web.Patterns.NOT_BLANK;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * Corps de {@code PATCH /api/reminders/{id}} (JSON Merge Patch, RFC 7396) : seuls les champs présents sont appliqués.
 * Un {@code null} explicite est refusé (400).
 */
@Schema(name = "UpdateReminder", description = "Seuls les champs envoyés sont modifiés")
public final class UpdateReminderRequest {

    @Size(max = 500)
    @Pattern(regexp = NOT_BLANK, message = "ne doit pas être vide")
    private @Nullable String text;

    @Schema(example = "Sortir le compost le dimanche soir.")
    public @Nullable String getText() {
        return text;
    }

    @JsonSetter(nulls = Nulls.FAIL)
    public void setText(String text) {
        this.text = text;
    }
}
