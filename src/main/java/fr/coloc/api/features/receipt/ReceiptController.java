package fr.coloc.api.features.receipt;

import static fr.coloc.api.common.web.MediaTypes.MERGE_PATCH_JSON;

import java.time.LocalDate;
import java.util.UUID;

import fr.coloc.api.common.security.AdminOnly;
import fr.coloc.api.common.web.PageResponse;
import fr.coloc.api.features.receipt.models.Receipt;
import fr.coloc.api.features.receipt.models.UpdateReceiptRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Receipts", description = "Tickets d'achat (créés par l'achat d'un produit, corrigés par l'admin)")
@RestController
@RequestMapping("/api/receipts")
public class ReceiptController {

    private final ReceiptService service;

    public ReceiptController(ReceiptService service) {
        this.service = service;
    }

    @Operation(summary = "Liste paginée des tickets, du plus récent au plus ancien")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "400", description = "Paramètres invalides")
    @GetMapping
    public PageResponse<Receipt> search(
            @Parameter(description = "Filtre sur l'acheteur") @RequestParam(required = false) Integer roommateId,
            @Parameter(description = "Date de début incluse")
                    @RequestParam(required = false)
                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate from,
            @Parameter(description = "Date de fin incluse")
                    @RequestParam(required = false)
                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate to,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.search(roommateId, from, to, page, size);
    }

    @Operation(summary = "Détail d'un ticket")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "404", description = "Ticket introuvable")
    @GetMapping("/{receiptId}")
    public Receipt findById(@PathVariable UUID receiptId) {
        return service.findById(receiptId);
    }

    @Operation(
            summary = "Corrige un achat",
            description = "Corrige le prix ou l'acheteur ; l'acheteur est aussi corrigé sur le lot encore en stock.")
    @ApiResponse(responseCode = "200", description = "Ticket corrigé")
    @ApiResponse(responseCode = "400", description = "Corps invalide")
    @ApiResponse(responseCode = "404", description = "Ticket introuvable")
    @ApiResponse(responseCode = "422", description = "Colocataire inexistant")
    @AdminOnly
    @PatchMapping(
            path = "/{receiptId}",
            consumes = {MERGE_PATCH_JSON, MediaType.APPLICATION_JSON_VALUE})
    public Receipt update(@PathVariable UUID receiptId, @Valid @RequestBody UpdateReceiptRequest request) {
        return service.update(receiptId, request);
    }

    @Operation(
            summary = "Annule un achat",
            description = "Supprime le ticket, et le lot acheté s'il est encore en stock.")
    @ApiResponse(responseCode = "204", description = "Achat annulé")
    @ApiResponse(responseCode = "404", description = "Ticket introuvable")
    @AdminOnly
    @DeleteMapping("/{receiptId}")
    public ResponseEntity<Void> delete(@PathVariable UUID receiptId) {
        service.delete(receiptId);
        return ResponseEntity.noContent().build();
    }
}
