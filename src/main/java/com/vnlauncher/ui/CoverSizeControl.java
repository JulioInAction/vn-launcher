package com.vnlauncher.ui;

import com.vnlauncher.service.CoverSize;
import com.vnlauncher.util.Messages;
import javafx.application.Platform;
import javafx.beans.property.DoubleProperty;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Slider;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;

import java.util.Locale;

/**
 * El deslizador del tamaño de las portadas: una cápsula con borde, una lupa «−», la pista con su
 * tirador y una lupa «+» (library-*.png). Las lupas son botones: cada clic mueve un salto.
 *
 * <p>Está enlazado de los dos lados con {@code width}: mover el deslizador cambia el ancho de las
 * portadas y cambiarlo desde otro sitio (Ctrl + rueda, Ctrl + 0) lo mueve a él.
 */
final class CoverSizeControl extends HBox {

    private static final String TOOLTIP = Messages.text("coversize.tooltip");
    private static final String SMALLER = Messages.text("coversize.smaller");
    private static final String BIGGER = Messages.text("coversize.bigger");

    private final Slider slider = new Slider(CoverSize.MIN, CoverSize.MAX, CoverSize.DEFAULT);

    CoverSizeControl(DoubleProperty width) {
        super(10);
        getStyleClass().add("cover-size-box");
        setAlignment(Pos.CENTER);

        slider.getStyleClass().add("cover-size-slider");
        // Saltos de 1 px: nada de anchos con decimales (las portadas se verían borrosas)
        slider.setMajorTickUnit(1);
        slider.setMinorTickCount(0);
        slider.setSnapToTicks(true);
        slider.setBlockIncrement(CoverSize.STEP);
        slider.setPrefWidth(110);
        slider.setMinWidth(110);
        slider.valueProperty().bindBidirectional(width);

        getChildren().addAll(stepButton(Icons.zoomOut(), SMALLER, width, -1), slider,
                stepButton(Icons.zoomIn(), BIGGER, width, 1));
        Tooltip.install(this, new Tooltip(TOOLTIP));

        // La parte de la pista hasta el tirador va en rosa: JavaFX no la pinta, se hace con un degradado
        slider.valueProperty().addListener((obs, was, now) -> paintTrack());
        slider.skinProperty().addListener((obs, was, now) -> Platform.runLater(this::paintTrack));
        slider.widthProperty().addListener((obs, was, now) -> paintTrack());
    }

    private static Node stepButton(Node icon, String tooltip, DoubleProperty width, int notches) {
        Button button = new Button(null, icon);
        button.getStyleClass().add("cover-size-step");
        button.setTooltip(new Tooltip(tooltip));
        button.setOnAction(event -> width.set(CoverSize.step(width.get(), notches)));
        return button;
    }

    private void paintTrack() {
        Node track = slider.lookup(".track");
        if (track == null) {
            return;
        }
        double percent = (slider.getValue() - slider.getMin()) / (slider.getMax() - slider.getMin()) * 100;
        track.setStyle(String.format(Locale.ROOT,
                "-fx-background-color: linear-gradient(to right, -vn-accent 0%%, -vn-accent %.2f%%, "
                        + "-vn-border2 %.2f%%, -vn-border2 100%%);", percent, percent));
    }
}
