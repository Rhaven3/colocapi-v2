package fr.coloc.api.features.task;

import java.util.List;

import fr.coloc.api.features.task.models.Task;
import fr.coloc.api.features.task.models.UpdateTaskRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Tasks", description = "Tâches ménagères récurrentes")
@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    static final String MERGE_PATCH_JSON = "application/merge-patch+json";

    private final TaskService service;

    public TaskController(TaskService service) {
        this.service = service;
    }

    @Operation(summary = "Liste des tâches")
    @GetMapping
    public List<Task> findAll() {
        return service.findAll();
    }

    @Operation(summary = "Détail d'une tâche")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "404", description = "Tâche introuvable")
    @GetMapping("/{taskId}")
    public Task findById(@PathVariable int taskId) {
        return service.findById(taskId);
    }

    @Operation(
            summary = "Modifie l'état ou l'assignation d'une tâche",
            description = """
                    JSON Merge Patch (RFC 7396) : seuls les champs envoyés sont modifiés. \
                    Idempotent : envoyer deux fois `{"done": true}` donne le même résultat.""")
    @ApiResponse(responseCode = "200", description = "Tâche modifiée")
    @ApiResponse(responseCode = "400", description = "Corps invalide")
    @ApiResponse(responseCode = "404", description = "Tâche introuvable")
    @ApiResponse(responseCode = "422", description = "Colocataire inexistant")
    @PatchMapping(path = "/{taskId}", consumes = {MERGE_PATCH_JSON, MediaType.APPLICATION_JSON_VALUE})
    public Task update(@PathVariable int taskId, @Valid @RequestBody UpdateTaskRequest request) {
        return service.update(taskId, request);
    }

    @Operation(
            summary = "Passe une tâche faite au colocataire suivant",
            description = """
                    Remet la tâche à « non faite » et l'assigne au colocataire suivant dans l'ordre de rotation \
                    (1 → 2 → 3 → 1), comme la réinitialisation planifiée mais sans l'attendre. \
                    Pour choisir un colocataire précis, utiliser `PATCH /api/tasks/{taskId}` avec `assigneeId`.""")
    @ApiResponse(responseCode = "200", description = "Tâche réinitialisée et réassignée")
    @ApiResponse(responseCode = "404", description = "Tâche introuvable")
    @ApiResponse(responseCode = "422", description = "Tâche non faite")
    @PostMapping("/{taskId}/rotation")
    public Task rotate(@PathVariable int taskId) {
        return service.rotate(taskId);
    }
}
