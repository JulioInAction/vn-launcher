package com.vnlauncher.model;

import java.nio.file.Path;
import java.util.List;

/**
 * Un juego encontrado al escanear una carpeta: la carpeta que lo contiene y el {@code .exe} que se propone para
 * lanzarlo.
 *
 * @param folder      la carpeta del juego
 * @param exe         el ejecutable propuesto (el más probable de los que hay)
 * @param otherExes   los demás ejecutables de la carpeta que no se han descartado, por si el propuesto no es el bueno
 */
public record GameFolder(Path folder, Path exe, List<Path> otherExes) {

    public GameFolder {
        otherExes = List.copyOf(otherExes);
    }

    /** El nombre de la carpeta (de él sale lo que se busca en VNDB). */
    public String name() {
        Path name = folder.getFileName();
        return name == null ? folder.toString() : name.toString();
    }
}
