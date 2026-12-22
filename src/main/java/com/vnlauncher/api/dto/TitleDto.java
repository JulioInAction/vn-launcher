package com.vnlauncher.api.dto;

/**
 * Un título de una VN en un idioma, de la lista {@code titles} de VNDB.
 *
 * @param lang     código de idioma: «en», «ja», «zh-Hans»...
 * @param title    el título tal como se escribe en ese idioma
 * @param official false si no es un título oficial (traducción de fans, por ejemplo)
 */
public record TitleDto(String lang, String title, Boolean official) {
}
