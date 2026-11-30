package fr.coloc.api.product;

/**
 * Catégorie de produit ménager, telle que stockée.
 * L'API expose {@link ProductCategoryResponse}, enrichie du stock calculé.
 */
public record ProductCategory(int id, String name, String unit, int threshold) {

    public boolean isLowStock(int stock) {
        return stock < threshold;
    }
}
