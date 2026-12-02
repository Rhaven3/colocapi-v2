package fr.coloc.api.features.product;

import fr.coloc.api.common.error.ApiException;
import org.springframework.http.HttpStatus;

/** Suppression d'une catégorie qui a encore du stock (422) : il faut d'abord le consommer. */
public class CategoryNotEmptyException extends ApiException {

    public CategoryNotEmptyException(int categoryId, long stock) {
        super(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "category-not-empty",
                "Catégorie non vide",
                "La catégorie n°" + categoryId + " a encore " + stock + " unité(s) en stock : elle ne peut pas être"
                        + " supprimée");
    }
}
