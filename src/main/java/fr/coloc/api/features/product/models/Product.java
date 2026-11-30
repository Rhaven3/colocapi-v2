package fr.coloc.api.features.product.models;

import java.time.Instant;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.Nullable;

/** Lot de produit en stock, issu d'un achat. */
public record Product(
        UUID id,
        @Schema(example = "3") int categoryId,

        @Schema(description = "Quantité restante dans le lot", example = "6")
        int quantity,

        @Schema(example = "2") int buyerId,
        Instant purchasedAt,

        @Schema(
                description = "Ticket de l'achat ; `null` pour d'anciens lots importés sans ticket",
                types = {"string", "null"},
                format = "uuid")
        @Nullable
        UUID receiptId) {

    public static Product from(ProductEntity entity) {
        return new Product(
                entity.getId(),
                entity.getCategory().getId(),
                entity.getQuantity(),
                entity.getBuyer().getId(),
                entity.getPurchasedAt(),
                entity.getReceiptId());
    }
}
