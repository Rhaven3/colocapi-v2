package fr.coloc.api.features.notification;

import java.time.LocalTime;

/** Plage calme : aucune notification n'est envoyée le soir et la nuit. */
final class QuietHours {

    private QuietHours() {}

    /** Vrai de {@code quietStart} (inclus) à {@code sendTime} (exclu), la plage pouvant passer minuit. */
    static boolean isQuiet(LocalTime now, LocalTime quietStart, LocalTime sendTime) {
        if (quietStart.isAfter(sendTime)) {
            return !now.isBefore(quietStart) || now.isBefore(sendTime);
        }
        return !now.isBefore(quietStart) && now.isBefore(sendTime);
    }
}
