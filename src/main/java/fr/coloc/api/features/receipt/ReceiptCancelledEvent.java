package fr.coloc.api.features.receipt;

import java.util.UUID;

/**
 * Publié juste avant la suppression d'un ticket (achat annulé), dans la même transaction : le lot acheté, s'il est
 * encore en stock, est supprimé avant le ticket qu'il référence.
 *
 * @param productId lot acheté (il peut avoir été entièrement consommé depuis)
 */
public record ReceiptCancelledEvent(UUID productId) {}
