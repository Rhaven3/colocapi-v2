package fr.coloc.api.roommate;

import io.swagger.v3.oas.annotations.media.Schema;

/** Colocataire. */
public record Roommate(
        @Schema(example = "1") int id,
        @Schema(example = "Joya") String name,
        @Schema(example = "J") String initial,
        @Schema(description = "Nom du token de couleur Tailwind côté frontend", example = "joya") String color) {
}
