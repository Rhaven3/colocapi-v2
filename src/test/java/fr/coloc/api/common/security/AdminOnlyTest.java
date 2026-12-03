package fr.coloc.api.common.security;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import fr.coloc.api.config.ColocProperties;
import fr.coloc.api.config.SecurityConfig;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Accès aux routes {@link AdminOnly} et aux autres routes de l'API, via un controller de test. */
class AdminOnlyTest {

    static final String ACCESS_CODE = "code-d-acces-de-test";

    /**
     * {@code @TestComponent} : exclu du scan des contextes complets ({@code @SpringBootTest}), sinon ses routes
     * apparaîtraient dans l'API testée et dans la spec OpenAPI exportée. La classe englobante n'a de {@code @Test}
     * que dans ses {@code @Nested} : Spring Boot ne la reconnaît pas comme classe de test et ne l'exclut pas seul.
     */
    @TestComponent
    @RestController
    static class ProbeController {

        @GetMapping("/api/probe")
        String colocRoute() {
            return "coloc";
        }

        @AdminOnly
        @DeleteMapping("/api/probe")
        String adminRoute() {
            return "admin";
        }
    }

    @Nested
    @WebMvcTest(controllers = ProbeController.class)
    @Import({SecurityConfig.class, ProbeController.class})
    @EnableConfigurationProperties(ColocProperties.class)
    @TestPropertySource(properties = {"coloc.admin-password=mot-de-passe-de-test", "coloc.access-code=" + ACCESS_CODE})
    class WithAdminPassword {

        @Autowired
        MockMvc mvc;

        @Test
        void colocRouteNeedsOnlyTheAccessCookie() throws Exception {
            mvc.perform(get("/api/probe").cookie(ColocAccessCookies.forCode(ACCESS_CODE)))
                    .andExpect(status().isOk())
                    .andExpect(content().string("coloc"));
        }

        @Test
        void adminRouteWithOnlyTheAccessCookieIsRejectedWithBasicChallenge() throws Exception {
            mvc.perform(delete("/api/probe").cookie(ColocAccessCookies.forCode(ACCESS_CODE)))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().string("WWW-Authenticate", "Basic realm=\"coloc\""))
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.type").value("urn:coloc:problem:unauthorized"))
                    .andExpect(jsonPath("$.status").value(401))
                    .andExpect(jsonPath("$.title").value("Authentification requise"))
                    .andExpect(jsonPath("$.detail").value("Cette opération est réservée à l'administrateur"));
        }

        @Test
        void adminRouteWithoutAnyCredentialsIsRejected() throws Exception {
            mvc.perform(delete("/api/probe"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.type").value("urn:coloc:problem:unauthorized"));
        }

        @Test
        void adminRouteWithWrongPasswordIsRejected() throws Exception {
            mvc.perform(delete("/api/probe").with(httpBasic("admin", "mauvais")))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.type").value("urn:coloc:problem:unauthorized"));
        }

        @Test
        void adminRouteWithAdminCredentialsIsAllowed() throws Exception {
            mvc.perform(delete("/api/probe").with(httpBasic("admin", "mot-de-passe-de-test")))
                    .andExpect(status().isOk())
                    .andExpect(content().string("admin"));
        }
    }

    @Nested
    @WebMvcTest(controllers = ProbeController.class)
    @Import({SecurityConfig.class, ProbeController.class})
    @EnableConfigurationProperties(ColocProperties.class)
    @TestPropertySource(properties = "coloc.access-code=" + ACCESS_CODE)
    class WithoutAdminPassword {

        @Autowired
        MockMvc mvc;

        @Test
        void colocRouteStillWorks() throws Exception {
            mvc.perform(get("/api/probe").cookie(ColocAccessCookies.forCode(ACCESS_CODE)))
                    .andExpect(status().isOk());
        }

        @Test
        void adminRouteIsClosedToEveryone() throws Exception {
            mvc.perform(delete("/api/probe").with(httpBasic("admin", ""))).andExpect(status().isUnauthorized());
            mvc.perform(delete("/api/probe")).andExpect(status().isUnauthorized());
        }
    }
}
