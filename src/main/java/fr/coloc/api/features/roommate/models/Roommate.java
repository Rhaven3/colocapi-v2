package fr.coloc.api.features.roommate.models;

import io.swagger.v3.oas.annotations.media.Schema;

/** Colocataire. */
public record Roommate(
        @Schema(example = "1") int id,
        @Schema(example = "Joya") String name,
        @Schema(example = "J") String initial,

        @Schema(description = "Nom du token de couleur Tailwind côté frontend", example = "joya")
        String color) {

    public static Roommate from(RoommateEntity entity) {
        return new Roommate(entity.getId(), entity.getName(), entity.getInitial(), entity.getColor());
    }
}
