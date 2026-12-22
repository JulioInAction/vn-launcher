package com.vnlauncher.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Textos de los datos del panel de la búsqueda: "unas 51 h", "8,1 · 5.944 votos", "Japonés,
 * inglés...", "Windows, PS Vita...", "Terminada".
 *
 * <p>Los nombres de idiomas y plataformas van en los textos de la app ({@code lang.ja}, {@code platform.win}...)
 * en vez de pedírselos a Java ({@code Locale.getDisplayLanguage}): para darlos en español, Java necesita el
 * módulo jdk.localedata, que el instalador no incluye para ocupar menos. Las plataformas que no tienen texto
 * (Windows, PSP...) se escriben igual en todos los idiomas.
 */
public final class VnFacts {

    /** Cuántos idiomas o plataformas se nombran antes de "y N más". */
    static final int MAX_LISTED = 4;

    private VnFacts() {
    }

    /** Si hay una duración que enseñar (si no, {@link #length} dice «Sin datos»). */
    public static boolean hasLength(Integer minutes, Integer votes) {
        return minutes != null && minutes > 0 && (votes == null || votes != 0);
    }

    /** Si hay una valoración que enseñar (si no, {@link #rating} dice «Sin votos»). */
    public static boolean hasRating(Double rating, Integer votes) {
        return rating != null && votes != null && votes != 0;
    }

    /**
     * Duración media: "unas 51 h", "unos 45 min" o "Sin datos" si no hay votos suficientes.
     * Menos de hora y media se dice en minutos (redondeados a 5); más, en horas.
     */
    public static String length(Integer minutes, Integer votes) {
        if (!hasLength(minutes, votes)) {
            return Messages.text("facts.no_data");
        }
        if (minutes < 90) {
            return Messages.format("facts.length_minutes", Math.max(5, Math.round(minutes / 5.0) * 5));
        }
        return Messages.format("facts.length_hours", Math.round(minutes / 60.0));
    }

    /**
     * Valoración en escala de 10 con los votos: "8,1 · 5.944 votos". VNDB la da de 10 a 100.
     * "Sin votos" si no hay.
     */
    public static String rating(Double rating, Integer votes) {
        if (!hasRating(rating, votes)) {
            return Messages.text("facts.no_votes");
        }
        String score = String.format(Locale.ROOT, "%.1f", rating / 10.0).replace('.', Messages.language().decimalSeparator());
        return score + " · " + thousands(votes) + " " + Messages.text(votes == 1 ? "facts.vote" : "facts.votes");
    }

    /** 1500 → "1.500" (en inglés, "1,500"); sin depender de los datos de idioma de Java. */
    static String thousands(int n) {
        return String.format(Locale.ROOT, "%,d", n).replace(',', Messages.language().groupingSeparator());
    }

    /**
     * "Japonés, inglés, español, italiano y 4 más". El idioma original va el primero; los demás en
     * el orden de VNDB. Códigos desconocidos se muestran tal cual.
     */
    public static String languages(List<String> codes, String original) {
        List<String> ordered = new ArrayList<>(codes);
        if (original != null && ordered.remove(original)) {
            ordered.addFirst(original);
        }
        return list(ordered.stream().map(c -> lookup("lang.", c, c)).toList());
    }

    /** "Windows, Android, PSP, PS Vita y 2 más". */
    public static String platforms(List<String> codes) {
        return list(codes.stream().map(c -> lookup("platform.", c, c.toUpperCase(Locale.ROOT))).toList());
    }

    /** Estado de desarrollo: "Terminada", "En desarrollo", "Cancelada"; null si no se sabe. */
    public static String devStatus(Integer status) {
        if (status == null) {
            return null;
        }
        return switch (status) {
            case 0 -> Messages.text("facts.dev_finished");
            case 1 -> Messages.text("facts.dev_in_progress");
            case 2 -> Messages.text("facts.dev_cancelled");
            default -> null;
        };
    }

    /** El nombre de un idioma o una plataforma por su código de VNDB; si no está en los textos, {@code fallback}. */
    private static String lookup(String prefix, String code, String fallback) {
        return Messages.bundle().containsKey(prefix + code) ? Messages.text(prefix + code) : fallback;
    }

    /** Une los nombres con comas, la primera letra en mayúscula, y corta en "y N más". */
    static String list(List<String> names) {
        if (names.isEmpty()) {
            return Messages.text("facts.no_data");
        }
        List<String> shown = names.subList(0, Math.min(MAX_LISTED, names.size()));
        String text = String.join(", ", shown);
        int rest = names.size() - shown.size();
        if (rest > 0) {
            text += " " + Messages.format("facts.more", rest);
        }
        return text.substring(0, 1).toUpperCase(Locale.ROOT) + text.substring(1);
    }
}
