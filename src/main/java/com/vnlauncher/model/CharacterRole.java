package com.vnlauncher.model;

/**
 * Papel de un personaje en una VN.
 *
 * <p>Están ordenados de más a menos importante; {@link #ordinal()} sirve para compararlos.
 */
public enum CharacterRole {
    MAIN,     // protagonista
    PRIMARY,  // personaje principal (aquí suelen estar las heroínas)
    SIDE,     // secundario
    APPEARS;  // solo aparece

    /** Valor tal como lo usa VNDB y nuestra BD: "main", "primary"... */
    public String apiValue() {
        return name().toLowerCase();
    }

    public static CharacterRole fromApi(String value) {
        return valueOf(value.toUpperCase());
    }

    /** true si este rol es más importante que el otro (MAIN gana a PRIMARY, etc.). */
    public boolean moreImportantThan(CharacterRole other) {
        return ordinal() < other.ordinal();
    }
}
