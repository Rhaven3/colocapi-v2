package fr.coloc.api.features.product.models;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(name = "CreateProductCategory", description = "Nouvelle catégorie de produit, sans stock")
public record CreateProductCategoryRequest(
        @Schema(example = "Éponges", requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 100)
        String name,

        @Schema(example = "éponges", requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 50)
        String unit,

        @Schema(
                description = "Seuil en dessous duquel le stock est bas",
                example = "3",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull
        @Min(0)
        Integer threshold) {}
