package fr.coloc.api.features.task.models;

import io.swagger.v3.oas.annotations.media.Schema;

/** Fréquence de réinitialisation et de réassignation automatiques d'une tâche. */
@Schema(description = """
        - `DAILY` : tous les jours à 6h
        - `WEEKLY` : le lundi à 7h
        - `BIWEEKLY` : le lundi à 7h, une semaine sur deux (à partir du lundi 5 janvier 2026)
        - `MONTHLY` : le 1er du mois à 1h
        - `QUARTERLY` : le 1er janvier, avril, juillet et octobre à 1h""")
public enum Recurrence {
    DAILY,
    WEEKLY,
    BIWEEKLY,
    MONTHLY,
    QUARTERLY
}
