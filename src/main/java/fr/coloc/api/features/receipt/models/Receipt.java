package fr.coloc.api.features.receipt.models;

import java.time.Instant;
import java.util.UUID;

import fr.coloc.api.features.roommate.models.RoommateEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.Nullable;

/** Ticket d'achat, créé automatiquement à chaque achat de produit. */
public record Receipt(
        UUID id,

        @Schema(description = "Lot acheté (il peut avoir été entièrement consommé depuis)")
        UUID productId,

        @Schema(
                description =
                        "Acheteur ; `null` si l'achat n'est assigné à personne, ou si l'acheteur a quitté la coloc",
                example = "2",
                types = {"integer", "null"})
        @Nullable
        Integer roommateId,

        @Schema(description = "Prix payé, en centimes", example = "499")
        int priceCents,

        Instant purchasedAt) {

    public static Receipt from(ReceiptEntity entity) {
        @Nullable RoommateEntity roommate = entity.getRoommate();
        return new Receipt(
                entity.getId(),
                entity.getProductId(),
                roommate != null ? roommate.getId() : null,
                entity.getPriceCents(),
                entity.getPurchasedAt());
    }
}
