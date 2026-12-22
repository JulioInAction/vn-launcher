package com.vnlauncher.util;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Formatos de la interfaz que no dependen de los datos de idioma de Java (el instalador no incluye
 * el módulo jdk.localedata): fechas con un patrón fijo por idioma (ver {@code format.*} en los textos) y
 * tamaños con el separador decimal del idioma.
 */
public final class Formats {

    /** «21/11/2026, 10:42» / «Nov 21, 2026, 10:42 AM». */
    public static final DateTimeFormatter DATE_TIME = formatter("format.date_time");
    /** «21/11/2026» / «Nov 21, 2026», sin la hora. */
    public static final DateTimeFormatter DATE = formatter("format.date");

    /** «18:07» / «6:07 PM». */
    public static final DateTimeFormatter TIME = formatter("format.time");

    private Formats() {
    }

    private static DateTimeFormatter formatter(String key) {
        return DateTimeFormatter.ofPattern(Messages.text(key), Messages.language().formatLocale());
    }

    /**
     * «hoy a las 18:07», o con la fecha si no es de hoy: «el 21/11/2026 a las 18:07». Para frases como
     * «comprobado hoy a las 18:07».
     */
    public static String todayOrDateAt(Instant when, Instant now, ZoneId zone) {
        LocalDateTime time = LocalDateTime.ofInstant(when, zone);
        if (time.toLocalDate().equals(LocalDateTime.ofInstant(now, zone).toLocalDate())) {
            return Messages.format("format.today_at", TIME.format(time));
        }
        return Messages.format("format.date_at", DATE.format(time), TIME.format(time));
    }

    /** 1536 → «2 KB», 2 516 582 → «2,4 MB» (en inglés, «2.4 MB»). Menos de 1 MB, en KB sin decimales; desde 1 MB, con uno. */
    public static String fileSize(long bytes) {
        double mb = bytes / (1024.0 * 1024.0);
        if (mb < 1) {
            return Messages.format("format.kb", Math.round(bytes / 1024.0));
        }
        // Locale.ROOT da siempre punto decimal; se cambia por el separador del idioma
        char decimal = Messages.language().decimalSeparator();
        return Messages.format("format.mb", String.format(Locale.ROOT, "%.1f", mb).replace('.', decimal));
    }
}
