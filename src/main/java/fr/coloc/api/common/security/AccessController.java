package fr.coloc.api.common.security;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Entrée des colocataires dans l'API : le code d'accès du lien d'invitation est échangé contre le cookie d'accès.
 * Placé dans {@code common.security} et non dans {@code features} : ce n'est pas une ressource métier. Répond
 * {@code 204} plutôt que {@code 201} : aucune ressource n'est créée côté serveur, le cookie est le seul résultat.
 */
@Tag(name = "Access", description = "Accès des colocataires à l'API (lien d'invitation)")
@RestController
@RequestMapping("/api/access")
public class AccessController {

    private final ColocAccess access;

    public AccessController(ColocAccess access) {
        this.access = access;
    }

    @Operation(summary = "Échange le code d'accès de la coloc contre le cookie d'accès")
    @ApiResponse(
            responseCode = "204",
            description = "Code correct : cookie d'accès remis",
            headers =
                    @Header(
                            name = "Set-Cookie",
                            description = "Cookie coloc_access (HttpOnly, Secure, SameSite=Strict)"))
    @ApiResponse(responseCode = "400", description = "Corps invalide")
    @ApiResponse(responseCode = "401", description = "Code d'accès incorrect")
    @SecurityRequirements
    @PostMapping
    public ResponseEntity<Void> create(@Valid @RequestBody CreateAccessRequest request) {
        if (!access.isValidCode(request.code())) {
            throw new InvalidAccessCodeException();
        }
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, access.cookie().toString())
                .build();
    }
}
