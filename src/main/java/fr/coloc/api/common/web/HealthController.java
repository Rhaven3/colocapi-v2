package fr.coloc.api.common.web;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Sonde de vie compatible avec la v1 (utilisée par le HEALTHCHECK Docker et le compose du frontend).
 * Un health check plus complet est disponible sur {@code /actuator/health}.
 */
@RestController
public class HealthController {

    @GetMapping(path = "/healthz", produces = MediaType.TEXT_PLAIN_VALUE)
    public String healthz() {
        return "ok";
    }
}
