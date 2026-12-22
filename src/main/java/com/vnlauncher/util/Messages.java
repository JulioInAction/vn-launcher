package com.vnlauncher.util;

import com.vnlauncher.model.Language;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.PropertyResourceBundle;
import java.util.ResourceBundle;

/**
 * Los textos de la interfaz, en el idioma elegido ({@code i18n/messages_es.properties} y
 * {@code messages_en.properties}, en UTF-8).
 *
 * <p><b>El idioma se fija una sola vez, al arrancar</b> ({@link #use}), antes de crear ninguna pantalla;
 * cambiarlo en Ajustes reinicia la app. Por eso las constantes de las pantallas pueden ser
 * {@code static final String X = Messages.text("clave")}: se resuelven al cargar la clase, ya con el idioma puesto.
 * La única clase que se carga antes es {@code Main}, que no guarda textos en constantes.
 *
 * <p>Los textos son plantillas completas (con {@code %s} para {@code String.format} o {@code {0}} para
 * {@code MessageFormat}, según las use quien las pide): nunca frases partidas en trozos. Una clave que
 * falta no revienta: se ve como {@code !clave!} y queda en el registro. Un test comprueba que los dos idiomas
 * tienen las mismas claves.
 *
 * <p>Los mensajes del registro de errores ({@code logs/}) no pasan por aquí: se quedan en español.
 */
public final class Messages {

    private static final System.Logger LOG = System.getLogger(Messages.class.getName());
    private static final String BASE = "/com/vnlauncher/i18n/messages_";

    private static volatile Language language = Language.SPANISH;
    private static volatile ResourceBundle bundle = load(Language.SPANISH);

    private Messages() {
    }

    /** Pone el idioma de toda la app. Llamar una vez, al arrancar y antes de cargar ninguna pantalla. */
    public static void use(Language chosen) {
        language = chosen;
        bundle = load(chosen);
    }

    public static Language language() {
        return language;
    }

    /** Los textos en el idioma actual (también para {@code %clave} en los FXML). */
    public static ResourceBundle bundle() {
        return bundle;
    }

    /** El texto de {@code key}: una plantilla, sin rellenar. */
    public static String text(String key) {
        return text(bundle, key);
    }

    /** {@code String.format} con la plantilla de {@code key}. */
    public static String format(String key, Object... args) {
        return String.format(text(key), args);
    }

    /** Los textos de un idioma concreto (para los tests y para leer el otro idioma). */
    public static ResourceBundle bundleOf(Language which) {
        return load(which);
    }

    static String text(ResourceBundle from, String key) {
        if (from.containsKey(key)) {
            return from.getString(key);
        }
        LOG.log(System.Logger.Level.WARNING, "Falta el texto «{0}»", key);
        return "!" + key + "!";
    }

    private static ResourceBundle load(Language which) {
        String path = BASE + which.code() + ".properties";
        try (InputStream in = Messages.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("No se encuentra " + path);
            }
            return new PropertyResourceBundle(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer " + path, e);
        }
    }
}
