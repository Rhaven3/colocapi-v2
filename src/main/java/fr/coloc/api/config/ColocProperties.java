package fr.coloc.api.config;

import java.nio.file.Path;
import java.time.ZoneId;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration applicative (préfixe {@code coloc}).
 *
 * @param legacyImportDir répertoire des fichiers JSON de l'ancien backend Node.js, importés au premier démarrage
 *                        sur une base vide ; {@code null} pour désactiver l'import
 *                        (variable d'environnement {@code COLOC_LEGACY_IMPORT_DIR})
 * @param timeZone        fuseau horaire de la coloc : heures des tâches planifiées et jours des filtres par date
 *                        (variable d'environnement {@code COLOC_TIME_ZONE}, {@code Europe/Paris} par défaut)
 * @param seedEmptyDatabase remplit une base vide avec les données de départ ({@code classpath:seed/}) ; activé
 *                        uniquement en développement (profil {@code dev}), désactivé par défaut
 *                        (variable d'environnement {@code COLOC_SEED_EMPTY_DATABASE})
 * @param adminPassword   mot de passe du compte {@code admin} (HTTP Basic) qui donne accès aux routes
 *                        d'administration ; {@code null} pour les fermer à tout le monde
 *                        (variable d'environnement {@code COLOC_ADMIN_PASSWORD})
 * @param accessCode      code d'accès partagé par les colocataires (lien d'invitation), échangé contre un cookie qui
 *                        ouvre l'API ; {@code null} pour fermer l'API à tout le monde
 *                        (variable d'environnement {@code COLOC_ACCESS_CODE})
 */
@ConfigurationProperties(prefix = "coloc")
public record ColocProperties(
        Path legacyImportDir,
        ZoneId timeZone,
        boolean seedEmptyDatabase,
        @Nullable String adminPassword,
        @Nullable String accessCode) {}
