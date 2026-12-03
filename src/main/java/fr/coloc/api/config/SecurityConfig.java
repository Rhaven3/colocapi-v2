package fr.coloc.api.config;

import fr.coloc.api.common.security.AdminOnly;
import fr.coloc.api.common.security.ColocAccess;
import fr.coloc.api.common.security.ColocAccessFilter;
import fr.coloc.api.common.security.ProblemAuthenticationEntryPoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import tools.jackson.databind.json.JsonMapper;

/**
 * Sécurité de l'API :
 * <ul>
 *     <li>routes {@code /api} : réservées aux colocataires, qui présentent le cookie d'accès ({@link ColocAccess},
 *     remis par {@code POST /api/access} en échange du code de la coloc), ou à l'administrateur ;</li>
 *     <li>routes {@link AdminOnly} : réservées au compte {@code admin} (HTTP Basic, mot de passe
 *     {@code coloc.admin-password}) ;</li>
 *     <li>autres routes ({@code /healthz}, Actuator, Swagger UI) : publiques.</li>
 * </ul>
 * Sans état (pas de session). Pas de jeton CSRF : le cookie d'accès est {@code SameSite=Strict}, le navigateur ne
 * l'envoie donc jamais depuis un autre site.
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
public class SecurityConfig {

    /** Identifiant du compte administrateur. */
    public static final String ADMIN_USERNAME = "admin";

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, JsonMapper jsonMapper, ColocAccess access) {
        ProblemAuthenticationEntryPoint adminEntryPoint = ProblemAuthenticationEntryPoint.admin(jsonMapper);
        return http.authorizeHttpRequests(auth -> auth.requestMatchers(HttpMethod.POST, "/api/access")
                        .permitAll()
                        .requestMatchers("/api/**")
                        .authenticated()
                        .anyRequest()
                        .permitAll())
                .addFilterBefore(new ColocAccessFilter(access), BasicAuthenticationFilter.class)
                .httpBasic(basic -> basic.authenticationEntryPoint(adminEntryPoint))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(ProblemAuthenticationEntryPoint.colocAccess(jsonMapper))
                        // Seul refus possible pour une requête authentifiée : colocataire sur une route @AdminOnly
                        .accessDeniedHandler((request, response, denied) -> adminEntryPoint.commence(
                                request,
                                response,
                                new InsufficientAuthenticationException("Identifiants administrateur requis"))))
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .build();
    }

    /** Compte {@code admin} ; sans mot de passe configuré, aucun compte : les routes {@link AdminOnly} sont fermées. */
    @Bean
    UserDetailsService adminAccount(ColocProperties properties, PasswordEncoder passwordEncoder) {
        String password = properties.adminPassword();
        if (password == null || password.isBlank()) {
            log.warn("Aucun mot de passe administrateur (COLOC_ADMIN_PASSWORD) : les routes d'administration sont"
                    + " inaccessibles");
            return new InMemoryUserDetailsManager();
        }
        return new InMemoryUserDetailsManager(User.withUsername(ADMIN_USERNAME)
                .password(passwordEncoder.encode(password))
                .roles("ADMIN")
                .build());
    }

    @Bean
    ColocAccess colocAccess(ColocProperties properties) {
        String code = properties.accessCode();
        if (code == null || code.isBlank()) {
            log.warn("Aucun code d'accès (COLOC_ACCESS_CODE) : l'API est fermée aux colocataires");
        }
        return new ColocAccess(code);
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
