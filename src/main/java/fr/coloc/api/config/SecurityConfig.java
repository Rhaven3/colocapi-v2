package fr.coloc.api.config;

import fr.coloc.api.common.security.AdminOnly;
import fr.coloc.api.common.security.ProblemAuthenticationEntryPoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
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
import tools.jackson.databind.json.JsonMapper;

/**
 * Sécurité de l'API : tout est public, sauf les routes {@link AdminOnly}, réservées au compte {@code admin}
 * (HTTP Basic, mot de passe {@code coloc.admin-password}). Sans état : ni session, ni cookie, donc pas de CSRF.
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
public class SecurityConfig {

    /** Identifiant du compte administrateur. */
    public static final String ADMIN_USERNAME = "admin";

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, JsonMapper jsonMapper) {
        ProblemAuthenticationEntryPoint entryPoint = new ProblemAuthenticationEntryPoint(jsonMapper);
        return http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .httpBasic(basic -> basic.authenticationEntryPoint(entryPoint))
                .exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(entryPoint))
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
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
