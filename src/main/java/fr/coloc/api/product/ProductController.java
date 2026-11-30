package fr.coloc.api.product;

import java.util.List;

import fr.coloc.api.product.dto.ConsumeProductRequest;
import fr.coloc.api.product.dto.CreateProductRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService service;

    public ProductController(ProductService service) {
        this.service = service;
    }

    @GetMapping
    public List<Product> findAll() {
        return service.findAll();
    }

    /** Crée un lot de produit (+ ticket d'achat) et renvoie la liste complète. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public List<Product> create(@Valid @RequestBody CreateProductRequest request) {
        return service.create(request);
    }

    /**
     * Consomme une quantité d'une catégorie de produit.
     * Comme en v1, l'identifiant du chemin est celui de la <b>catégorie</b>, pas du produit.
     */
    @PatchMapping("/{categoryId}")
    public List<Product> consume(@PathVariable int categoryId, @Valid @RequestBody ConsumeProductRequest request) {
        return service.consume(categoryId, request.soustraction());
    }
}
