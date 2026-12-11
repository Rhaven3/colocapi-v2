package fr.coloc.api.features.notification;

import java.time.LocalDate;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Journal des notifications planifiées : chacune ne part qu'une fois par type, destinataire et jour. */
@Repository
class NotificationLog {

    private final JdbcTemplate jdbcTemplate;

    NotificationLog(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Réserve l'envoi d'une notification, en une seule requête : deux appels simultanés ne la réservent pas tous les
     * deux.
     *
     * @return {@code true} si elle n'était pas déjà réservée ce jour-là : à envoyer
     */
    boolean claim(String type, String targetKey, LocalDate sentOn) {
        return jdbcTemplate.update(
                        "insert into notification_log (type, target_key, sent_on) values (?, ?, ?)"
                                + " on conflict do nothing",
                        type,
                        targetKey,
                        sentOn)
                == 1;
    }
}
