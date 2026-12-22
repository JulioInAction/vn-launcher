package com.vnlauncher.model;

import java.util.Locale;

/**
 * Idiomas de la interfaz (Ajustes → Apariencia → Idioma). Es un ajuste de este ordenador: no viaja con el perfil.
 */
public enum Language {

    SPANISH("es", "Español", ',', '.'),
    ENGLISH("en", "English", '.', ',');

    private final String code;
    private final String label;
    private final char decimalSeparator;
    private final char groupingSeparator;

    Language(String code, String label, char decimalSeparator, char groupingSeparator) {
        this.code = code;
        this.label = label;
        this.decimalSeparator = decimalSeparator;
        this.groupingSeparator = groupingSeparator;
    }

    /** Como se guarda en la tabla setting y en el nombre del archivo de textos: «es», «en». */
    public String code() {
        return code;
    }

    /** El nombre del idioma en el propio idioma; no se traduce. */
    public String label() {
        return label;
    }

    /** «1,5» en español, «1.5» en inglés. Los datos de idioma de Java no vienen en el instalador: va a mano. */
    public char decimalSeparator() {
        return decimalSeparator;
    }

    /** «1.500» en español, «1,500» en inglés. */
    public char groupingSeparator() {
        return groupingSeparator;
    }

    /**
     * Para los nombres de meses y «AM/PM» en las fechas. El inglés viene en {@code java.base}; el español no
     * (haría falta {@code jdk.localedata}, que el instalador no lleva), y como las fechas en español son solo
     * números, se usa {@code Locale.ROOT}.
     */
    public Locale formatLocale() {
        return this == ENGLISH ? Locale.ENGLISH : Locale.ROOT;
    }

    /** Valor guardado → idioma; null si falta o no se reconoce. */
    public static Language fromSetting(String value) {
        for (Language language : values()) {
            if (language.code.equals(value)) {
                return language;
            }
        }
        return null;
    }

    /** El idioma del sistema: inglés si el sistema está en inglés; español en cualquier otro caso. */
    public static Language ofSystem(Locale systemLocale) {
        return "en".equals(systemLocale.getLanguage()) ? ENGLISH : SPANISH;
    }
}
