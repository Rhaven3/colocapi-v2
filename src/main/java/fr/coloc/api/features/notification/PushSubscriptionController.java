package fr.coloc.api.features.notification;

import fr.coloc.api.features.notification.models.CreatePushSubscriptionRequest;
import fr.coloc.api.features.notification.models.NotificationSubscription;
import fr.coloc.api.features.notification.models.TestPushSubscriptionRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(
        name = "Push subscriptions",
        description = "Abonnements des appareils aux notifications Web Push. Sans compte : le colocataire est celui"
                + " choisi sur l'appareil, sans vérification (tout détenteur du lien d'invitation peut s'abonner"
                + " au nom de n'importe quel colocataire).")
@RestController
@RequestMapping("/api/push-subscriptions")
public class PushSubscriptionController {

    private final PushSubscriptionService service;
    private final NotificationService notificationService;

    public PushSubscriptionController(PushSubscriptionService service, NotificationService notificationService) {
        this.service = service;
        this.notificationService = notificationService;
    }

    // pas d'en-tête Location (exception aux conventions) : un abonnement n'a pas de route GET, l'appareil ne
    // connaît que son endpoint
    @Operation(
            summary = "Abonne un appareil aux notifications d'un colocataire",
            description = "Un endpoint n'a qu'un abonnement : s'abonner de nouveau met à jour le colocataire et les"
                    + " clés.")
    @ApiResponse(responseCode = "200", description = "Endpoint déjà abonné : abonnement mis à jour")
    @ApiResponse(responseCode = "201", description = "Abonnement créé")
    @ApiResponse(responseCode = "400", description = "Corps invalide (endpoint hors des services de push connus, clés)")
    @ApiResponse(responseCode = "422", description = "Colocataire inconnu")
    @PostMapping
    public ResponseEntity<NotificationSubscription> subscribe(
            @Valid @RequestBody CreatePushSubscriptionRequest request) {
        PushSubscriptionService.Subscribed subscribed = service.subscribe(request);
        return ResponseEntity.status(subscribed.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(subscribed.subscription());
    }

    @Operation(summary = "Désabonne un appareil", description = "Sans effet si l'appareil n'était pas abonné.")
    @ApiResponse(responseCode = "204", description = "Appareil désabonné")
    @DeleteMapping
    public ResponseEntity<Void> unsubscribe(
            @Parameter(description = "Endpoint de l'abonnement du navigateur") @RequestParam String endpoint) {
        service.unsubscribe(endpoint);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Envoie une notification de test à un appareil",
            description = "Envoyée tout de suite, même pendant la plage calme, en arrière-plan : la réponse ne dit"
                    + " pas si l'appareil l'a reçue.")
    @ApiResponse(responseCode = "202", description = "Notification de test en cours d'envoi")
    @ApiResponse(responseCode = "400", description = "Corps invalide")
    @ApiResponse(responseCode = "404", description = "Appareil non abonné")
    @ApiResponse(responseCode = "503", description = "Notifications non configurées sur ce serveur")
    @PostMapping("/test")
    public ResponseEntity<Void> sendTest(@Valid @RequestBody TestPushSubscriptionRequest request) {
        notificationService.sendTest(request.endpoint());
        return ResponseEntity.accepted().build();
    }
}
