package com.vnlauncher.util;

import com.vnlauncher.model.Language;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.MessageFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.IllegalFormatException;
import java.util.List;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class MessagesTest {

    private static final ResourceBundle ES = Messages.bundleOf(Language.SPANISH);
    private static final ResourceBundle EN = Messages.bundleOf(Language.ENGLISH);

    private static Set<String> keys(ResourceBundle bundle) {
        return new TreeSet<>(bundle.keySet());
    }

    @Test
    void bothLanguagesHaveExactlyTheSameKeys() {
        Set<String> onlySpanish = keys(ES);
        onlySpanish.removeAll(EN.keySet());
        Set<String> onlyEnglish = keys(EN);
        onlyEnglish.removeAll(ES.keySet());

        assertEquals(Set.of(), onlySpanish, "Claves sin traducir al inglés");
        assertEquals(Set.of(), onlyEnglish, "Claves que sobran en inglés");
        assertFalse(ES.keySet().isEmpty());
    }

    @Test
    void noTextIsEmptyOrAMissingKeyMarker() {
        for (Language language : Language.values()) {
            ResourceBundle bundle = Messages.bundleOf(language);
            for (String key : bundle.keySet()) {
                String value = bundle.getString(key);
                assertFalse(value.isBlank(), language + ": " + key + " está vacío");
                assertFalse(value.startsWith("!") && value.endsWith("!"), language + ": " + key);
            }
        }
    }

    /** Argumentos de muestra para un patrón de {@code String.format}, según sus conversiones (%d, %s, %.1f...). */
    private static Object[] sampleArgs(String template) {
        List<Object> args = new ArrayList<>();
        Matcher m = Pattern.compile("%(\\d+\\$)?[-#+ 0,(]*\\d*(\\.\\d+)?([a-zA-Z%])").matcher(template);
        while (m.find()) {
            char conversion = m.group(3).charAt(0);
            if (conversion == '%' || conversion == 'n') {
                continue;
            }
            args.add(switch (conversion) {
                case 'd' -> 3L;
                case 'f' -> 1.5;
                default -> "x";
            });
        }
        return args.toArray();
    }

    @Test
    void everyTemplateFormatsWithoutErrorInBothLanguages() {
        for (Language language : Language.values()) {
            ResourceBundle bundle = Messages.bundleOf(language);
            for (String key : bundle.keySet()) {
                String template = bundle.getString(key);
                String where = language + ": " + key + " = " + template;
                try {
                    if (template.contains("{0")) {
                        // MessageFormat; las de «choice» con 0, 1 y 2
                        for (int n : new int[]{0, 1, 2}) {
                            assertNotNull(MessageFormat.format(template, n, "x", "y"), where);
                        }
                    } else {
                        assertNotNull(String.format(template, sampleArgs(template)), where);
                    }
                } catch (IllegalArgumentException e) { // también IllegalFormatException
                    fail(where + " → " + e.getMessage());
                }
            }
        }
    }

    @Test
    void apostrophesInMessageFormatPatternsAreDoubled() {
        // En MessageFormat una « ' » sola abre un literal y se «come» el texto: hay que escribir «''»
        Pattern lone = Pattern.compile("(?<!')'(?!')");
        for (Language language : Language.values()) {
            ResourceBundle bundle = Messages.bundleOf(language);
            for (String key : bundle.keySet()) {
                String template = bundle.getString(key);
                if (template.contains("{0")) {
                    assertFalse(lone.matcher(template).find(), language + ": " + key + " tiene un apóstrofo sin doblar");
                }
            }
        }
    }

    @Test
    void everyKeyUsedInTheFxmlFilesExistsInBothLanguages() throws IOException {
        Path views = Path.of("src/main/resources/com/vnlauncher/ui");
        Pattern reference = Pattern.compile("=\"%([A-Za-z0-9_.\\-]+)\"");
        int found = 0;
        try (Stream<Path> files = Files.list(views)) {
            for (Path fxml : files.filter(f -> f.toString().endsWith(".fxml")).toList()) {
                Matcher m = reference.matcher(Files.readString(fxml));
                while (m.find()) {
                    found++;
                    assertTrue(ES.containsKey(m.group(1)), fxml.getFileName() + ": falta en español " + m.group(1));
                    assertTrue(EN.containsKey(m.group(1)), fxml.getFileName() + ": falta en inglés " + m.group(1));
                }
            }
        }
        assertTrue(found > 0, "Los FXML usan %clave");
    }

    @Test
    void theDatePatternsWorkAndLookRightInEachLanguage() {
        LocalDateTime time = LocalDateTime.of(2026, 12, 22, 18, 55);

        DateTimeFormatter es = DateTimeFormatter.ofPattern(ES.getString("format.date_time"), Language.SPANISH.formatLocale());
        DateTimeFormatter en = DateTimeFormatter.ofPattern(EN.getString("format.date_time"), Language.ENGLISH.formatLocale());

        assertEquals("22/12/2026, 18:55", es.format(time));
        assertEquals("Dec 22, 2026, 6:55 PM", en.format(time));
        assertEquals("6:55 PM", DateTimeFormatter.ofPattern(EN.getString("format.time"), Language.ENGLISH.formatLocale())
                .format(time));
        assertEquals("Dec 22, 2026", DateTimeFormatter.ofPattern(EN.getString("format.date"), Language.ENGLISH.formatLocale())
                .format(time));
    }

    @Test
    void aMissingKeyDoesNotBreakAnythingAndShowsItsName() {
        assertEquals("!no.existe!", Messages.text("no.existe"));
    }

    @Test
    void theLanguageIsChosenFromTheSettingOrTheSystem() {
        assertEquals(Language.ENGLISH, Language.ofSystem(java.util.Locale.ENGLISH));
        assertEquals(Language.ENGLISH, Language.ofSystem(java.util.Locale.US));
        assertEquals(Language.SPANISH, Language.ofSystem(java.util.Locale.of("es", "ES")));
        assertEquals(Language.SPANISH, Language.ofSystem(java.util.Locale.FRENCH), "Otro idioma: español");
        assertEquals(Language.ENGLISH, Language.fromSetting("en"));
        assertEquals(Language.SPANISH, Language.fromSetting("es"));
        assertNull(Language.fromSetting("fr"));
        assertNull(Language.fromSetting(null));
    }

    @Test
    void numbersAndTimesFollowTheLanguage() {
        // Formats guarda sus formatos al cargarse: si lo hiciera ahora, se quedaría en inglés para los demás tests
        Formats.DATE.toString();
        Messages.use(Language.ENGLISH);
        try {
            assertEquals("2.4 MB", Formats.fileSize(2_516_582));
            assertEquals("1,500", VnFacts.thousands(1500));
            assertEquals("8.1 · 5,944 votes", VnFacts.rating(81.0, 5944));
            assertEquals("about 51 h", VnFacts.length(3060, 100));
            assertEquals("Japanese, English, Spanish, French and 1 more",
                    VnFacts.languages(List.of("ja", "en", "es", "fr", "de"), "ja"));
            assertEquals("3 h 20 min", PlayTime.format(3 * 3600 + 20 * 60));
            assertEquals("Not played", PlayTime.formatShort(10));
            assertEquals("5 min ago", RelativeTime.format(java.time.Instant.parse("2026-12-22T10:00:00Z"),
                    java.time.Instant.parse("2026-12-22T10:05:30Z"), java.time.ZoneOffset.UTC));
            assertEquals("yesterday", RelativeTime.format(java.time.Instant.parse("2026-12-21T09:00:00Z"),
                    java.time.Instant.parse("2026-12-22T10:05:30Z"), java.time.ZoneOffset.UTC));
            assertEquals("Finished", VnFacts.devStatus(0));
            assertEquals("Windows, Web browser", VnFacts.platforms(List.of("win", "web")));
        } finally {
            Messages.use(Language.SPANISH);
        }
        assertEquals("2,4 MB", Formats.fileSize(2_516_582), "De vuelta al español");
        assertEquals("1.500", VnFacts.thousands(1500));
    }
}
