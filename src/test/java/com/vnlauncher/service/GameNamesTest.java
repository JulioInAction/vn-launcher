package com.vnlauncher.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GameNamesTest {

    @Test
    void searchTextDropsBracketsVersionsAndCodes() {
        assertEquals("CLANNAD", GameNames.searchText("[Key] CLANNAD"));
        assertEquals("Fate stay night", GameNames.searchText("Fate_stay_night (v1.02) [TYPE-MOON]"));
        assertEquals("CLANNAD", GameNames.searchText("CLANNAD - 【日本語版】"));
        assertEquals("Little Busters!", GameNames.searchText("Little Busters! v1.1 RJ01234567"));
        assertEquals("Muv-Luv Alternative", GameNames.searchText("Muv-Luv.Alternative.Full.Voice"));
    }

    @Test
    void searchTextKeepsJapaneseAndPunctuationThatBelongsToTheTitle() {
        assertEquals("殻ノ少女", GameNames.searchText("[Innocent Grey] 殻ノ少女"));
        assertEquals("Steins;Gate", GameNames.searchText("Steins;Gate"));
        assertEquals("Ever17 -the out of infinity-", GameNames.searchText("Ever17 -the out of infinity-"));
    }

    @Test
    void searchTextFallsBackToTheRawNameWhenNothingIsLeft() {
        assertEquals("[Key]", GameNames.searchText("[Key]"));
        assertEquals("(v1.0)", GameNames.searchText("(v1.0)"));
        assertEquals("", GameNames.searchText("   "));
    }

    @Test
    void normalizeIgnoresCaseAccentsAndSigns() {
        assertEquals("steinsgate", GameNames.normalize("Steins;Gate"));
        assertEquals("ensueno", GameNames.normalize("¡Ensueño!"));
        assertEquals("殻ノ少女", GameNames.normalize("殻ノ 少女"));
        assertEquals("", GameNames.normalize(null));
        assertEquals("", GameNames.normalize("  -- "));
    }

    @Test
    void similarityIsOneOnlyForTheSameNameOnceNormalized() {
        assertEquals(1.0, GameNames.similarity("CLANNAD", "clannad"));
        assertEquals(1.0, GameNames.similarity("Steins;Gate", "STEINS GATE"));
        assertTrue(GameNames.similarity("CLANNAD", "CLANNAD Full Voice") > 0.7, "Uno dentro del otro");
        assertTrue(GameNames.similarity("Fate stay night", "Fate/stay night") == 1.0);
        assertTrue(GameNames.similarity("Kara no Shoujo", "Kara no Shoujo 2") > 0.85);
        assertTrue(GameNames.similarity("CLANNAD", "Kanon") < 0.4);
        assertTrue(GameNames.similarity("Clannd", "CLANNAD") > 0.8, "Una errata");
        assertEquals(0, GameNames.similarity("", "CLANNAD"));
        assertEquals(0, GameNames.similarity(null, null));
        assertTrue(GameNames.similarity("CLANNAD", "CLANNAD Full Voice") < 1.0);
    }
}
