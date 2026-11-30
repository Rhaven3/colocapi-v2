package fr.coloc.api.features.product;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import fr.coloc.api.features.product.models.CreateProductRequest;
import fr.coloc.api.features.product.models.Product;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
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
}
