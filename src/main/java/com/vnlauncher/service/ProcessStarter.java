package com.vnlauncher.service;

import java.io.IOException;
import java.lang.ProcessBuilder.Redirect;
import java.nio.file.Path;
import java.util.List;

/**
 * Arranca un comando en una carpeta. Los tests usan uno falso que no lanza nada.
 */
@FunctionalInterface
public interface ProcessStarter {

    Process start(List<String> command, Path workingDirectory) throws IOException;

    /** Implementación real. */
    static ProcessStarter system() {
        return (command, workingDirectory) -> new ProcessBuilder(command)
                // El directorio de trabajo del juego: muchos juegos buscan sus datos con rutas
                // relativas ("data/scenario.dat") y fallan si se lanzan desde otra carpeta.
                .directory(workingDirectory.toFile())
                // Si nadie lee la salida, la tubería se llena y el juego se queda bloqueado: se descarta.
                .redirectOutput(Redirect.DISCARD)
                .redirectError(Redirect.DISCARD)
                .start();
    }
}
