package fr.coloc.api.features.notification.webpush;

import java.io.IOException;

/** Envoi d'un message à un service de push. */
public interface PushSender {

    /**
     * Envoie la requête.
     *
     * @return statut HTTP de la réponse du service de push
     * @throws IOException erreur réseau ou service de push trop lent
     */
    int send(PushRequest request) throws IOException;
}
