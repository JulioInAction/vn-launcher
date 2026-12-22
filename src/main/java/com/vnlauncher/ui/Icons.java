package com.vnlauncher.ui;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.layout.HBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.SVGPath;

import java.util.Locale;

/** Iconos dibujados en código (sin imágenes ni fuentes de iconos), con el color del tema. */
final class Icons {

    /** Engranaje de 20 px: 8 dientes y el agujero del centro, con trazo. */
    private static final String GEAR = gearPath(8, 12, 12, 9.5, 7.2, 3);
    /** Cuerpo del lápiz (con la punta) y la raya de la goma. */
    private static final String PENCIL = "M15.6 4.4 A2.1 2.1 0 0 1 18.6 7.4 L8.2 17.8 L4 19 L5.2 14.8 Z M14 6 L17 9";

    private Icons() {
    }

    /** «Opciones del juego». */
    static Node gear() {
        SVGPath gear = new SVGPath();
        gear.setContent(GEAR);
        gear.getStyleClass().add("icon-stroke");
        return gear;
    }

    /**
     * Lápiz («Editar»), con trazo como el engranaje: el cuerpo inclinado con la punta abajo a la
     * izquierda y una raya donde empieza la goma. Caja de 24 × 24, unos 17 px de lado a lado.
     */
    static Node pencil() {
        SVGPath pencil = new SVGPath();
        pencil.setContent(PENCIL);
        pencil.getStyleClass().add("icon-stroke");
        return pencil;
    }

    /**
     * «+» de 12 px dibujado con dos trazos. Un «+» de texto no sirve en un botón redondo: la fuente
     * lo coloca según la línea base del texto y queda más bajo que el centro.
     */
    static Node plus() {
        return glyph("M6 0V12 M0 6H12");
    }

    /** «✕» de 10 px (cerrar, quitar un filtro o una estantería, «no se encuentra»). */
    static Node close() {
        return glyph("M1 1L9 9 M9 1L1 9");
    }

    /** «✓» de 12 px (hecho, copiado, «en tu biblioteca»). */
    static Node check() {
        return glyph("M1 6.5L4.5 10L11 2");
    }

    /** «‹» de 8 × 12 px, para volver atrás. */
    static Node chevronLeft() {
        return glyph("M7 1L2 6L7 11");
    }

    /** Flecha hacia arriba, de 12 px («Subir»). */
    static Node arrowUp() {
        return glyph("M6 11V1 M2 5L6 1L10 5");
    }

    /** Flecha hacia abajo, de 12 px («Bajar»). */
    static Node arrowDown() {
        return glyph("M6 1V11 M2 7L6 11L10 7");
    }

    /** Lupa con «−» de 16 px (portadas más pequeñas). */
    static Node zoomOut() {
        return thinGlyph("M7 1.5A5.5 5.5 0 1 0 7.01 1.5Z M11 11L14.5 14.5 M4.8 7H9.2");
    }

    /** Lupa con «+» de 16 px (portadas más grandes). */
    static Node zoomIn() {
        return thinGlyph("M7 1.5A5.5 5.5 0 1 0 7.01 1.5Z M11 11L14.5 14.5 M4.8 7H9.2 M7 4.8V9.2");
    }

    /** Triángulo de «Jugar», de 12 px, relleno y con las esquinas redondeadas. */
    static Node play() {
        SVGPath play = new SVGPath();
        play.setContent("M2.5 1.2L10.5 6L2.5 10.8Z");
        play.getStyleClass().add("icon-glyph-fill");
        return play;
    }

    /** Como {@link #glyph} pero con un trazo más fino, para los iconos de 16 px con detalle. */
    private static Node thinGlyph(String content) {
        Node glyph = glyph(content);
        glyph.getStyleClass().add("icon-thin");
        return glyph;
    }

    /** Un icono de trazo fino, redondeado, del color {@code -vn-icon} del botón o la etiqueta que lo lleva. */
    private static Node glyph(String content) {
        SVGPath glyph = new SVGPath();
        glyph.setContent(content);
        glyph.getStyleClass().add("icon-glyph");
        return glyph;
    }

    /** «i» dentro de un círculo, de 16 px (avisos suaves como «No está en tu biblioteca»). */
    static Node info() {
        SVGPath info = new SVGPath();
        info.setContent("M8 1.5A6.5 6.5 0 1 0 8.01 1.5Z M8 7V11.2 M8 4.6V4.8");
        info.getStyleClass().add("icon-info");
        return info;
    }

    /** Ojo abierto, de 16 px: las imágenes sensibles se ven. */
    static Node eye() {
        return eyePath(false);
    }

    /** Ojo tachado, de 16 px: las imágenes sensibles están difuminadas. */
    static Node eyeOff() {
        return eyePath(true);
    }

    private static Node eyePath(boolean crossed) {
        SVGPath eye = new SVGPath();
        eye.setContent("M1 8C3 4.2 5.4 2.6 8 2.6S13 4.2 15 8C13 11.8 10.6 13.4 8 13.4S3 11.8 1 8Z "
                + "M8 5.6A2.4 2.4 0 1 0 8.01 5.6Z" + (crossed ? " M2.5 2.5L13.5 13.5" : ""));
        eye.getStyleClass().add("icon-stroke");
        return eye;
    }

    /** Enlace externo («abre en el navegador»), de 16 px: una caja abierta y una flecha que sale. */
    static Node externalLink() {
        SVGPath link = new SVGPath();
        link.setContent("M6.5 3H4A1.5 1.5 0 0 0 2.5 4.5V12A1.5 1.5 0 0 0 4 13.5H11.5A1.5 1.5 0 0 0 13 12V9.5 "
                + "M9.5 2.5H13.5V6.5 M13.5 2.5L7.5 8.5");
        link.getStyleClass().add("icon-link");
        return link;
    }

    /** «⋯» (Más opciones): tres puntos. */
    static Node moreDots() {
        HBox dots = new HBox(4);
        dots.setAlignment(Pos.CENTER);
        for (int i = 0; i < 3; i++) {
            Circle dot = new Circle(2);
            dot.getStyleClass().add("icon-fill");
            dots.getChildren().add(dot);
        }
        return dots;
    }

    /**
     * Trazado de un engranaje centrado en (cx, cy): un polígono que alterna dientes (radio
     * {@code outer}) y huecos (radio {@code inner}), más un círculo de radio {@code hole}. Se
     * calcula con trigonometría en vez de copiar un icono: así es propio y se puede ajustar.
     */
    static String gearPath(int teeth, double cx, double cy, double outer, double inner, double hole) {
        StringBuilder path = new StringBuilder();
        double step = 2 * Math.PI / teeth;
        double toothHalf = step * 0.2;   // la mitad del ancho de la punta del diente
        double flank = step * 0.08;      // los lados del diente, un poco inclinados
        for (int i = 0; i < teeth; i++) {
            double a = i * step - Math.PI / 2;
            point(path, i == 0 ? "M" : "L", cx, cy, inner, a - toothHalf - flank);
            point(path, "L", cx, cy, outer, a - toothHalf);
            point(path, "L", cx, cy, outer, a + toothHalf);
            point(path, "L", cx, cy, inner, a + toothHalf + flank);
        }
        path.append("Z ");
        // Círculo del centro: dos medios arcos
        path.append(String.format(Locale.ROOT, "M%.2f %.2fA%.2f %.2f 0 1 0 %.2f %.2fA%.2f %.2f 0 1 0 %.2f %.2fZ",
                cx - hole, cy, hole, hole, cx + hole, cy, hole, hole, cx - hole, cy));
        return path.toString();
    }

    private static void point(StringBuilder path, String command, double cx, double cy, double r, double angle) {
        path.append(String.format(Locale.ROOT, "%s%.2f %.2f ", command,
                cx + r * Math.cos(angle), cy + r * Math.sin(angle)));
    }
}
