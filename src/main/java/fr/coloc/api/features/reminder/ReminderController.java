package fr.coloc.api.features.reminder;

import static fr.coloc.api.common.web.MediaTypes.MERGE_PATCH_JSON;

import java.net.URI;
import java.util.List;

import fr.coloc.api.common.security.AdminOnly;
import fr.coloc.api.features.reminder.models.CreateReminderRequest;
import fr.coloc.api.features.reminder.models.Reminder;
import fr.coloc.api.features.reminder.models.UpdateReminderRequest;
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

@Tag(name = "Reminders", description = "Rappels de vie commune")
@RestController
@RequestMapping("/api/reminders")
public class ReminderController {

    private final ReminderService service;

    public ReminderController(ReminderService service) {
        this.service = service;
    }

    @Operation(summary = "Liste des rappels")
    @GetMapping
    public List<Reminder> findAll() {
        return service.findAll();
    }

    @Operation(summary = "Détail d'un rappel")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "404", description = "Rappel introuvable")
    @GetMapping("/{reminderId}")
    public Reminder findById(@PathVariable int reminderId) {
        return service.findById(reminderId);
    }

    @Operation(summary = "Ajoute un rappel")
    @ApiResponse(
            responseCode = "201",
            description = "Rappel créé",
            headers = @Header(name = "Location", description = "URL du rappel créé"))
    @ApiResponse(responseCode = "400", description = "Corps invalide")
    @AdminOnly
    @PostMapping
    public ResponseEntity<Reminder> create(@Valid @RequestBody CreateReminderRequest request) {
        Reminder reminder = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}")
                .buildAndExpand(reminder.id())
                .toUri();
        return ResponseEntity.created(location).body(reminder);
    }

    @Operation(summary = "Modifie un rappel")
    @ApiResponse(responseCode = "200", description = "Rappel modifié")
    @ApiResponse(responseCode = "400", description = "Corps invalide")
    @ApiResponse(responseCode = "404", description = "Rappel introuvable")
    @AdminOnly
    @PatchMapping(
            path = "/{reminderId}",
            consumes = {MERGE_PATCH_JSON, MediaType.APPLICATION_JSON_VALUE})
    public Reminder update(@PathVariable int reminderId, @Valid @RequestBody UpdateReminderRequest request) {
        return service.update(reminderId, request);
    }

    @Operation(summary = "Supprime un rappel")
    @ApiResponse(responseCode = "204", description = "Rappel supprimé")
    @ApiResponse(responseCode = "404", description = "Rappel introuvable")
    @AdminOnly
    @DeleteMapping("/{reminderId}")
    public ResponseEntity<Void> delete(@PathVariable int reminderId) {
        service.delete(reminderId);
        return ResponseEntity.noContent().build();
    }
}
