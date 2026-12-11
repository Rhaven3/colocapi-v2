package fr.coloc.api.features.product;

/**
 * Publié dans la transaction qui supprime une catégorie. Traité après le commit : la notification « stock bas » de la
 * catégorie encore retenue par la plage calme n'a plus lieu d'être.
 */
public record ProductCategoryDeletedEvent(int categoryId) {}
