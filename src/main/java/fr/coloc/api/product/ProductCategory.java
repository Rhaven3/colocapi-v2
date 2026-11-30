package fr.coloc.api.product;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Catégorie de produit ménager.
 *
 * @param unite     unité de mesure (rouleaux, sacs…)
 * @param threshold seuil d'alerte ; exposé sous le nom {@code treshold} pour rester compatible avec la v1
 */
public record ProductCategory(
        int id,
        String name,
        String unite,
        @JsonProperty("treshold") int threshold) {
}
