package fr.coloc.api.features.product.models;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

@Schema(name = "CreateProduct", description = "Achat d'un lot de produit")
public record CreateProductRequest(
        @Schema(example = "3", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Min(1)
        Integer categoryId,

        @Schema(example = "6", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Min(1)
        Integer quantity,

        @Schema(
                description = "Acheteur ; absent ou `null` si l'achat n'est assigné à personne",
                types = {"integer", "null"},
                example = "2")
        @Min(1)
        @Nullable
        Integer buyerId,

        @Schema(
                description = "Prix total payé, en centimes",
                example = "499",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull
        @Min(0)
        Integer priceCents) {}
