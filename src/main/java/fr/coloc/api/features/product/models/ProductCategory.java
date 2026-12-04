package fr.coloc.api.features.product.models;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Catégorie de produit ménager, avec son stock calculé")
public record ProductCategory(
        @Schema(example = "1") int id,
        @Schema(example = "Papier toilette") String name,
        @Schema(example = "rouleaux") String unit,

        @Schema(description = "Seuil en dessous duquel le stock est bas", example = "10")
        int threshold,

        @Schema(description = "Somme des quantités des lots de la catégorie", example = "51")
        long stock,

        @Schema(description = "`true` si `stock` < `threshold`")
        boolean lowStock,

        @Schema(
                description = "Somme des prix d'achat des lots en stock, en centimes ; un lot entamé compte pour"
                        + " son prix complet",
                example = "750")
        long stockValueCents) {

    public static ProductCategory from(ProductCategoryEntity category, long stock, long stockValueCents) {
        return new ProductCategory(
                category.getId(),
                category.getName(),
                category.getUnit(),
                category.getThreshold(),
                stock,
                category.isLowStock(stock),
                stockValueCents);
    }
}
