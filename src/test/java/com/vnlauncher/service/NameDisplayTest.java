package com.vnlauncher.service;

import com.vnlauncher.model.NamePreference;
import com.vnlauncher.model.VisualNovel;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NameDisplayTest {

    private static VisualNovel vn(String title, String altTitle, String titleEn) {
        return new VisualNovel("v810", title, altTitle, null, null, null, null, null, null, List.of(),
                titleEn, List.of(), true);
    }

    private final VisualNovel kara = vn("Kara no Shoujo", "殻ノ少女", "Kara no Shojo");

    private static NameDisplay with(NamePreference preference) {
        NameDisplay names = new NameDisplay();
        names.setPreference(preference);
        return names;
    }

    @Test
    void romanizedIsTheDefaultAndShowsTheOriginalBelow() {
        NameDisplay names = new NameDisplay();

        assertEquals(NamePreference.ROMANIZED, names.preference());
        assertEquals("Kara no Shoujo", names.title(kara));
        assertEquals("殻ノ少女", names.subtitle(kara));
    }

    @Test
    void originalShowsTheOriginalAndTheRomanizedBelow() {
        NameDisplay names = with(NamePreference.ORIGINAL);

        assertEquals("殻ノ少女", names.title(kara));
        assertEquals("Kara no Shoujo", names.subtitle(kara));
    }

    @Test
    void localizedShowsTheOfficialEnglishTitleAndTheOriginalBelow() {
        NameDisplay names = with(NamePreference.LOCALIZED);

        assertEquals("Kara no Shojo", names.title(kara));
        assertEquals("殻ノ少女", names.subtitle(kara));
    }

    @Test
    void whenThereIsNoSuchNameTheRomanizedOneIsUsed() {
        VisualNovel onlyJapanese = vn("Cartagra", "カルタグラ", null);
        VisualNovel english = vn("Fate/stay night", null, null);   // el original ya es el título (letras latinas)

        assertEquals("Cartagra", with(NamePreference.LOCALIZED).title(onlyJapanese));
        assertEquals("Cartagra", with(NamePreference.ORIGINAL).title(vn("Cartagra", "  ", null)), "En blanco");
        assertEquals("Fate/stay night", with(NamePreference.ORIGINAL).title(english));
        assertEquals("Fate/stay night", with(NamePreference.LOCALIZED).title(english));
    }

    @Test
    void theOtherNameIsNullWhenThereIsNoneOrItIsTheSame() {
        VisualNovel english = vn("Fate/stay night", null, null);
        VisualNovel sameEverywhere = vn("CLANNAD", "CLANNAD", "CLANNAD");

        assertNull(with(NamePreference.ROMANIZED).subtitle(english), "Sin original");
        assertNull(with(NamePreference.ORIGINAL).subtitle(english), "Con «Original» y sin original, no se repite el romanizado");
        assertNull(with(NamePreference.LOCALIZED).subtitle(english));
        assertNull(with(NamePreference.ROMANIZED).subtitle(sameEverywhere), "Igual que el que se ve");
        assertNull(with(NamePreference.ORIGINAL).subtitle(sameEverywhere));
    }

    @Test
    void theSettingIsReadFromItsStoredValueAndUnknownOnesAreRomanized() {
        assertEquals(NamePreference.ORIGINAL, NamePreference.fromSetting("original"));
        assertEquals(NamePreference.LOCALIZED, NamePreference.fromSetting("localizado"));
        assertEquals(NamePreference.ROMANIZED, NamePreference.fromSetting("romanizado"));
        assertEquals(NamePreference.ROMANIZED, NamePreference.fromSetting(null));
        assertEquals(NamePreference.ROMANIZED, NamePreference.fromSetting("japonés-futuro"));
    }
}
