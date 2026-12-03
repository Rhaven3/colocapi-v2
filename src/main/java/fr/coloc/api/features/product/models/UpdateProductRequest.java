package fr.coloc.api.features.product.models;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import org.jspecify.annotations.Nullable;

/**
 * Corps de {@code PATCH /api/products/{id}} (JSON Merge Patch, RFC 7396) : correction du stock d'un lot.
 * Seuls les champs présents sont appliqués ; un {@code null} explicite est refusé (400).
 * <p>
 * L'acheteur et le prix relèvent de l'achat : ils se corrigent sur le ticket ({@code PATCH /api/receipts/{id}}).
 */
@Schema(name = "UpdateProduct", description = "Seuls les champs envoyés sont modifiés")
public final class UpdateProductRequest {

    @Min(1)
    private @Nullable Integer categoryId;

    @Min(1)
    private @Nullable Integer quantity;

    @Schema(description = "Catégorie du lot", example = "3")
    public @Nullable Integer getCategoryId() {
        return categoryId;
    }

    @JsonSetter(nulls = Nulls.FAIL)
    public void setCategoryId(Integer categoryId) {
        this.categoryId = categoryId;
    }

    @Schema(description = "Quantité restante dans le lot (un lot vide se supprime)", example = "4")
    public @Nullable Integer getQuantity() {
        return quantity;
    }

    @JsonSetter(nulls = Nulls.FAIL)
    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }
}
