package com.vnlauncher.ui;

import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.skin.ScrollPaneSkin;

/**
 * Skin de ScrollPane que mantiene el texto nítido (suavizado LCD).
 */
public class SharpScrollPaneSkin extends ScrollPaneSkin {

    public SharpScrollPaneSkin(ScrollPane control) {
        super(control);
        // El viewport es un hijo del skin con la clase CSS "viewport"
        for (Node child : getChildren()) {
            if (child.getStyleClass().contains("viewport")) {
                child.setCache(false);
            }
        }
        BetterScroll.install(control);
    }
}
