package fr.coloc.api.features.notification.models;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Clé publique VAPID du serveur, à passer à pushManager.subscribe (applicationServerKey)")
public record VapidPublicKey(
        @Schema(
                description = "Point P-256 non compressé, en base64url",
                example = "BK7fmCfoxavYdessYuphtneMKMJBkFJVoLOah3Tr5ZrEkwTR9TjGGlOa_x8rpYMhS-fhogQ4XR_TR-8IXL2Y57A")
        String publicKey) {}
