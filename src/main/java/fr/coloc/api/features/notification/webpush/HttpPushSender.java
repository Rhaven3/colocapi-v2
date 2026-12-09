package fr.coloc.api.features.notification.webpush;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** Envoi HTTP avec le client du JDK. */
class HttpPushSender implements PushSender {

    private final HttpClient client;
    private final Duration timeout;

    /** @param timeout délai maximal de connexion, puis de réponse du service de push */
    HttpPushSender(Duration timeout) {
        this.timeout = timeout;
        // pas de redirection : elle pourrait mener le serveur hors des services de push
        this.client = HttpClient.newBuilder()
                .connectTimeout(timeout)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    @Override
    public int send(PushRequest request) throws IOException {
        HttpRequest.Builder http = HttpRequest.newBuilder(request.endpoint())
                .timeout(timeout)
                .POST(HttpRequest.BodyPublishers.ofByteArray(request.body()));
        request.headers().forEach(http::header);
        try {
            return client.send(http.build(), HttpResponse.BodyHandlers.discarding())
                    .statusCode();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Envoi interrompu", e);
        }
    }
}
