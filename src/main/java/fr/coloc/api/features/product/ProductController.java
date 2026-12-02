package fr.coloc.api.features.product;

import static fr.coloc.api.common.web.MediaTypes.MERGE_PATCH_JSON;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import fr.coloc.api.common.security.AdminOnly;
import fr.coloc.api.features.product.models.CreateProductRequest;
import fr.coloc.api.features.product.models.Product;
import fr.coloc.api.features.product.models.UpdateProductRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@Tag(name = "Products", description = "Lots de produits en stock, créés à chaque achat")
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService service;

    public ProductController(ProductService service) {
        this.service = service;
    }

    @Operation(summary = "Liste des lots en stock")
    @GetMapping
    public List<Product> findAll(
            @Parameter(description = "Filtre sur une catégorie") @RequestParam(required = false) Integer categoryId) {
        return service.findAll(categoryId);
    }

    @Operation(summary = "Détail d'un lot")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "404", description = "Lot introuvable")
    @GetMapping("/{productId}")
    public Product findById(@PathVariable UUID productId) {
        return service.findById(productId);
    }

    @Operation(summary = "Enregistre un achat (crée un lot et le ticket associé)")
    @ApiResponse(
            responseCode = "201",
            description = "Lot créé",
            headers = @Header(name = "Location", description = "URL du lot créé"))
    @ApiResponse(responseCode = "400", description = "Corps invalide")
    @ApiResponse(responseCode = "422", description = "Catégorie ou colocataire inexistant")
    @PostMapping
    public ResponseEntity<Product> create(@Valid @RequestBody CreateProductRequest request) {
        Product product = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}")
                .buildAndExpand(product.id())
                .toUri();
        return ResponseEntity.created(location).body(product);
    }

    @Operation(summary = "Corrige le stock d'un lot", description = """
                    Corrige la catégorie ou la quantité restante d'un lot. Le ticket de l'achat ne change pas : \
                    l'acheteur et le prix se corrigent avec `PATCH /api/receipts/{receiptId}`.""")
    @ApiResponse(responseCode = "200", description = "Lot corrigé")
    @ApiResponse(responseCode = "400", description = "Corps invalide")
    @ApiResponse(responseCode = "404", description = "Lot introuvable")
    @ApiResponse(responseCode = "422", description = "Catégorie inexistante")
    @AdminOnly
    @PatchMapping(
            path = "/{productId}",
            consumes = {MERGE_PATCH_JSON, MediaType.APPLICATION_JSON_VALUE})
    public Product update(@PathVariable UUID productId, @Valid @RequestBody UpdateProductRequest request) {
        return service.update(productId, request);
    }

    @Operation(
            summary = "Retire un lot du stock",
            description = "Le ticket de l'achat est conservé ; pour annuler l'achat entier, supprimer le ticket.")
    @ApiResponse(responseCode = "204", description = "Lot retiré")
    @ApiResponse(responseCode = "404", description = "Lot introuvable")
    @AdminOnly
    @DeleteMapping("/{productId}")
    public ResponseEntity<Void> delete(@PathVariable UUID productId) {
        service.delete(productId);
        return ResponseEntity.noContent().build();
    }
}
