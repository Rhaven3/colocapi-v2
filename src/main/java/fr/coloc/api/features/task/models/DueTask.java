package fr.coloc.api.features.task.models;

import java.time.LocalDate;

/**
 * Tâche non faite à rappeler à son assigné : à faire aujourd'hui ou en retard. Pour les autres features
 * (notifications), jamais exposée par l'API.
 *
 * @param dueOn jour où la faire, dans le fuseau de la coloc : aujourd'hui ou passé
 */
public record DueTask(String name, LocalDate dueOn) {}
