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
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Accès aux routes {@link AdminOnly} et aux routes publiques, via un controller de test. */
class AdminOnlyTest {

    @RestController
    static class ProbeController {

        @GetMapping("/api/probe")
        String publicRoute() {
            return "public";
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
    @TestPropertySource(properties = "coloc.admin-password=mot-de-passe-de-test")
    class WithAdminPassword {

        @Autowired
        MockMvc mvc;

        @Test
        void publicRouteNeedsNoCredentials() throws Exception {
            mvc.perform(get("/api/probe"))
                    .andExpect(status().isOk())
                    .andExpect(content().string("public"));
        }

        @Test
        void adminRouteWithoutCredentialsIsRejectedAsProblemDetails() throws Exception {
            mvc.perform(delete("/api/probe"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().string("WWW-Authenticate", "Basic realm=\"coloc\""))
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.type").value("urn:coloc:problem:unauthorized"))
                    .andExpect(jsonPath("$.status").value(401))
                    .andExpect(jsonPath("$.title").value("Authentification requise"));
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
    class WithoutAdminPassword {

        @Autowired
        MockMvc mvc;

        @Test
        void publicRouteStillWorks() throws Exception {
            mvc.perform(get("/api/probe")).andExpect(status().isOk());
        }

        @Test
        void adminRouteIsClosedToEveryone() throws Exception {
            mvc.perform(delete("/api/probe").with(httpBasic("admin", ""))).andExpect(status().isUnauthorized());
            mvc.perform(delete("/api/probe")).andExpect(status().isUnauthorized());
        }
    }
}
