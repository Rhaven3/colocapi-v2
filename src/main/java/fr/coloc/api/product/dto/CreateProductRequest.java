package fr.coloc.api.product.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** Corps de {@code POST /api/products} (ProductDTO de la v1). */
public record CreateProductRequest(
        @NotNull @PositiveOrZero Integer quantity,
        @NotNull @PositiveOrZero BigDecimal price,
        @NotNull Integer category,
        @NotNull Integer buyer) {
}
