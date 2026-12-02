package fr.coloc.api.features.roommate;

import static fr.coloc.api.common.web.MediaTypes.MERGE_PATCH_JSON;

import java.net.URI;
import java.util.List;

import fr.coloc.api.common.security.AdminOnly;
import fr.coloc.api.features.roommate.models.CreateRoommateRequest;
import fr.coloc.api.features.roommate.models.Roommate;
import fr.coloc.api.features.roommate.models.UpdateRoommateRequest;
import io.swagger.v3.oas.annotations.Operation;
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
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@Tag(name = "Roommates", description = "Colocataires")
@RestController
@RequestMapping("/api/roommates")
public class RoommateController {

    private final RoommateService service;

    public RoommateController(RoommateService service) {
        this.service = service;
    }

    @Operation(summary = "Liste des colocataires")
    @GetMapping
    public List<Roommate> findAll() {
        return service.findAll();
    }

    @Operation(summary = "Détail d'un colocataire")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "404", description = "Colocataire introuvable")
    @GetMapping("/{roommateId}")
    public Roommate findById(@PathVariable int roommateId) {
        return service.findById(roommateId);
    }

    @Operation(
            summary = "Ajoute un colocataire",
            description = "Son identifiant suit le plus grand existant : il passe en fin de rotation des tâches.")
    @ApiResponse(
            responseCode = "201",
            description = "Colocataire créé",
            headers = @Header(name = "Location", description = "URL du colocataire créé"))
    @ApiResponse(responseCode = "400", description = "Corps invalide")
    @AdminOnly
    @PostMapping
    public ResponseEntity<Roommate> create(@Valid @RequestBody CreateRoommateRequest request) {
        Roommate roommate = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}")
                .buildAndExpand(roommate.id())
                .toUri();
        return ResponseEntity.created(location).body(roommate);
    }

    @Operation(summary = "Modifie un colocataire")
    @ApiResponse(responseCode = "200", description = "Colocataire modifié")
    @ApiResponse(responseCode = "400", description = "Corps invalide")
    @ApiResponse(responseCode = "404", description = "Colocataire introuvable")
    @AdminOnly
    @PatchMapping(
            path = "/{roommateId}",
            consumes = {MERGE_PATCH_JSON, MediaType.APPLICATION_JSON_VALUE})
    public Roommate update(@PathVariable int roommateId, @Valid @RequestBody UpdateRoommateRequest request) {
        return service.update(roommateId, request);
    }

    @Operation(summary = "Supprime définitivement un colocataire")
    @ApiResponse(responseCode = "204", description = "Colocataire supprimé")
    @ApiResponse(responseCode = "404", description = "Colocataire introuvable")
    @AdminOnly
    @DeleteMapping("/{roommateId}")
    public ResponseEntity<Void> delete(@PathVariable int roommateId) {
        service.delete(roommateId);
        return ResponseEntity.noContent().build();
    }
}
