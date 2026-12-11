package fr.coloc.api.features.product;

/**
 * Publié dans la transaction qui fait basculer l'état « stock bas » d'une catégorie : son stock passe sous son seuil,
 * ou repasse au-dessus (consommation, achat, correction ou suppression d'un lot, annulation d'un achat, changement
 * de seuil). Rien tant que l'état ne change pas.
 * <p>
 * Comme {@link fr.coloc.api.features.task.TasksAssignedEvent}, il est traité après le commit (notifications) : il ne
 * part pas si la transaction est annulée.
 *
 * @param stock    stock de la catégorie après la modification
 * @param lowStock vrai si la catégorie vient de passer sous son seuil, faux si elle vient de repasser au-dessus
 */
public record LowStockChangedEvent(int categoryId, String categoryName, String unit, long stock, boolean lowStock) {}
