package fr.coloc.api.product.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * Corps de {@code PATCH /api/products/{categoryId}} (PatchQuantityProductValue de la v1).
 *
 * @param soustraction quantité consommée à retirer du stock de la catégorie
 */
public record ConsumeProductRequest(@NotNull @PositiveOrZero Integer soustraction) {
}
