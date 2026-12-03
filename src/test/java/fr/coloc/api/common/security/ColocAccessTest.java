package fr.coloc.api.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Objects;

import fr.coloc.api.config.ColocProperties;
import fr.coloc.api.config.SecurityConfig;
import jakarta.servlet.http.Cookie;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Accès des colocataires à l'API : code d'accès partagé échangé contre un cookie, via un controller de test. */
class ColocAccessTest {

    static final String ACCESS_CODE = "code-d-acces-de-test";

    /**
     * {@code @TestComponent} : exclu du scan des contextes complets ({@code @SpringBootTest}), sinon ses routes
     * apparaîtraient dans l'API testée et dans la spec OpenAPI exportée. La classe englobante n'a de {@code @Test}
     * que dans ses {@code @Nested} : Spring Boot ne la reconnaît pas comme classe de test et ne l'exclut pas seul.
     */
    @TestComponent
    @RestController
    static class ProbeController {

        @GetMapping("/api/access-probe")
        String apiRoute() {
            return "api";
        }

        @GetMapping("/access-probe-outside-api")
        String outsideApi() {
            return "outside";
        }
    }

    @Nested
    @WebMvcTest(controllers = ProbeController.class)
    @Import({SecurityConfig.class, ProbeController.class, AccessController.class})
    @EnableConfigurationProperties(ColocProperties.class)
    @TestPropertySource(properties = "coloc.access-code=" + ACCESS_CODE)
    class WithAccessCode {

        @Autowired
        MockMvc mvc;

        @Test
        void apiRouteWithoutAccessCookieIsRejectedWithoutBasicChallenge() throws Exception {
            mvc.perform(get("/api/access-probe"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().doesNotExist("WWW-Authenticate"))
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.type").value("urn:coloc:problem:unauthorized"));
        }

        @Test
        void joiningWithTheAccessCodeSetsACookieThatOpensTheApi() throws Exception {
            Cookie cookie = Objects.requireNonNull(
                    mvc.perform(post("/api/access")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"code\":\"" + ACCESS_CODE + "\"}"))
                            .andExpect(status().isNoContent())
                            .andReturn()
                            .getResponse()
                            .getCookie("coloc_access"),
                    "cookie coloc_access absent");

            assertThat(cookie.isHttpOnly()).isTrue();
            assertThat(cookie.getSecure()).isTrue();
            assertThat(cookie.getAttribute("SameSite")).isEqualTo("Strict");
            assertThat(cookie.getPath()).isEqualTo("/api");
            assertThat(cookie.getMaxAge()).isEqualTo(400 * 24 * 60 * 60);
            assertThat(cookie.getValue()).doesNotContain(ACCESS_CODE);

            mvc.perform(get("/api/access-probe").cookie(cookie))
                    .andExpect(status().isOk())
                    .andExpect(content().string("api"));
        }

        @Test
        void joiningWithAWrongCodeIsRejectedWithoutCookie() throws Exception {
            mvc.perform(post("/api/access")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"code\":\"mauvais-code\"}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().doesNotExist("Set-Cookie"))
                    .andExpect(header().doesNotExist("WWW-Authenticate"))
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.type").value("urn:coloc:problem:invalid-access-code"));
        }

        @Test
        void forgedCookieIsRejected() throws Exception {
            mvc.perform(get("/api/access-probe").cookie(new Cookie("coloc_access", ACCESS_CODE)))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void routesOutsideTheApiStayPublic() throws Exception {
            mvc.perform(get("/access-probe-outside-api")).andExpect(status().isOk());
        }
    }

    @Nested
    @WebMvcTest(controllers = ProbeController.class)
    @Import({SecurityConfig.class, ProbeController.class, AccessController.class})
    @EnableConfigurationProperties(ColocProperties.class)
    class WithoutAccessCode {

        @Autowired
        MockMvc mvc;

        @Test
        void noCodeIsAcceptedAndTheApiIsClosed() throws Exception {
            mvc.perform(post("/api/access")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"code\":\"x\"}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.type").value("urn:coloc:problem:invalid-access-code"));
            mvc.perform(get("/api/access-probe")).andExpect(status().isUnauthorized());
        }
    }
}
