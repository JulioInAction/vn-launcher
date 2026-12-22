package com.vnlauncher.service;

/**
 * El tamaño de las portadas de la biblioteca: el ancho en píxeles (el alto sale de él, en
 * proporción 2:3), sus límites y los saltos de la rueda del ratón. Sin interfaz, para poder
 * probarlo.
 */
public final class CoverSize {

    public static final int MIN = 120;
    public static final int MAX = 260;
    /** El de siempre (hasta la 1.0.1 era fijo). */
    public static final int DEFAULT = 176;
    /** Lo que cambia cada «muesca» de Ctrl + rueda o cada clic en las lupas. */
    public static final int STEP = 8;

    private static final double RATIO = 1.5;

    private CoverSize() {
    }

    /** Redondea a píxeles enteros y lo deja entre {@link #MIN} y {@link #MAX}. */
    public static int clamp(double width) {
        return (int) Math.max(MIN, Math.min(MAX, Math.round(width)));
    }

    /** El alto de una portada de ese ancho (2:3), en píxeles enteros. */
    public static int height(double width) {
        return (int) Math.round(width * RATIO);
    }

    /** Sube (notches > 0) o baja (< 0) {@code notches} saltos, sin salirse de los límites. */
    public static int step(double current, int notches) {
        return clamp(current + (long) notches * STEP);
    }

    /**
     * El ajuste guardado → ancho. Si falta, no es un número entero o está fuera de los límites
     * (un perfil de otra versión, un archivo tocado a mano), el de por defecto.
     */
    public static int parse(String setting) {
        if (setting == null) {
            return DEFAULT;
        }
        try {
            int width = Integer.parseInt(setting.strip());
            return width >= MIN && width <= MAX ? width : DEFAULT;
        } catch (NumberFormatException e) {
            return DEFAULT;
        }
    }

    /**
     * Convierte lo que da la rueda en muesquitas. Una rueda normal manda 40 por muesca; un panel táctil
     * manda muchos valores pequeños, que aquí se acumulan hasta sumar una muesca entera.
     */
    public static final class Wheel {
        /** Lo que manda JavaFX por cada muesca de una rueda de ratón. */
        static final double NOTCH = 40;

        private double pending;

        /** @return las muescas enteras que se han completado: positivas hacia arriba (más grande), negativas hacia abajo */
        public int add(double deltaY) {
            pending += deltaY;
            int notches = (int) (pending / NOTCH); // se trunca hacia 0: lo que sobra queda para la próxima
            pending -= notches * NOTCH;
            return notches;
        }

        /** Al soltar Ctrl: lo que quedó a medias no cuenta para la próxima vez. */
        public void reset() {
            pending = 0;
        }
    }
}
