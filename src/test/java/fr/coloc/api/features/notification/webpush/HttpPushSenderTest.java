package fr.coloc.api.features.notification.webpush;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Envoi HTTP vers un faux service de push local. */
class HttpPushSenderTest {

    private @Nullable HttpServer server;

    private final AtomicReference<String> method = new AtomicReference<>();

    private final AtomicReference<Headers> headers = new AtomicReference<>();

    private final AtomicReference<byte[]> body = new AtomicReference<>();

    private URI start(HttpHandler handler) throws IOException {
        HttpServer started = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        started.createContext("/push", handler);
        started.start();
        server = started;
        return URI.create("http://127.0.0.1:" + started.getAddress().getPort() + "/push/appareil-1");
    }

    private HttpHandler respond(int status) {
        return exchange -> {
            method.set(exchange.getRequestMethod());
            headers.set(exchange.getRequestHeaders());
            body.set(exchange.getRequestBody().readAllBytes());
            exchange.sendResponseHeaders(status, -1);
            exchange.close();
        };
    }

    @AfterEach
    void stop() {
        HttpServer started = server;
        if (started != null) {
            started.stop(0);
        }
    }

    @Test
    void postsTheEncryptedBodyWithTheHeadersAndReturnsTheStatus() throws Exception {
        URI endpoint = start(respond(201));

        int status = new HttpPushSender(Duration.ofSeconds(5))
                .send(new PushRequest(endpoint, Map.of("TTL", "3600", "Topic", "stock-bas"), new byte[] {1, 2, 3}));

        assertThat(status).isEqualTo(201);
        assertThat(method.get()).isEqualTo("POST");
        assertThat(headers.get().getFirst("TTL")).isEqualTo("3600");
        assertThat(headers.get().getFirst("Topic")).isEqualTo("stock-bas");
        assertThat(body.get()).containsExactly(1, 2, 3);
    }

    @Test
    void returnsTheStatusOfAnExpiredSubscription() throws Exception {
        URI endpoint = start(respond(410));

        assertThat(new HttpPushSender(Duration.ofSeconds(5)).send(new PushRequest(endpoint, Map.of(), new byte[0])))
                .isEqualTo(410);
    }

    /** Une redirection pourrait mener le serveur vers une adresse interne : elle n'est pas suivie. */
    @Test
    void doesNotFollowRedirects() throws Exception {
        URI endpoint = start(exchange -> {
            exchange.getResponseHeaders().add("Location", "http://127.0.0.1:1/interne");
            exchange.sendResponseHeaders(302, -1);
            exchange.close();
        });

        assertThat(new HttpPushSender(Duration.ofSeconds(5)).send(new PushRequest(endpoint, Map.of(), new byte[0])))
                .isEqualTo(302);
    }

    @Test
    void givesUpWhenThePushServiceIsTooSlow() throws Exception {
        URI endpoint = start(exchange -> {
            try {
                Thread.sleep(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            exchange.sendResponseHeaders(201, -1);
            exchange.close();
        });

        assertThatExceptionOfType(IOException.class)
                .isThrownBy(() -> new HttpPushSender(Duration.ofMillis(200))
                        .send(new PushRequest(endpoint, Map.of(), new byte[0])));
    }
}
