package fr.coloc.api.product;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "ProductCategory", description = "Catégorie de produit ménager, avec son stock calculé")
public record ProductCategoryResponse(
        @Schema(example = "1") int id,
        @Schema(example = "Papier toilette") String name,
        @Schema(example = "rouleaux") String unit,
        @Schema(description = "Seuil en dessous duquel le stock est bas", example = "10") int threshold,
        @Schema(description = "Somme des quantités des lots de la catégorie", example = "51") long stock,
        @Schema(description = "`true` si `stock` < `threshold`") boolean lowStock) {

    static ProductCategoryResponse of(ProductCategoryEntity category, long stock) {
        return new ProductCategoryResponse(category.getId(), category.getName(), category.getUnit(),
                category.getThreshold(), stock, category.isLowStock(stock));
    }
}
