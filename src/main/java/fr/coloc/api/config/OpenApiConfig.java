package fr.coloc.api.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import fr.coloc.api.common.security.AdminOnly;
import fr.coloc.api.common.security.ColocAccess;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;

/**
 * Documentation OpenAPI générée par springdoc.
 * <ul>
 *     <li>spec : {@code /v3/api-docs}</li>
 *     <li>Swagger UI : {@code /swagger-ui.html}</li>
 * </ul>
 */
@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

    private static final String PROBLEM_SCHEMA = "Problem";
    private static final String PROBLEM_JSON = "application/problem+json";

    private static final String DESCRIPTION = """
            API de l'appli Coloc.

            Conventions :
            - identifiants : UUID pour les produits et tickets, entier pour les colocataires, catégories et tâches ;
            - dates : instant ISO-8601 en UTC ;
            - montants : entiers en centimes ;
            - les champs des réponses sont toujours présents ; un champ facultatif vaut `null` ;
            - création : `201 Created` + en-tête `Location` + ressource créée ;
            - erreurs : Problem Details (RFC 9457), `type` = `urn:coloc:problem:<code>`.

            Authentification :
            - colocataires : sans compte. Le code d'accès de la coloc (lien d'invitation) est échangé une fois contre
              le cookie `coloc_access` (`POST /api/access`), que le navigateur renvoie ensuite seul. Sans ce cookie,
              les routes `/api` répondent `401` (`urn:coloc:problem:unauthorized`) ;
            - routes d'administration (cadenas) : compte `admin` en HTTP Basic ; un colocataire sans ces identifiants
              reçoit `401` (`urn:coloc:problem:unauthorized`).
            """;

    private static final String ADMIN_SCHEME = "admin";
    private static final String COLOC_SCHEME = "coloc";

    @Bean
    OpenAPI colocOpenApi(@Value("${coloc.api-version:dev}") String version) {
        return new OpenAPI()
                .info(new Info()
                        .title("Coloc API")
                        .version(version)
                        .description(DESCRIPTION)
                        .license(new License().name("MIT").identifier("MIT")))
                .addSecurityItem(new SecurityRequirement().addList(COLOC_SCHEME))
                .components(new Components()
                        .addSecuritySchemes(
                                COLOC_SCHEME,
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.APIKEY)
                                        .in(SecurityScheme.In.COOKIE)
                                        .name(ColocAccess.COOKIE_NAME)
                                        .description("Cookie remis par `POST /api/access` en échange du code d'accès"))
                        .addSecuritySchemes(
                                ADMIN_SCHEME,
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("basic")
                                        .description("Compte `admin`, mot de passe `COLOC_ADMIN_PASSWORD`")));
    }

    /**
     * Sécurité de chaque route :
     * <ul>
     *     <li>routes {@link AdminOnly} : exigent le schéma {@code admin} (cadenas et bouton « Authorize » dans
     *     Swagger UI) et documentent la réponse {@code 401} ;</li>
     *     <li>autres routes : schéma global {@code coloc} (cookie d'accès) et réponse {@code 401}, sauf celles qui
     *     déclarent n'exiger aucune sécurité ({@code @SecurityRequirements()}, comme {@code POST /api/access}).</li>
     * </ul>
     */
    @Bean
    OperationCustomizer securedRoutes() {
        return (operation, handlerMethod) -> {
            if (AnnotatedElementUtils.hasAnnotation(handlerMethod.getMethod(), AdminOnly.class)
                    || AnnotatedElementUtils.hasAnnotation(handlerMethod.getBeanType(), AdminOnly.class)) {
                operation.addSecurityItem(new SecurityRequirement().addList(ADMIN_SCHEME));
                operation
                        .getResponses()
                        .addApiResponse(
                                "401", new ApiResponse().description("Réservé à l'administrateur (HTTP Basic)"));
            } else if (operation.getSecurity() == null) {
                operation
                        .getResponses()
                        .addApiResponse("401", new ApiResponse().description("Cookie d'accès absent ou invalide"));
            }
            return operation;
        };
    }

    /**
     * Applique les conventions de l'API à la spec générée :
     * <ul>
     *     <li>toutes les réponses d'erreur (4xx/5xx) sont documentées en Problem Details ;</li>
     *     <li>tous les champs des schémas de réponse sont {@code required} (ils sont toujours présents, éventuellement à
     *     {@code null}). Les schémas de requête ({@code Create*}, {@code Update*}) gardent les règles de validation.</li>
     * </ul>
     */
    @Bean
    OpenApiCustomizer colocConventions() {
        return openApi -> {
            openApi.getComponents().addSchemas(PROBLEM_SCHEMA, problemSchema());
            Content problemContent = new Content()
                    .addMediaType(
                            PROBLEM_JSON,
                            new MediaType().schema(new Schema<>().$ref("#/components/schemas/" + PROBLEM_SCHEMA)));

            openApi.getPaths()
                    .values()
                    .forEach(path -> path.readOperations()
                            .forEach(operation -> operation.getResponses().forEach((code, response) -> {
                                if (code.startsWith("4") || code.startsWith("5")) {
                                    response.setContent(problemContent);
                                }
                            })));

            openApi.getComponents().getSchemas().forEach((name, schema) -> {
                boolean requestSchema = name.startsWith("Create") || name.startsWith("Update");
                Map<String, Schema> properties = schema.getProperties();
                if (!requestSchema && !name.equals(PROBLEM_SCHEMA) && properties != null) {
                    schema.setRequired(new ArrayList<>(properties.keySet()));
                }
            });
        };
    }

    private static Schema<?> problemSchema() {
        Schema<?> fieldError = new ObjectSchema()
                .addProperty("field", new StringSchema())
                .addProperty("message", new StringSchema())
                .required(List.of("field", "message"));
        Schema<?> problem = new ObjectSchema()
                .description("Problem Details (RFC 9457)")
                .addProperty("type", new StringSchema().format("uri").example("urn:coloc:problem:not-found"))
                .addProperty("title", new StringSchema().example("Ressource introuvable"))
                .addProperty("status", new IntegerSchema().example(404))
                .addProperty("detail", new StringSchema().example("Tâche n°999 introuvable"))
                .addProperty("instance", new StringSchema().format("uri-reference"))
                .addProperty(
                        "errors",
                        new ArraySchema()
                                .items(fieldError)
                                .description("Erreurs de validation (uniquement pour `urn:coloc:problem:validation`)"))
                .addProperty(
                        "requested",
                        new IntegerSchema()
                                .description(
                                        "Quantité demandée (uniquement pour `urn:coloc:problem:insufficient-stock`)"))
                .addProperty(
                        "available",
                        new IntegerSchema()
                                .description(
                                        "Stock disponible (uniquement pour `urn:coloc:problem:insufficient-stock`)"))
                .required(List.of("type", "title", "status"));
        return problem;
    }
}
