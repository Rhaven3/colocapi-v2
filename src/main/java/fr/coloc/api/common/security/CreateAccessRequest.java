package fr.coloc.api.common.security;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(name = "CreateAccess", description = "Code d'accès de la coloc, tiré du lien d'invitation")
public record CreateAccessRequest(
        @Schema(example = "k3Jt9qLw2xVb7NcR", requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank
        String code) {}
