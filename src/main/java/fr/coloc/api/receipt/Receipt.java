package fr.coloc.api.receipt;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * Ticket d'achat d'un produit.
 *
 * @param productId  identifiant du produit acheté
 * @param roommateId identifiant du colocataire acheteur
 * @param date       date ISO-8601 (ex. {@code 2026-09-28T10:04:19.909Z} ; les anciennes données contiennent aussi {@code 2026-09-23})
 */
public record Receipt(
        @NotBlank String productId,
        @NotNull Integer roommateId,
        @NotNull @PositiveOrZero BigDecimal price,
        String date) {

    public Receipt withDate(String newDate) {
        return new Receipt(productId, roommateId, price, newDate);
    }
}
