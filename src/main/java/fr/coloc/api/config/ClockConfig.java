package fr.coloc.api.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Horloge injectable dans le fuseau de la coloc ({@code coloc.time-zone}), indépendant du fuseau de la JVM,
 * remplaçable dans les tests.
 */
@Configuration(proxyBeanMethods = false)
public class ClockConfig {

    @Bean
    Clock clock(ColocProperties properties) {
        return Clock.system(properties.timeZone());
    }
}
