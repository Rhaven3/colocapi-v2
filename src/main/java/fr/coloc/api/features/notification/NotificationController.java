package fr.coloc.api.features.notification;

import fr.coloc.api.features.notification.models.VapidPublicKey;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Notifications", description = "Notifications Web Push envoyées aux appareils des colocataires")
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @Operation(
            summary = "Clé publique VAPID du serveur",
            description = "À passer à pushManager.subscribe (applicationServerKey) pour abonner l'appareil.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "503", description = "Notifications non configurées sur ce serveur")
    @GetMapping("/vapid-public-key")
    public VapidPublicKey vapidPublicKey() {
        return service.vapidPublicKey();
    }
}
