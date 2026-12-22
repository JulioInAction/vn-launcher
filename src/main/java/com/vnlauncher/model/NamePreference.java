package com.vnlauncher.model;

/**
 * Qué nombre de cada novela se ve (Ajustes → Apariencia → «Nombres de las novelas»). El orden por título
 * no cambia con esto: siempre va por el nombre romanizado.
 */
public enum NamePreference {

    /** El de VNDB, escrito con letras latinas (como hasta la 1.0.1): «Kara no Shoujo». */
    ROMANIZED("romanizado", "Romanizado"),
    /** El del idioma original de la novela («殻ノ少女»); si no tiene otro, el romanizado. */
    ORIGINAL("original", "Original"),
    /** El título oficial en inglés («Kara no Shojo»); si no tiene, el romanizado. */
    LOCALIZED("localizado", "Localizado (inglés)");

    private final String settingValue;
    private final String label;

    NamePreference(String settingValue, String label) {
        this.settingValue = settingValue;
        this.label = label;
    }

    /** Como se guarda en la tabla setting. */
    public String settingValue() {
        return settingValue;
    }

    public String label() {
        return label;
    }

    /** Valor guardado → preferencia. Si falta o no se reconoce, la romanizada (la de siempre). */
    public static NamePreference fromSetting(String value) {
        for (NamePreference preference : values()) {
            if (preference.settingValue.equals(value)) {
                return preference;
            }
        }
        return ROMANIZED;
    }
}
