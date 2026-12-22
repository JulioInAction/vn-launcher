package com.vnlauncher.service;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Nombres de carpetas de juegos → texto que buscar en VNDB, y qué tanto se parecen dos nombres. Lógica pura.
 */
public final class GameNames {

    /** «[Key]», «(RJ01234567)», «【体験版】», «（日本語版）»: marcas, códigos y versiones que no son el título. */
    private static final Pattern BRACKETS = Pattern.compile("\\[[^\\]]*]|\\([^)]*\\)|【[^】]*】|（[^）]*）|「[^」]*」|『[^』]*』");
    private static final Pattern VERSION = Pattern.compile("(?i)\\b(?:v|ver\\.?|version)\\s?\\d+(?:[._]\\d+)*\\b");
    private static final Pattern RELEASE_CODE = Pattern.compile("(?i)\\b(?:RJ|RE|VJ|BJ)\\d{6,8}\\b");
    private static final Pattern NOISE = Pattern.compile("(?i)\\b(?:full ?voice|english|eng ?patch|patched|windows|win|pc|"
            + "repack|portable|crack|installed|jp|jpn|kr)\\b");
    private static final Pattern SEPARATORS = Pattern.compile("[_.]+");
    private static final Pattern SPACES = Pattern.compile("\\s+");
    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");
    /** Lo que no es letra ni número (de cualquier alfabeto: el japonés cuenta). */
    private static final Pattern NOT_ALPHANUMERIC = Pattern.compile("[^\\p{L}\\p{N}]+");

    private GameNames() {
    }

    /**
     * Lo que se busca en VNDB para una carpeta: su nombre sin marcas entre corchetes o paréntesis, versiones ni
     * códigos, con los guiones bajos como espacios. Si la limpieza no deja nada, el nombre tal cual.
     */
    public static String searchText(String folderName) {
        String text = BRACKETS.matcher(folderName).replaceAll(" ");
        text = RELEASE_CODE.matcher(text).replaceAll(" ");
        text = VERSION.matcher(text).replaceAll(" "); // antes de quitar los puntos: «v1.02»
        text = SEPARATORS.matcher(text).replaceAll(" ");
        text = NOISE.matcher(text).replaceAll(" ");
        text = SPACES.matcher(text).replaceAll(" ").strip();
        // Un guion suelto al principio o al final («CLANNAD -») no aporta nada; pegado a una palabra, sí es del título
        text = text.replaceAll("^[\\-–—:~]+\\s+|\\s+[\\-–—:~]+$", "");
        return text.isEmpty() ? folderName.strip() : text;
    }

    /** Para comparar: en minúsculas, sin tildes, sin signos ni espacios (el japonés se conserva). */
    public static String normalize(String text) {
        if (text == null) {
            return "";
        }
        String decomposed = Normalizer.normalize(text, Normalizer.Form.NFKD).toLowerCase(Locale.ROOT);
        return NOT_ALPHANUMERIC.matcher(DIACRITICS.matcher(decomposed).replaceAll("")).replaceAll("");
    }

    /**
     * Cuánto se parecen dos nombres, de 0 a 1: 1 si son iguales una vez normalizados; si uno contiene al otro, según
     * la parte que cubre; si no, por el número de letras que habría que cambiar (distancia de Levenshtein).
     */
    public static double similarity(String a, String b) {
        String x = normalize(a);
        String y = normalize(b);
        if (x.isEmpty() || y.isEmpty()) {
            return 0;
        }
        if (x.equals(y)) {
            return 1;
        }
        double ratio = ratio(x, y);
        if (x.contains(y) || y.contains(x)) {
            double covered = (double) Math.min(x.length(), y.length()) / Math.max(x.length(), y.length());
            ratio = Math.max(ratio, 0.55 + 0.4 * covered); // «CLANNAD» dentro de «CLANNAD Full Voice» cuenta mucho
        }
        return Math.min(ratio, 0.99); // solo la igualdad exacta llega a 1
    }

    /** 1 − distancia de Levenshtein / longitud mayor, sobre textos ya normalizados. */
    static double ratio(String x, String y) {
        int max = Math.max(x.length(), y.length());
        return max == 0 ? 1 : 1.0 - (double) levenshtein(x, y) / max;
    }

    private static int levenshtein(String a, String b) {
        int[] previous = new int[b.length() + 1];
        int[] current = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            previous[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            current[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                current[j] = Math.min(Math.min(current[j - 1] + 1, previous[j] + 1), previous[j - 1] + cost);
            }
            int[] swap = previous;
            previous = current;
            current = swap;
        }
        return previous[b.length()];
    }
}
