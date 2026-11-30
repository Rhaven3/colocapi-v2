package fr.coloc.api.receipt;

import java.time.Instant;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** Ticket d'achat, créé automatiquement à chaque achat de produit. */
public record Receipt(
        UUID id,
        @Schema(description = "Lot acheté (il peut avoir été entièrement consommé depuis)") UUID productId,
        @Schema(example = "2") int roommateId,
        @Schema(description = "Prix payé, en centimes", example = "499") int priceCents,
        Instant purchasedAt) {

    static Receipt from(ReceiptEntity entity) {
        return new Receipt(entity.getId(), entity.getProductId(), entity.getRoommate().getId(),
                entity.getPriceCents(), entity.getPurchasedAt());
    }
}
