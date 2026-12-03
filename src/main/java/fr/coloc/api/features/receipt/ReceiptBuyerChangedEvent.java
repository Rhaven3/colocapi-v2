package fr.coloc.api.features.receipt;

import java.util.UUID;

/**
 * Publié quand l'acheteur d'un ticket est corrigé, dans la même transaction : le lot acheté, s'il est encore en
 * stock, prend le même acheteur (la feature {@code product} dépend de {@code receipt}, pas l'inverse).
 *
 * @param productId  lot acheté (il peut avoir été entièrement consommé depuis)
 * @param roommateId nouvel acheteur
 */
public record ReceiptBuyerChangedEvent(UUID productId, int roommateId) {}
