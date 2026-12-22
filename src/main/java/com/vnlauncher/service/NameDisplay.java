package com.vnlauncher.service;

import com.vnlauncher.model.NamePreference;
import com.vnlauncher.model.VisualNovel;

/**
 * Decide qué nombre de una novela se ve y cuál sale como «el otro nombre» debajo, según el ajuste
 * «Nombres de las novelas». Un único sitio para que cada pantalla no repita la lógica. Como
 * {@link ContentFilter}, guarda el valor en memoria (se carga al arrancar y lo cambia Ajustes) para poder
 * leerlo desde la interfaz sin ir a la base de datos.
 */
public class NameDisplay {

    private volatile NamePreference preference = NamePreference.ROMANIZED;

    public NamePreference preference() {
        return preference;
    }

    public void setPreference(NamePreference preference) {
        this.preference = preference;
    }

    /** El nombre que se ve; si no hay el que toca, el romanizado. */
    public String title(VisualNovel vn) {
        return switch (preference) {
            case ROMANIZED -> vn.title();
            case ORIGINAL -> orElse(vn.altTitle(), vn.title());
            case LOCALIZED -> orElse(vn.titleEn(), vn.title());
        };
    }

    /**
     * «El otro nombre», más pequeño debajo del título: con «Original», el romanizado; con los demás, el
     * original. null si no hay o es igual al que se ve.
     */
    public String subtitle(VisualNovel vn) {
        String other = preference == NamePreference.ORIGINAL ? vn.title() : vn.altTitle();
        if (other == null || other.isBlank() || other.equals(title(vn))) {
            return null;
        }
        return other;
    }

    private static String orElse(String preferred, String fallback) {
        return preferred != null && !preferred.isBlank() ? preferred : fallback;
    }
}
