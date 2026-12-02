package fr.coloc.api.features.roommate.models;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * Corps de {@code PATCH /api/roommates/{id}} (JSON Merge Patch, RFC 7396) : seuls les champs présents sont appliqués.
 * <p>
 * Tous les champs sont obligatoires sur un colocataire : un {@code null} explicite est refusé (400).
 */
@Schema(name = "UpdateRoommate", description = "Seuls les champs envoyés sont modifiés")
public final class UpdateRoommateRequest {

    /** Au moins un caractère non blanc ({@code @NotBlank} refuserait aussi un champ absent). */
    private static final String NOT_BLANK = ".*\\S.*";

    @Size(max = 100)
    @Pattern(regexp = NOT_BLANK, message = "ne doit pas être vide")
    private @Nullable String name;

    @Size(max = 4)
    @Pattern(regexp = NOT_BLANK, message = "ne doit pas être vide")
    private @Nullable String initial;

    @Size(max = 50)
    @Pattern(regexp = NOT_BLANK, message = "ne doit pas être vide")
    private @Nullable String color;

    @Schema(example = "Milo")
    public @Nullable String getName() {
        return name;
    }

    @JsonSetter(nulls = Nulls.FAIL)
    public void setName(String name) {
        this.name = name;
    }

    @Schema(example = "M")
    public @Nullable String getInitial() {
        return initial;
    }

    @JsonSetter(nulls = Nulls.FAIL)
    public void setInitial(String initial) {
        this.initial = initial;
    }

    @Schema(description = "Nom du token de couleur Tailwind côté frontend", example = "milo")
    public @Nullable String getColor() {
        return color;
    }

    @JsonSetter(nulls = Nulls.FAIL)
    public void setColor(String color) {
        this.color = color;
    }
}
