package fr.coloc.api.features.notification.webpush;

import java.net.URI;
import java.util.Map;

/** Requête HTTP vers un service de push : message déjà chiffré et en-têtes Web Push. */
public record PushRequest(URI endpoint, Map<String, String> headers, byte[] body) {}
