package fr.coloc.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import fr.coloc.api.common.security.ColocAccessCookies;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;

/**
 * Toutes les requêtes MockMvc portent le cookie d'accès des colocataires, comme celles du frontend une fois le lien
 * d'invitation ouvert. À utiliser avec la propriété {@code coloc.access-code=}{@value #ACCESS_CODE}.
 * Un test peut se présenter sans accès valide en envoyant un autre cookie du même nom.
 */
@TestConfiguration(proxyBeanMethods = false)
public class ColocAccessTestConfiguration {

    public static final String ACCESS_CODE = "code-d-acces-de-test";

    @Bean
    MockMvcBuilderCustomizer colocAccessCookie() {
        return builder -> builder.defaultRequest(get("/").cookie(ColocAccessCookies.forCode(ACCESS_CODE)));
    }
}
