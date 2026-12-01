package fr.coloc.api.common.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Route réservée à l'administrateur (HTTP Basic, compte {@code admin}, voir {@code SecurityConfig}). Sans ces
 * identifiants, la requête est refusée en {@code 401} (Problem Details {@code urn:coloc:problem:unauthorized}).
 * Les routes sans cette annotation restent publiques.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@PreAuthorize("hasRole('ADMIN')")
public @interface AdminOnly {}
