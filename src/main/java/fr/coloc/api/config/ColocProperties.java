package fr.coloc.api.config;

import java.nio.file.Path;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration applicative (préfixe {@code coloc}).
 *
 * @param legacyImportDir répertoire des fichiers JSON de l'ancien backend Node.js, importés au premier démarrage
 *                        sur une base vide ; {@code null} pour désactiver l'import
 *                        (variable d'environnement {@code COLOC_LEGACY_IMPORT_DIR})
 */
@ConfigurationProperties(prefix = "coloc")
public record ColocProperties(Path legacyImportDir) {
}
