package fr.coloc.api.roommate;

/**
 * Colocataire.
 *
 * @param color nom du token de couleur Tailwind côté frontend
 */
public record Roommate(int id, String name, String initial, String color) {
}
