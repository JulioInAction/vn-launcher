package com.vnlauncher.util;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

/** Convierte un instante en texto relativo: "hace 5 min", "ayer", "hace 3 días"... */
public final class RelativeTime {

    private RelativeTime() {
    }

    /**
     * @param then instante pasado (null = "Nunca")
     * @param now  instante actual (parámetro en vez de Instant.now() para poder testearlo)
     */
    public static String format(Instant then, Instant now, ZoneId zone) {
        if (then == null) {
            return Messages.text("time.never");
        }
        Duration ago = Duration.between(then, now);
        if (ago.isNegative() || ago.toMinutes() < 1) {
            return Messages.text("time.moment");
        }
        if (ago.toHours() < 1) {
            return Messages.format("time.minutes", ago.toMinutes());
        }
        if (ago.toDays() < 1) {
            return Messages.format("time.hours", ago.toHours());
        }
        long days = ago.toDays();
        if (days == 1) {
            return Messages.text("time.yesterday");
        }
        if (days < 30) {
            return Messages.format("time.days", days);
        }
        return Messages.format("time.date", Formats.DATE.format(then.atZone(zone)));
    }
}
