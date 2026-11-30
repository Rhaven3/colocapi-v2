package fr.coloc.api.features.product.models;

import io.swagger.v3.oas.annotations.media.Schema;

/** Résultat d'une consommation de stock. */
public record Consumption(
        @Schema(example = "1") int categoryId,
        @Schema(example = "3") int consumed,

        @Schema(description = "Stock restant après consommation", example = "48")
        long stock,

        boolean lowStock) {}
