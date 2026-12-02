package fr.coloc.api.features.product;

import static fr.coloc.api.common.web.MediaTypes.MERGE_PATCH_JSON;

import java.net.URI;
import java.util.List;

import fr.coloc.api.common.security.AdminOnly;
import fr.coloc.api.features.product.models.Consumption;
import fr.coloc.api.features.product.models.CreateConsumptionRequest;
import fr.coloc.api.features.product.models.CreateProductCategoryRequest;
import fr.coloc.api.features.product.models.ProductCategory;
import fr.coloc.api.features.product.models.UpdateProductCategoryRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@Tag(name = "Product categories", description = "Catégories de produits ménagers, stock calculé et consommation")
@RestController
@RequestMapping("/api/product-categories")
public class ProductCategoryController {

    private final ProductCategoryService service;

    public ProductCategoryController(ProductCategoryService service) {
        this.service = service;
    }

    @Operation(summary = "Liste des catégories, avec leur stock calculé")
    @GetMapping
    public List<ProductCategory> findAll() {
        return service.findAll();
    }

    @Operation(summary = "Détail d'une catégorie")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "404", description = "Catégorie introuvable")
    @GetMapping("/{categoryId}")
    public ProductCategory findById(@PathVariable int categoryId) {
        return service.findById(categoryId);
    }

    @Operation(summary = "Déclare une consommation de stock", description = """
                    Retire `quantity` unités du stock de la catégorie en vidant les lots du plus ancien au plus récent. \
                    Les lots épuisés sont supprimés. Si `quantity` dépasse le stock disponible, la requête est refusée \
                    (`422`, avec `requested` et `available`) et rien n'est modifié.""")
    @ApiResponse(responseCode = "201", description = "Consommation enregistrée")
    @ApiResponse(responseCode = "400", description = "Corps invalide")
    @ApiResponse(responseCode = "404", description = "Catégorie introuvable")
    @ApiResponse(responseCode = "422", description = "Stock insuffisant")
    @PostMapping("/{categoryId}/consumptions")
    @ResponseStatus(HttpStatus.CREATED)
    public Consumption consume(@PathVariable int categoryId, @Valid @RequestBody CreateConsumptionRequest request) {
        return service.consume(categoryId, request.quantity());
    }

    @Operation(summary = "Ajoute une catégorie", description = "La catégorie est créée sans stock.")
    @ApiResponse(
            responseCode = "201",
            description = "Catégorie créée",
            headers = @Header(name = "Location", description = "URL de la catégorie créée"))
    @ApiResponse(responseCode = "400", description = "Corps invalide")
    @AdminOnly
    @PostMapping
    public ResponseEntity<ProductCategory> create(@Valid @RequestBody CreateProductCategoryRequest request) {
        ProductCategory category = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}")
                .buildAndExpand(category.id())
                .toUri();
        return ResponseEntity.created(location).body(category);
    }

    @Operation(summary = "Modifie une catégorie", description = "`lowStock` est recalculé avec le nouveau seuil.")
    @ApiResponse(responseCode = "200", description = "Catégorie modifiée")
    @ApiResponse(responseCode = "400", description = "Corps invalide")
    @ApiResponse(responseCode = "404", description = "Catégorie introuvable")
    @AdminOnly
    @PatchMapping(
            path = "/{categoryId}",
            consumes = {MERGE_PATCH_JSON, MediaType.APPLICATION_JSON_VALUE})
    public ProductCategory update(
            @PathVariable int categoryId, @Valid @RequestBody UpdateProductCategoryRequest request) {
        return service.update(categoryId, request);
    }

    @Operation(
            summary = "Supprime une catégorie",
            description = "Seule une catégorie sans stock peut être supprimée ; ses anciens tickets sont conservés.")
    @ApiResponse(responseCode = "204", description = "Catégorie supprimée")
    @ApiResponse(responseCode = "404", description = "Catégorie introuvable")
    @ApiResponse(responseCode = "422", description = "Catégorie avec du stock")
    @AdminOnly
    @DeleteMapping("/{categoryId}")
    public ResponseEntity<Void> delete(@PathVariable int categoryId) {
        service.delete(categoryId);
        return ResponseEntity.noContent().build();
    }
}
