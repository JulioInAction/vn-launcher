package com.vnlauncher.util;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Para que no vuelvan a colarse textos sueltos en español en las pantallas: busca en {@code ui/} y {@code model/}
 * cadenas con letras o signos españoles (á é í ó ú ñ ü ¿ ¡ « ») que no pasen por {@link Messages}. Lo que se
 * permite aquí es a propósito (el registro de errores se queda en español, y el nombre de cada idioma va en su
 * propio idioma).
 */
class NoHardcodedTextTest {

    private static final Pattern LITERAL = Pattern.compile("\"((?:[^\"\\\\]++|\\\\.)*+)\"");
    private static final Pattern SPANISH = Pattern.compile("[áéíóúñüÁÉÍÓÚÑ¿¡«»]");

    /** archivo → lo que se permite que lleve un literal en español (el registro, los nombres de idioma...). */
    private static final Set<String> ALLOWED = Set.of(
            "ErrorReporter.java: Error no capturado en el hilo %s",   // va al registro, que se queda en español
            "Language.java: Español",                                   // cada idioma se llama en su idioma
            "DebugFailures.java: Fallo de prueba (%s=%s)");             // solo con -Dvnlauncher.debug.fallo (pruebas)

    @Test
    void screensAndModelsHaveNoSpanishTextOutsideTheBundles() throws IOException {
        List<String> found = new ArrayList<>();
        for (String folder : List.of("ui", "model")) {
            Path dir = Path.of("src/main/java/com/vnlauncher", folder);
            try (Stream<Path> files = Files.list(dir)) {
                for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                    scan(file, found);
                }
            }
        }
        assertEquals(List.of(), found, "Textos en español que no pasan por Messages (usa Messages.text y añade la clave "
                + "a messages_es.properties y messages_en.properties)");
    }

    private static void scan(Path file, List<String> found) throws IOException {
        String source = Files.readString(file);
        // Sin comentarios (los hay con tildes de sobra)
        source = source.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("//[^\\n]*", "");
        // Los mensajes del registro se quedan en español
        source = source.replaceAll("(?s)LOG\\.log\\(.*?\\);", "");
        Matcher m = LITERAL.matcher(source);
        while (m.find()) {
            String text = m.group(1);
            String name = file.getFileName().toString();
            if (SPANISH.matcher(text).find() && !ALLOWED.contains(name + ": " + text)) {
                found.add(name + ": " + text);
            }
        }
    }
}
