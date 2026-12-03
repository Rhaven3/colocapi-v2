package fr.coloc.api.config;

import static org.assertj.core.api.Assertions.assertThat;

import fr.coloc.api.common.security.AdminOnly;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.junit.jupiter.api.Test;
import org.springframework.web.method.HandlerMethod;

class AdminOnlyOpenApiTest {

    private final OpenApiConfig config = new OpenApiConfig();

    static class Probe {

        String colocRoute() {
            return "coloc";
        }

        @AdminOnly
        String adminRoute() {
            return "admin";
        }
    }

    private Operation customize(String methodName) throws NoSuchMethodException {
        HandlerMethod handler = new HandlerMethod(new Probe(), Probe.class.getDeclaredMethod(methodName));
        return config.securedRoutes().customize(new Operation().responses(new ApiResponses()), handler);
    }

    @Test
    void declaresTheAdminHttpBasicScheme() {
        OpenAPI openApi = config.colocOpenApi("test");

        assertThat(openApi.getComponents().getSecuritySchemes().get("admin"))
                .extracting(SecurityScheme::getType, SecurityScheme::getScheme)
                .containsExactly(SecurityScheme.Type.HTTP, "basic");
    }

    @Test
    void adminRouteRequiresTheAdminSchemeAndDocuments401() throws Exception {
        Operation operation = customize("adminRoute");

        assertThat(operation.getSecurity()).containsExactly(new SecurityRequirement().addList("admin"));
        assertThat(operation.getResponses()).containsKey("401");
    }

    @Test
    void colocRouteKeepsTheGlobalSchemeAndDocuments401() throws Exception {
        Operation operation = customize("colocRoute");

        assertThat(operation.getSecurity()).isNull();
        assertThat(operation.getResponses()).containsKey("401");
    }
}
