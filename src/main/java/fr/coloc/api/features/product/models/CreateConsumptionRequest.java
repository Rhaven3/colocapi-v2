package fr.coloc.api.features.product.models;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(name = "CreateConsumption")
public record CreateConsumptionRequest(
        @Schema(description = "Quantité consommée", example = "3", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull
        @Min(1)
        Integer quantity) {}
