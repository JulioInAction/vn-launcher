package com.vnlauncher.app;

import com.vnlauncher.db.Database;
import com.vnlauncher.db.repo.SettingsRepository;
import com.vnlauncher.model.Language;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

class LanguageChoiceTest {

    @TempDir
    Path tempDir;

    private Path databaseWith(String language) throws Exception {
        Path file = tempDir.resolve("library.db");
        Database db = new Database(file);
        db.migrate();
        if (language != null) {
            new SettingsRepository(db).put("language", language);
        }
        return file;
    }

    @Test
    void theSavedLanguageWinsOverTheSystemOne() throws Exception {
        assertEquals(Language.ENGLISH, LanguageChoice.read(databaseWith("en"), Locale.of("es", "ES")));
    }

    @Test
    void spanishSavedOnAnEnglishSystemStaysSpanish() throws Exception {
        assertEquals(Language.SPANISH, LanguageChoice.read(databaseWith("es"), Locale.US));
    }

    @Test
    void withoutASavedLanguageTheSystemOneIsUsed() throws Exception {
        Path file = databaseWith(null);

        assertEquals(Language.ENGLISH, LanguageChoice.read(file, Locale.US));
        assertEquals(Language.SPANISH, LanguageChoice.read(file, Locale.of("es", "ES")));
        assertEquals(Language.SPANISH, LanguageChoice.read(file, Locale.GERMAN), "Otro idioma: español");
    }

    @Test
    void anUnknownSavedValueFallsBackToTheSystemLanguage() throws Exception {
        assertEquals(Language.ENGLISH, LanguageChoice.read(databaseWith("klingon"), Locale.ENGLISH));
    }

    @Test
    void aMissingOrBrokenDatabaseDoesNotFailNorCreateAnything() throws Exception {
        Path missing = tempDir.resolve("no-existe.db");
        assertEquals(Language.ENGLISH, LanguageChoice.read(missing, Locale.ENGLISH));
        assertFalse(Files.exists(missing), "No se crea la base solo por mirar el idioma");

        Path broken = Files.writeString(tempDir.resolve("rota.db"), "esto no es SQLite");
        assertEquals(Language.SPANISH, LanguageChoice.read(broken, Locale.of("es")));
    }
}
