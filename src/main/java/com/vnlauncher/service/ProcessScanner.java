package com.vnlauncher.service;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;

/**
 * Responde a "¿hay algún proceso abierto cuyo ejecutable esté dentro de esta carpeta?".
 *
 * <p>Muchos juegos (y Locale Emulator) arrancan un proceso, este lanza otro y se cierra. Vigilando
 * solo el que arrancamos nosotros, la sesión terminaría a los dos segundos.
 */
@FunctionalInterface
public interface ProcessScanner {

    boolean anyRunningIn(Path directory);

    /** Implementación real. */
    static ProcessScanner system() {
        boolean windows = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win");
        return directory -> {
            String dir = normalize(directory.toAbsolutePath().toString(), windows);
            String prefix = dir.endsWith("/") ? dir : dir + "/";
            // command() puede faltar, p. ej. en procesos de otros usuarios
            return ProcessHandle.allProcesses()
                    .map(p -> p.info().command())
                    .flatMap(Optional::stream)
                    .map(cmd -> normalize(cmd, windows))
                    .anyMatch(cmd -> cmd.startsWith(prefix));
        };
    }

    /**
     * Para comparar rutas: barras "/" siempre y, en Windows, minúsculas (en Windows
     * "C:\Juegos" y "c:\juegos" son la misma carpeta).
     */
    static String normalize(String path, boolean windows) {
        String p = path.replace('\\', '/');
        return windows ? p.toLowerCase(Locale.ROOT) : p;
    }
}
