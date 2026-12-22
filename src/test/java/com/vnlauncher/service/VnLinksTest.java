package com.vnlauncher.service;

import com.vnlauncher.api.dto.RelationDto;
import com.vnlauncher.api.dto.TitleDto;
import com.vnlauncher.model.VnRelation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class VnLinksTest {

    private static RelationDto rel(String id, String type, Boolean official) {
        return new RelationDto(id, null, type, official);
    }

    @Test
    void theEnglishTitleIsTheOfficialOne() {
        List<TitleDto> titles = List.of(
                new TitleDto("ja", "殻ノ少女", true),
                new TitleDto("en", "Kara no Shojo", true),
                new TitleDto("zh-Hans", "壳之少女", true));

        assertEquals("Kara no Shojo", VnLinks.englishTitle(titles));
    }

    @Test
    void anUnofficialOrMissingEnglishTitleIsNull() {
        assertNull(VnLinks.englishTitle(List.of(new TitleDto("en", "Traducción de fans", false))),
                "Un título de fans no cuenta");
        assertNull(VnLinks.englishTitle(List.of(new TitleDto("en", "Sin marcar", null))));
        assertNull(VnLinks.englishTitle(List.of(new TitleDto("ja", "殻ノ少女", true))), "Solo japonés");
        assertNull(VnLinks.englishTitle(List.of(new TitleDto("en", "  ", true))), "En blanco");
        assertNull(VnLinks.englishTitle(List.of()));
        assertNull(VnLinks.englishTitle(null), "No se pidieron los títulos");
    }

    @Test
    void onlyOfficialSequelsAndPrequelsCount() {
        List<VnRelation> relations = VnLinks.officialSequels(List.of(
                rel("v515", "preq", true),
                rel("v5922", "seq", true),
                rel("v21002", "char", false),   // personajes compartidos, no oficial
                rel("v916", "fan", true),       // fandisc oficial: no es secuela
                rel("v1", "side", true),
                rel("v2", "par", true),
                rel("v3", "alt", true),
                rel("v4", "set", true),
                rel("v5", "ser", true),
                rel("v6", "orig", true)));

        assertEquals(List.of(new VnRelation("v515", VnRelation.Kind.PREQUEL),
                new VnRelation("v5922", VnRelation.Kind.SEQUEL)), relations);
    }

    @Test
    void anUnofficialSequelDoesNotCountAtAll() {
        // En VNDB, Fate/stay night tiene una «precuela» no oficial (una obra de fans)
        assertEquals(List.of(), VnLinks.officialSequels(List.of(
                rel("v20", "preq", false), rel("v21", "seq", false), rel("v22", "seq", null))));
    }

    @Test
    void duplicatesBrokenEntriesAndMissingListsAreHandled() {
        assertEquals(List.of(new VnRelation("v5922", VnRelation.Kind.SEQUEL)), VnLinks.officialSequels(List.of(
                rel("v5922", "seq", true), rel("v5922", "seq", true), rel(null, "seq", true),
                rel("", "preq", true), rel("v9", null, true))));
        assertEquals(List.of(), VnLinks.officialSequels(List.of()));
        assertEquals(List.of(), VnLinks.officialSequels(null), "No se pidieron las relaciones");
    }
}
