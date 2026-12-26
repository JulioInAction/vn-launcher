package com.vnlauncher.ui;

import com.vnlauncher.util.Messages;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;

/** Utilidad para cargar vistas FXML con un controlador que hemos creado nosotros. */
public final class Views {

    private Views() {
    }

    /**
     * Carga un FXML de este paquete usando el controlador indicado.
     *
     * <p>Los controladores reciben sus servicios por constructor, así que FXMLLoader no puede crearlos.
     */
    public static Parent load(String fxml, Object controller) {
        URL url = Views.class.getResource(fxml);
        if (url == null) {
            throw new IllegalArgumentException("No existe la vista " + fxml);
        }
        FXMLLoader loader = new FXMLLoader(url);
        loader.setControllerFactory(type -> controller);
        loader.setResources(Messages.bundle()); // %clave en los FXML
        try {
            return loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException("Error cargando " + fxml, e);
        }
    }
}
