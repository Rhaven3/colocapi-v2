package fr.coloc.api.features.notification.webpush;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.jspecify.annotations.Nullable;

/** Vérifie {@link PushServiceEndpoint}. */
public class PushServiceEndpointValidator implements ConstraintValidator<PushServiceEndpoint, String> {

    /** Services de push des navigateurs : Chrome et Android, Safari, Firefox, Edge. */
    private static final List<String> HOSTS = List.of("fcm.googleapis.com");

    private static final List<String> HOST_SUFFIXES =
            List.of(".push.apple.com", ".push.services.mozilla.com", ".notify.windows.com");

    @Override
    public boolean isValid(@Nullable String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        try {
            URI uri = new URI(value);
            String host = uri.getHost();
            return "https".equals(uri.getScheme())
                    && uri.getRawUserInfo() == null
                    && (uri.getPort() == -1 || uri.getPort() == 443)
                    && host != null
                    && isPushService(host);
        } catch (URISyntaxException e) {
            return false;
        }
    }

    private static boolean isPushService(String host) {
        return HOSTS.contains(host) || HOST_SUFFIXES.stream().anyMatch(host::endsWith);
    }
}
