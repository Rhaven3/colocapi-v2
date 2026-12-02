package fr.coloc.api.features.product.models;

import static fr.coloc.api.common.web.Patterns.NOT_BLANK;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * Corps de {@code PATCH /api/product-categories/{id}} (JSON Merge Patch, RFC 7396) : seuls les champs présents
 * sont appliqués. Tous les champs sont obligatoires sur une catégorie : un {@code null} explicite est refusé (400).
 */
@Schema(name = "UpdateProductCategory", description = "Seuls les champs envoyés sont modifiés")
public final class UpdateProductCategoryRequest {

    @Size(max = 100)
    @Pattern(regexp = NOT_BLANK, message = "ne doit pas être vide")
    private @Nullable String name;

    @Size(max = 50)
    @Pattern(regexp = NOT_BLANK, message = "ne doit pas être vide")
    private @Nullable String unit;

    @Min(0)
    private @Nullable Integer threshold;

    @Schema(example = "Éponges")
    public @Nullable String getName() {
        return name;
    }

    @JsonSetter(nulls = Nulls.FAIL)
    public void setName(String name) {
        this.name = name;
    }

    @Schema(example = "éponges")
    public @Nullable String getUnit() {
        return unit;
    }

    @JsonSetter(nulls = Nulls.FAIL)
    public void setUnit(String unit) {
        this.unit = unit;
    }

    @Schema(description = "Seuil en dessous duquel le stock est bas", example = "3")
    public @Nullable Integer getThreshold() {
        return threshold;
    }

    @JsonSetter(nulls = Nulls.FAIL)
    public void setThreshold(Integer threshold) {
        this.threshold = threshold;
    }
}
