package fr.coloc.api.common.security;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import tools.jackson.databind.json.JsonMapper;

/**
 * Réponse {@code 401} en Problem Details ({@code urn:coloc:problem:unauthorized}), comme les autres erreurs de
 * l'API : cookie d'accès des colocataires absent, ou identifiants administrateur absents ou incorrects sur une route
 * {@link AdminOnly}.
 */
public class ProblemAuthenticationEntryPoint implements AuthenticationEntryPoint {

    static final String REALM = "coloc";

    private final JsonMapper jsonMapper;
    private final String detail;
    private final boolean basicChallenge;

    private ProblemAuthenticationEntryPoint(JsonMapper jsonMapper, String detail, boolean basicChallenge) {
        this.jsonMapper = jsonMapper;
        this.detail = detail;
        this.basicChallenge = basicChallenge;
    }

    /**
     * Requête sans cookie d'accès valide. Pas de défi {@code WWW-Authenticate: Basic} : le navigateur afficherait sa
     * fenêtre de connexion aux colocataires, qui n'ont pas de compte.
     */
    public static ProblemAuthenticationEntryPoint colocAccess(JsonMapper jsonMapper) {
        return new ProblemAuthenticationEntryPoint(
                jsonMapper, "Accès réservé aux colocataires : ouvrez le lien d'invitation de la coloc", false);
    }

    /** Route {@link AdminOnly} sans identifiants administrateur valides : défi HTTP Basic. */
    public static ProblemAuthenticationEntryPoint admin(JsonMapper jsonMapper) {
        return new ProblemAuthenticationEntryPoint(jsonMapper, "Cette opération est réservée à l'administrateur", true);
    }

    @Override
    public void commence(
            HttpServletRequest request, HttpServletResponse response, AuthenticationException authException)
            throws IOException {
        Map<String, Object> problem = new LinkedHashMap<>();
        problem.put("type", "urn:coloc:problem:unauthorized");
        problem.put("title", "Authentification requise");
        problem.put("status", HttpStatus.UNAUTHORIZED.value());
        problem.put("detail", detail);
        problem.put("instance", request.getRequestURI());

        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        if (basicChallenge) {
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"" + REALM + "\"");
        }
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        jsonMapper.writeValue(response.getOutputStream(), problem);
    }
}
