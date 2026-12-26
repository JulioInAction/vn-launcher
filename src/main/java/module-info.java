module com.vnlauncher {
    requires javafx.controls;
    requires javafx.fxml;

    // java.util.logging: el registro de errores en logs/ (LogSetup). Los System.Logger de la app
    // escriben en él automáticamente cuando este módulo está presente.
    requires java.logging;

    requires java.sql;
    // Módulo automático (el driver no trae module-info): DriverManager lo busca en el module path
    requires org.xerial.sqlitejdbc;

    requires java.net.http;
    requires com.fasterxml.jackson.databind;

    // JavaFX crea la clase Application por reflexión: necesita ver el paquete.
    exports com.vnlauncher.app to javafx.graphics;

    // FXMLLoader rellena los campos @FXML por reflexión
    opens com.vnlauncher.ui to javafx.fxml;
    // styles.css pide un skin propio (-fx-skin: SharpScrollPaneSkin) y javafx.controls lo crea por
    // reflexión: necesita ver el paquete.
    exports com.vnlauncher.ui to javafx.controls;

    // Jackson también usa reflexión para leer/crear los records de los DTO y el manifest.json de
    // los perfiles exportados (model.ProfileManifest).
    opens com.vnlauncher.api.dto to com.fasterxml.jackson.databind;
    opens com.vnlauncher.model to com.fasterxml.jackson.databind;
}
