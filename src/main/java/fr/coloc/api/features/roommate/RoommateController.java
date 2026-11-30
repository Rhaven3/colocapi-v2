package fr.coloc.api.features.roommate;

import java.util.List;

import fr.coloc.api.features.roommate.models.Roommate;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
}
