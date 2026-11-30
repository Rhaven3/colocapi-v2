package fr.coloc.api.config;

import java.nio.file.Path;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Configuration applicative (préfixe {@code coloc}).
 *
 * @param dataDir répertoire contenant les fichiers JSON de données
 */
@Validated
@ConfigurationProperties(prefix = "coloc")
public record ColocProperties(@NotNull @DefaultValue("./data") Path dataDir) {
}
