package com.vnlauncher.app;

import com.vnlauncher.model.Language;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Locale;

/**
 * Qué idioma usar al arrancar: el guardado en Ajustes (clave {@code language} de la tabla setting) o, si no hay
 * ninguno, el del sistema. Se lee directamente de la base de datos, ANTES de abrirla de verdad y de crear
 * ninguna pantalla, porque los textos se resuelven al cargar cada clase.
 */
final class LanguageChoice {

    private static final System.Logger LOG = System.getLogger(LanguageChoice.class.getName());
    static final String SETTING = "language";

    private LanguageChoice() {
    }

    /**
     * @param database el archivo library.db; puede no existir todavía (primera vez) o no ser legible
     * @param system   el idioma del sistema
     */
    static Language read(Path database, Locale system) {
        Language chosen = null;
        if (Files.isRegularFile(database)) {
            try (Connection conn = DriverManager.getConnection("jdbc:sqlite:" + database.toAbsolutePath());
                 PreparedStatement ps = conn.prepareStatement("SELECT value FROM setting WHERE key = ?")) {
                ps.setString(1, SETTING);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        chosen = Language.fromSetting(rs.getString(1));
                    }
                }
            } catch (SQLException e) {
                // Una base sin tabla de ajustes (nueva o rota) no tiene idioma elegido: el del sistema
                LOG.log(System.Logger.Level.INFO, "No se pudo leer el idioma guardado: {0}", e.getMessage());
            }
        }
        return chosen != null ? chosen : Language.ofSystem(system);
    }
}
