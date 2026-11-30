package fr.coloc.api.features.product;

import fr.coloc.api.common.error.ApiException;
import org.springframework.http.HttpStatus;

/** Consommation supérieure au stock disponible (422) ; la réponse indique {@code requested} et {@code available}. */
public class InsufficientStockException extends ApiException {

    public InsufficientStockException(int requested, long available) {
        super(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "insufficient-stock",
                "Stock insuffisant",
                requested + " demandés, " + available + " disponibles");
        getBody().setProperty("requested", requested);
        getBody().setProperty("available", available);
    }
}
