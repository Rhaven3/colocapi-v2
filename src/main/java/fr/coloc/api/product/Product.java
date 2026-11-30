package fr.coloc.api.product;

import java.time.Instant;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** Lot de produit en stock, issu d'un achat. */
public record Product(
        UUID id,
        @Schema(example = "3") int categoryId,
        @Schema(description = "Quantité restante dans le lot", example = "6") int quantity,
        @Schema(example = "2") int buyerId,
        Instant purchasedAt,
        @Schema(description = "Ticket de l'achat ; `null` pour d'anciens lots migrés sans ticket",
                types = {"string", "null"}, format = "uuid")
        UUID receiptId) {

    public Product withQuantity(int newQuantity) {
        return new Product(id, categoryId, newQuantity, buyerId, purchasedAt, receiptId);
    }
}
