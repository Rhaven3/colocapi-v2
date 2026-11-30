package fr.coloc.api.product;

/**
 * Lot de produit en stock.
 *
 * @param id       identifiant (UUID ; les anciennes données de la v1 contiennent aussi des entiers)
 * @param category identifiant de la {@link ProductCategory}
 * @param buyer    identifiant du colocataire acheteur
 */
public record Product(String id, int quantity, int category, int buyer) {

    public Product withQuantity(int newQuantity) {
        return new Product(id, newQuantity, category, buyer);
    }
}
