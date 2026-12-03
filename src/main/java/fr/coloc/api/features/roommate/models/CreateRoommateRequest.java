package fr.coloc.api.features.roommate.models;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(name = "CreateRoommate", description = "Arrivée d'un colocataire")
public record CreateRoommateRequest(
        @Schema(example = "Milo", requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 100)
        String name,

        @Schema(example = "M", requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 4)
        String initial,

        @Schema(
                description = "Nom du token de couleur Tailwind côté frontend",
                example = "milo",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank
        @Size(max = 50)
        String color) {}
