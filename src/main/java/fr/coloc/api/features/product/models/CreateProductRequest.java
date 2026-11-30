package fr.coloc.api.features.product.models;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(name = "CreateProduct", description = "Achat d'un lot de produit")
public record CreateProductRequest(
        @Schema(example = "3", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Min(1)
        Integer categoryId,

        @Schema(example = "6", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Min(1)
        Integer quantity,

        @Schema(example = "2", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Min(1)
        Integer buyerId,

        @Schema(
                description = "Prix total payé, en centimes",
                example = "499",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull
        @Min(0)
        Integer priceCents) {}
