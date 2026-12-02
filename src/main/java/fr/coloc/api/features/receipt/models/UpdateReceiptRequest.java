package fr.coloc.api.features.receipt.models;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import org.jspecify.annotations.Nullable;

/**
 * Corps de {@code PATCH /api/receipts/{id}} (JSON Merge Patch, RFC 7396) : correction de l'achat.
 * Seuls les champs présents sont appliqués ; un {@code null} explicite est refusé (400).
 */
@Schema(name = "UpdateReceipt", description = "Seuls les champs envoyés sont modifiés")
public final class UpdateReceiptRequest {

    @Min(0)
    private @Nullable Integer priceCents;

    @Min(1)
    private @Nullable Integer roommateId;

    @Schema(description = "Prix payé, en centimes", example = "450")
    public @Nullable Integer getPriceCents() {
        return priceCents;
    }

    @JsonSetter(nulls = Nulls.FAIL)
    public void setPriceCents(Integer priceCents) {
        this.priceCents = priceCents;
    }

    @Schema(description = "Acheteur ; aussi corrigé sur le lot s'il est encore en stock", example = "1")
    public @Nullable Integer getRoommateId() {
        return roommateId;
    }

    @JsonSetter(nulls = Nulls.FAIL)
    public void setRoommateId(Integer roommateId) {
        this.roommateId = roommateId;
    }
}
