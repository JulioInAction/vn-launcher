package com.vnlauncher.model;

import com.vnlauncher.util.Messages;
import java.util.Arrays;
import java.util.Optional;

/**
 * Los 8 colores que puede tener una estantería (docs/design/mockups/shelf-dialog-*.png).
 * En la base de datos se guarda la clave («rosa»); en la interfaz se pinta con la clase CSS
 * {@code shelf-rosa}, que usa el color -vn-shelf-rosa del tema.
 */
public enum ShelfColor {
    PINK("rosa", Messages.text("shelfcolor.rosa")),
    BLUE("azul", Messages.text("shelfcolor.azul")),
    ORANGE("naranja", Messages.text("shelfcolor.naranja")),
    GREEN("verde", Messages.text("shelfcolor.verde")),
    PURPLE("morado", Messages.text("shelfcolor.morado")),
    TEAL("turquesa", Messages.text("shelfcolor.turquesa")),
    GREY("gris", Messages.text("shelfcolor.gris")),
    CORAL("coral", Messages.text("shelfcolor.coral"));

    private final String key;
    private final String label;

    ShelfColor(String key, String label) {
        this.key = key;
        this.label = label;
    }

    /** Lo que se guarda en shelf.color. */
    public String key() {
        return key;
    }

    /** Para el tooltip de cada muestra de color. */
    public String label() {
        return label;
    }

    /** Clase CSS del cuadradito de color: «shelf-rosa». */
    public String styleClass() {
        return "shelf-" + key;
    }

    public static Optional<ShelfColor> fromKey(String key) {
        return Arrays.stream(values()).filter(c -> c.key.equals(key)).findFirst();
    }
}
