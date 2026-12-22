package com.vnlauncher.ui;

import com.vnlauncher.app.AppContext;
import com.vnlauncher.app.AppInfo;
import com.vnlauncher.service.UpdateInstaller;
import com.vnlauncher.service.UpdateService;
import com.vnlauncher.app.SystemInfo;
import com.vnlauncher.model.BackupInfo;
import com.vnlauncher.model.BlurLevel;
import com.vnlauncher.model.Language;
import com.vnlauncher.model.NamePreference;
import com.vnlauncher.model.ProfilePreview;
import com.vnlauncher.model.Theme;
import com.vnlauncher.service.InvalidDataFileException;
import com.vnlauncher.util.DisplayPaths;
import com.vnlauncher.util.Formats;
import com.vnlauncher.util.Messages;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.stage.FileChooser;
import javafx.util.Duration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.time.ZoneId;
import java.time.Instant;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Pantalla de Ajustes (docs/design/mockups/settings-*.png). Cada cambio se guarda al momento en la
 * tabla setting (no hay botón "Guardar").
 */
public class SettingsController {

    private static final System.Logger LOG = System.getLogger(SettingsController.class.getName());

    /** Lo que se carga en segundo plano al abrir la pantalla. */
    private record Loaded(Optional<Path> lePath, boolean showSpoilers, BlurLevel blur, long cacheBytes,
                          boolean weeklyBackups, List<BackupInfo> backups, NamePreference names) {
    }

    private static final String NO_BACKUPS = Messages.text("settings.no_backups");
    /** «Antes de actualizar a 1.0.0 · 2,4 MB» */
    private static final String BACKUP_DETAILS = "%s · %s";
    private static final String RESTORE = Messages.text("settings.restore");
    private static final String GAME_RUNNING_TITLE = Messages.text("settings.game_running_title");
    private static final String GAME_RUNNING = Messages.text("settings.game_running");
    private static final String CANNOT_RESTORE_TITLE = Messages.text("settings.cannot_restore_title");
    private static final String EXPORT_TITLE = Messages.text("settings.export_title");
    private static final String EXPORT_FILTER = Messages.text("settings.export_filter");
    private static final String EXPORTING = Messages.text("settings.exporting");
    private static final String EXPORT = Messages.text("settings.export");
    private static final String EXPORTED_TITLE = Messages.text("settings.exported_title");
    /** «Se ha guardado en %USERPROFILE%\Documents\vn-launcher-perfil-2026-11-21.zip. …» */
    private static final String EXPORTED = Messages.text("settings.exported");
    private static final String EXPORT_FAILED = Messages.text("settings.export_failed");
    private static final String IMPORT_TITLE = Messages.text("settings.import_title");
    private static final String OPENING = Messages.text("settings.opening");
    private static final String IMPORT = Messages.text("settings.import");
    private static final String CANNOT_IMPORT_TITLE = Messages.text("settings.cannot_import_title");
    private static final String CONFIRM_RESTORE_TITLE = Messages.text("settings.confirm_restore_title");
    /** «… como estaba el 21/11/2026, 10:42 (Semanal). …» */
    private static final String CONFIRM_RESTORE = Messages.text("settings.confirm_restore");
    private static final String CONFIRM_RESTORE_BUTTON = Messages.text("settings.confirm_restore_button");
    private static final String RESTART_MANUALLY_TITLE = Messages.text("settings.restart_manually_title");
    private static final String RESTART_MANUALLY = Messages.text("settings.restart_manually");
    private static final String COPY_SYSTEM_INFO = Messages.text("settings.copy_system_info");
    private static final String COPIED = Messages.text("settings.copied");

    private final AppContext ctx;
    private final ThemeManager themeManager;
    private final Consumer<String> urlOpener;
    private final BooleanSupplier relauncher;
    /** Los botones «Restaurar»: se desactivan todos mientras se prepara una. */
    private final List<Button> restoreButtons = new ArrayList<>();

    @FXML private TextField lePathField;
    @FXML private Label leStatusLabel;
    @FXML private HBox themeBox;
    @FXML private HBox namesBox;
    @FXML private VBox scanFoldersBox;
    @FXML private Button scanAddButton;
    @FXML private Button scanAgainButton;
    @FXML private HBox languageBox;
    @FXML private HBox spoilersBox;
    @FXML private HBox blurBox;
    @FXML private Label dataDirLabel;
    @FXML private Label cacheSizeLabel;
    @FXML private Button clearCacheButton;
    @FXML private HBox weeklyBackupsBox;
    @FXML private VBox updatesBox;
    @FXML private VBox backupList;
    @FXML private Button exportButton;
    @FXML private Button importButton;
    @FXML private Button openLogsButton;
    @FXML private Button copySystemInfoButton;
    @FXML private Text appNameText;
    @FXML private Text versionText;

    private final Segmented<Theme> theme =
            new Segmented<>(Arrays.asList(Theme.values()), Theme::label);
    private final Switch spoilers = new Switch();
    private final Switch weeklyBackups = new Switch();
    private final Switch updatesOnStart = new Switch();
    /** Donde va el aviso de versión nueva o la línea «Tienes la última versión…». */
    private final HBox updateStatus = new HBox(16);
    /** true mientras «Comprobar ahora» espera a GitHub. */
    private boolean checkingUpdates;
    private final Segmented<Language> language =
            new Segmented<>(Arrays.asList(Language.values()), Language::label);
    private final Segmented<NamePreference> names =
            new Segmented<>(Arrays.asList(NamePreference.values()), NamePreference::label);
    private final Segmented<BlurLevel> blur =
            new Segmented<>(Arrays.asList(BlurLevel.values()), BlurLevel::label);

    SettingsController(AppContext ctx, ThemeManager themeManager, Consumer<String> urlOpener,
                       BooleanSupplier relauncher) {
        this.ctx = ctx;
        this.themeManager = themeManager;
        this.urlOpener = urlOpener;
        this.relauncher = relauncher;
    }

    @FXML
    private void initialize() {
        themeBox.getChildren().add(theme);
        namesBox.getChildren().add(names);
        languageBox.getChildren().add(language);
        renderScanFolders();
        language.setValue(Messages.language());
        language.valueProperty().addListener((obs, was, chosen) -> onLanguageChosen(chosen));
        spoilersBox.getChildren().add(spoilers);
        blurBox.getChildren().add(blur);
        weeklyBackupsBox.getChildren().add(weeklyBackups);
        dataDirLabel.setText(ctx.paths().root().toString());
        dataDirLabel.setTooltip(new Tooltip(ctx.paths().root().toString()));
        // Si no se pudo preparar el registro (carpeta sin permisos...), no hay carpeta que abrir
        openLogsButton.setDisable(ErrorReporter.logFile() == null);
        buildUpdates();
        appNameText.setText(AppInfo.NAME);
        versionText.setText(Messages.format("settings.version", AppInfo.VERSION));

        // --- Tema: el actual, y al elegir otro se aplica y se guarda (ThemeManager)
        theme.setValue(themeManager.chosen());
        theme.valueProperty().addListener((obs, oldValue, chosen) -> {
            if (chosen != themeManager.chosen()) { // evita repetir si el cambio vino de fuera
                themeManager.choose(chosen);
            }
        });
        // Si se cambia con el botón de la barra lateral, reflejarlo aquí
        themeManager.addListener(effective -> theme.setValue(themeManager.chosen()));

        // --- Ruta de LEProc.exe: se guarda al pulsar Enter o al salir del campo
        lePathField.setOnAction(event -> saveLocaleEmulatorPath());
        lePathField.focusedProperty().addListener((obs, was, focused) -> {
            if (!focused) {
                saveLocaleEmulatorPath();
            }
        });

        // --- Valores guardados (en segundo plano: lee la BD y mide la caché)
        BackgroundTasks.run(ctx.background(),
                () -> new Loaded(ctx.settingsService().localeEmulatorPath(), ctx.settingsService().showSpoilers(),
                        ctx.settingsService().blurLevel(), ctx.imageCache().cacheSizeBytes(),
                        ctx.settingsService().weeklyBackups(), ctx.backupService().list(),
                        ctx.settingsService().namePreference()),
                loaded -> {
                    lePathField.setText(loaded.lePath().map(Path::toString).orElse(""));
                    renderLocaleEmulatorStatus(loaded.lePath().orElse(null));
                    spoilers.setSelected(loaded.showSpoilers());
                    blur.setValue(loaded.blur());
                    names.setValue(loaded.names());
                    cacheSizeLabel.setText(formatBytes(loaded.cacheBytes()));
                    weeklyBackups.setSelected(loaded.weeklyBackups());
                    renderBackups(loaded.backups());
                    // Los listeners se añaden DESPUÉS de poner los valores iniciales (que no cuenten)
                    spoilers.selectedProperty().addListener((obs, was, now) ->
                            save(() -> ctx.settingsService().setShowSpoilers(now)));
                    blur.valueProperty().addListener((obs, was, now) ->
                            save(() -> ctx.settingsService().setBlurLevel(now)));
                    // Se aplica al momento en memoria; el resto de pantallas lo leen al dibujarse
                    names.valueProperty().addListener((obs, was, now) ->
                            save(() -> ctx.settingsService().setNamePreference(now)));
                    weeklyBackups.selectedProperty().addListener((obs, was, now) ->
                            save(() -> ctx.settingsService().setWeeklyBackups(now)));
                },
                Messages.text("settings.no_han_podido_cargar_ajustes"));
    }

    // =========================================================== Carpetas de juegos

    /** La lista de carpetas escaneadas, cada una con «Quitar». */
    private void renderScanFolders() {
        BackgroundTasks.run(ctx.background(), () -> ctx.settingsService().scanFolders(),
                folders -> {
                    scanFoldersBox.getChildren().clear();
                    scanAgainButton.setDisable(folders.isEmpty());
                    if (folders.isEmpty()) {
                        Label none = new Label(Messages.text("settings.scan_none"));
                        none.getStyleClass().add("muted");
                        scanFoldersBox.getChildren().add(none);
                    }
                    for (Path folder : folders) {
                        Label path = new Label(DisplayPaths.forDisplay(folder));
                        path.getStyleClass().add("mono-box");
                        path.setTooltip(new Tooltip(folder.toString()));
                        path.setMaxWidth(Double.MAX_VALUE);
                        HBox.setHgrow(path, Priority.ALWAYS);
                        Button remove = new Button(Messages.text("settings.scan_remove"));
                        remove.getStyleClass().add("small-button");
                        remove.setMinWidth(Region.USE_PREF_SIZE);
                        remove.setOnAction(event -> removeScanFolder(folders, folder));
                        HBox row = new HBox(12, path, remove);
                        row.setAlignment(Pos.CENTER_LEFT);
                        scanFoldersBox.getChildren().add(row);
                    }
                },
                Messages.text("scan.read_failed"));
    }

    private void removeScanFolder(List<Path> folders, Path folder) {
        List<Path> remaining = folders.stream().filter(f -> !f.equals(folder)).toList();
        BackgroundTasks.run(ctx.background(), () -> {
                    ctx.settingsService().setScanFolders(remaining);
                    return null;
                },
                saved -> renderScanFolders(),
                Messages.text("settings.scan_save_failed"));
    }

    @FXML
    private void onScanAdd() {
        ScanFlow.scanNewFolder(scanAddButton, ctx, this::renderScanFolders);
    }

    @FXML
    private void onScanAgain() {
        ScanFlow.rescan(scanAgainButton, ctx, this::renderScanFolders);
    }

    // =========================================================== Idioma

    /**
     * Cambiar de idioma reinicia la app (los textos se resuelven al arrancar). Se pide confirmar; si el usuario
     * se arrepiente, el selector vuelve al idioma de ahora.
     */
    private void onLanguageChosen(Language chosen) {
        if (chosen == null || chosen == Messages.language()) {
            return; // el cambio vino de «volver al idioma de ahora»
        }
        String message = Messages.format("settings.language_restart", chosen.label());
        if (ctx.launchService().isAnyRunning()) {
            message += "\n\n" + Messages.text("settings.language_restart_game");
        }
        if (!Dialogs.confirm(languageBox, Messages.text("settings.language_restart_title"), message,
                Messages.text("settings.language_restart_button"), false)) {
            language.setValue(Messages.language());
            return;
        }
        BackgroundTasks.runAndHandle(ctx.background(),
                () -> {
                    ctx.settingsService().setLanguage(chosen);
                    return chosen;
                },
                saved -> {
                    if (!relauncher.getAsBoolean()) {
                        // El idioma ya está guardado: se ve la próxima vez que se abra
                        Dialogs.info(languageBox, Messages.text("settings.language_manual_title"),
                                Messages.text("settings.language_manual"));
                    }
                    Platform.exit(); // Main.stop() cierra todo y suelta el bloqueo; la nueva está esperando
                },
                error -> {
                    language.setValue(Messages.language());
                    ErrorReporter.report(Messages.text("settings.no_ha_podido_guardar_idioma"), error);
                });
    }

    // =========================================================== Actualizaciones

    private static final String NEW_VERSION = Messages.text("settings.new_version");
    private static final String CURRENT_VERSION = Messages.text("settings.current_version");
    private static final String SEE_NEWS = Messages.text("settings.see_news");
    private static final String UP_TO_DATE = Messages.text("settings.up_to_date");
    private static final String CHECK_FAILED = Messages.text("settings.check_failed");
    private static final String NOT_CHECKED = Messages.text("settings.not_checked");
    private static final String CHECK_NOW = Messages.text("settings.check_now");
    private static final String CHECKING = Messages.text("settings.checking");
    private static final String CHECK_ON_START = Messages.text("settings.check_on_start");
    private static final String INSTALL = Messages.text("settings.install");
    private static final String RETRY = Messages.text("settings.retry");
    private static final String CANCEL_DOWNLOAD = Messages.text("settings.cancel_download");
    /** «Descargando… 12,3 MB de 85,0 MB» */
    private static final String DOWNLOADING = Messages.text("settings.downloading");
    private static final String VERIFYING = Messages.text("settings.verifying");
    private static final String DOWNLOAD_FAILED = Messages.text("settings.download_failed");
    private static final String LAUNCH_FAILED = Messages.text("settings.launch_failed");
    private static final String CONFIRM_INSTALL_TITLE = Messages.text("settings.confirm_install_title");
    private static final String CONFIRM_INSTALL = Messages.text("settings.confirm_install");
    private static final String CONFIRM_INSTALL_GAME = Messages.text("settings.confirm_install_game");
    private static final String INSTALL_NOW = Messages.text("settings.install_now");

    /** En qué punto está «Descargar e instalar». */
    private enum Install { IDLE, DOWNLOADING, VERIFYING, FAILED }

    private Install install = Install.IDLE;
    private String installError;
    private Task<Path> downloadTask;
    private final ProgressBar downloadBar = new ProgressBar(0);
    private final Label downloadLabel = new Label();

    /** El aviso (o la línea de estado) y, debajo, el interruptor de la comprobación al arrancar. */
    private void buildUpdates() {
        updateStatus.setAlignment(Pos.CENTER_LEFT);
        Label label = new Label(CHECK_ON_START);
        label.getStyleClass().add("settings-label");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox switchRow = new HBox(16, label, spacer, updatesOnStart);
        switchRow.setAlignment(Pos.CENTER_LEFT);
        updatesBox.getChildren().setAll(updateStatus, switchRow);
        renderUpdates();

        BackgroundTasks.run(ctx.background(), () -> ctx.settingsService().checkUpdatesOnStart(),
                enabled -> {
                    updatesOnStart.setSelected(enabled);
                    // Después del valor inicial, para que no cuente como un cambio
                    updatesOnStart.selectedProperty().addListener((obs, was, now) ->
                            save(() -> ctx.settingsService().setCheckUpdatesOnStart(now)));
                },
                Messages.text("settings.no_han_podido_cargar_ajustes"));
    }

    /** Pinta el estado según la última comprobación de esta sesión (el recuadro azul o una línea). */
    private void renderUpdates() {
        Optional<UpdateService.Result> last = ctx.updateService().lastResult();
        updateStatus.getChildren().clear();
        updateStatus.getStyleClass().remove("update-box");
        if (last.isPresent() && last.get().status() == UpdateService.Status.AVAILABLE) {
            UpdateService.Release release = last.get().release();
            updateStatus.getStyleClass().add("update-box");
            Label title = new Label(String.format(NEW_VERSION, release.version()));
            title.getStyleClass().add("text-strong");
            // Con instalador (y en Windows) se descarga e instala; si no, solo se abre la página de la release
            boolean canInstall = release.hasInstaller() && UpdateInstaller.supportedHere();
            Label sub = new Label(String.format(CURRENT_VERSION, AppInfo.VERSION));
            if (canInstall && (install == Install.DOWNLOADING || install == Install.VERIFYING)) {
                sub = downloadLabel;
            } else if (canInstall && install == Install.FAILED) {
                sub = new Label(installError);
                sub.setWrapText(true);
            }
            sub.getStyleClass().add("update-box-sub");
            VBox texts = new VBox(2, title, sub);
            if (canInstall && install == Install.DOWNLOADING) {
                downloadBar.getStyleClass().add("thin-bar");
                downloadBar.setMaxWidth(Double.MAX_VALUE);
                VBox.setMargin(downloadBar, new Insets(8, 0, 0, 0));
                texts.getChildren().add(downloadBar);
            }
            HBox.setHgrow(texts, Priority.ALWAYS);
            updateStatus.getChildren().add(texts);
            if (!canInstall) {
                Button news = new Button(SEE_NEWS, Icons.externalLink());
                news.setContentDisplay(ContentDisplay.RIGHT);
                news.setGraphicTextGap(8);
                news.getStyleClass().addAll("primary-button", "update-button");
                news.setMinWidth(Region.USE_PREF_SIZE);
                news.setOnAction(event -> urlOpener.accept(release.url()));
                updateStatus.getChildren().add(news);
            } else if (install == Install.DOWNLOADING) {
                Button cancel = new Button(CANCEL_DOWNLOAD);
                cancel.getStyleClass().add("update-button");
                cancel.setMinWidth(Region.USE_PREF_SIZE);
                cancel.setOnAction(event -> cancelInstall());
                updateStatus.getChildren().add(cancel);
            } else if (install != Install.VERIFYING) {
                Button download = new Button(install == Install.FAILED ? RETRY : INSTALL);
                download.getStyleClass().addAll("primary-button", "update-button");
                download.setMinWidth(Region.USE_PREF_SIZE);
                download.setOnAction(event -> startInstall(release));
                updateStatus.getChildren().add(download);
            }
            return;
        }
        String line;
        if (last.isEmpty()) {
            line = NOT_CHECKED;
        } else if (last.get().status() == UpdateService.Status.FAILED) {
            line = CHECK_FAILED; // sin color de error: no es grave
        } else {
            line = String.format(UP_TO_DATE, Formats.todayOrDateAt(last.get().checkedAt(), Instant.now(),
                    ZoneId.systemDefault()));
        }
        Label text = new Label(line);
        text.getStyleClass().add("muted");
        text.setWrapText(true);
        HBox.setHgrow(text, Priority.ALWAYS);
        Button check = new Button(checkingUpdates ? CHECKING : CHECK_NOW);
        check.setDisable(checkingUpdates);
        check.setMinWidth(Region.USE_PREF_SIZE);
        check.setOnAction(event -> onCheckUpdates());
        updateStatus.getChildren().addAll(text, check);
    }

    // ------------------------------------------------------------------ descargar e instalar

    /** «Descargar e instalar»: baja y comprueba el instalador en segundo plano, con progreso. */
    private void startInstall(UpdateService.Release release) {
        install = Install.DOWNLOADING;
        installError = null;
        downloadBar.setProgress(0);
        downloadLabel.setText(String.format(DOWNLOADING, Formats.fileSize(0),
                Formats.fileSize(release.installerSize())));
        renderUpdates();
        downloadTask = BackgroundTasks.runAndHandle(ctx.background(),
                () -> ctx.updateInstaller().download(release,
                        (done, total) -> Platform.runLater(() -> onDownloadProgress(done, total)),
                        () -> false),
                path -> Platform.runLater(() -> downloaded(release, path)),
                error -> Platform.runLater(() -> downloadFailed(error)));
    }

    private void onDownloadProgress(long done, long total) {
        if (install != Install.DOWNLOADING) {
            return;
        }
        if (updateStatus.getScene() == null) { // se salió de Ajustes: la descarga no sigue
            downloadTask.cancel(true);
            install = Install.IDLE;
            return;
        }
        downloadBar.setProgress(total > 0 ? (double) done / total : 0);
        downloadLabel.setText(String.format(DOWNLOADING, Formats.fileSize(done), Formats.fileSize(total)));
        if (done >= total) { // ya está todo: falta la comprobación del hash, que es instantánea
            install = Install.VERIFYING;
            downloadLabel.setText(VERIFYING);
            renderUpdates();
        }
    }

    private void cancelInstall() {
        if (downloadTask != null) {
            downloadTask.cancel(true); // la tarea borra el .part y su carpeta al cortarse
        }
        install = Install.IDLE;
        renderUpdates();
    }

    /** El instalador está descargado y comprobado: se pide confirmar antes de cerrar la app. */
    private void downloaded(UpdateService.Release release, Path installer) {
        install = Install.IDLE;
        if (updateStatus.getScene() == null) { // se salió de Ajustes mientras terminaba
            UpdateInstaller.discard(installer);
            return;
        }
        renderUpdates();
        String message = String.format(CONFIRM_INSTALL, release.version());
        if (ctx.launchService().isAnyRunning()) {
            message += "\n\n" + CONFIRM_INSTALL_GAME;
        }
        if (!Dialogs.confirm(updateStatus, String.format(CONFIRM_INSTALL_TITLE, release.version()), message,
                INSTALL_NOW, false)) {
            UpdateInstaller.discard(installer);
            return;
        }
        BackgroundTasks.runAndHandle(ctx.background(),
                () -> {
                    ctx.updateInstaller().launch(installer);
                    return installer;
                },
                launched -> Platform.exit(), // Main.stop() cierra todo y suelta el bloqueo; el instalador ya está abierto
                error -> Platform.runLater(() -> {
                    LOG.log(System.Logger.Level.WARNING, "No se pudo abrir el instalador", error);
                    UpdateInstaller.discard(installer);
                    install = Install.FAILED;
                    installError = LAUNCH_FAILED;
                    renderUpdates();
                }));
    }

    private void downloadFailed(Throwable error) {
        if (error instanceof UpdateInstaller.UpdateException update) {
            installError = update.getMessage(); // ya es una frase para el usuario
            LOG.log(System.Logger.Level.WARNING, "Descarga de la actualización rechazada: {0}", update.getMessage());
        } else if (ErrorReporter.isExpected(error)) { // sin red, disco...
            installError = DOWNLOAD_FAILED;
            LOG.log(System.Logger.Level.WARNING, "No se pudo descargar la actualización: {0}", error.toString());
        } else {
            install = Install.IDLE;
            renderUpdates();
            ErrorReporter.report(Messages.text("settings.no_ha_podido_descargar_actualizacion"), error);
            return;
        }
        install = Install.FAILED;
        renderUpdates();
    }

    private void onCheckUpdates() {
        checkingUpdates = true;
        renderUpdates();
        BackgroundTasks.run(ctx.background(), () -> {
                    UpdateService.Result result = ctx.updateService().check();
                    ctx.updateService().acknowledge(); // ya se está en Ajustes: el punto no hace falta
                    return result;
                },
                result -> {
                    checkingUpdates = false;
                    renderUpdates();
                },
                Messages.text("settings.no_ha_podido_comprobar_si"));
    }

    // =========================================================== Locale Emulator

    @FXML
    private void onBrowseLocaleEmulator() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(Messages.text("settings.elige_leproc_exe_locale_emulator"));
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("LEProc.exe", "LEProc.exe"),
                new FileChooser.ExtensionFilter(Messages.text("settings.ejecutables_exe"), "*.exe"),
                new FileChooser.ExtensionFilter(Messages.text("settings.todos_archivos"), "*.*"));
        Path current = currentLePath();
        if (current != null && current.getParent() != null && Files.isDirectory(current.getParent())) {
            chooser.setInitialDirectory(current.getParent().toFile());
        }
        File chosen = chooser.showOpenDialog(lePathField.getScene().getWindow());
        if (chosen != null) {
            lePathField.setText(chosen.getAbsolutePath());
            saveLocaleEmulatorPath();
        }
    }

    private Path currentLePath() {
        String text = lePathField.getText();
        return text == null || text.isBlank() ? null : Path.of(text.strip());
    }

    private void saveLocaleEmulatorPath() {
        Path path = currentLePath();
        renderLocaleEmulatorStatus(path);
        save(() -> ctx.settingsService().setLocaleEmulatorPath(path));
    }

    /** «Encontrado» con ✓ (azul), «No se encuentra en esa ruta» con ✕ (-vn-danger) o «Sin configurar». */
    private void renderLocaleEmulatorStatus(Path path) {
        leStatusLabel.getStyleClass().removeAll("status-ok", "status-error", "meta");
        if (path == null) {
            leStatusLabel.setText(Messages.text("settings.sin_configurar"));
            leStatusLabel.setGraphic(null);
            leStatusLabel.getStyleClass().add("meta");
        } else if (Files.isRegularFile(path)) {
            leStatusLabel.setText(Messages.text("settings.encontrado"));
            leStatusLabel.setGraphic(Icons.check());
            leStatusLabel.getStyleClass().add("status-ok");
        } else {
            leStatusLabel.setText(Messages.text("settings.no_encuentra_esa_ruta"));
            leStatusLabel.setGraphic(Icons.close());
            leStatusLabel.getStyleClass().add("status-error");
        }
    }

    // =========================================================== Datos

    @FXML
    private void onOpenDataFolder() {
        // Un enlace file:/... abre la carpeta en el Explorador de Windows
        urlOpener.accept(ctx.paths().root().toUri().toString());
    }

    @FXML
    private void onClearCache() {
        if (!Dialogs.confirm(clearCacheButton, Messages.text("settings.vaciar_cache_imagenes"),
                Messages.text("settings.borraran_portadas_e_imagenes_personajes"), Messages.text("settings.vaciar_cache"), true)) {
            return;
        }
        clearCacheButton.setDisable(true);
        BackgroundTasks.run(ctx.background(), () -> {
                    ctx.imageCache().clearCache();
                    return ctx.imageCache().cacheSizeBytes();
                },
                size -> {
                    cacheSizeLabel.setText(formatBytes(size));
                    clearCacheButton.setDisable(false);
                },
                error -> {
                    clearCacheButton.setDisable(false);
                    ErrorReporter.report(Messages.text("settings.no_ha_podido_vaciar_cache"), error);
                });
    }

    /** 0 → "0 KB", 1536 → "2 KB", 148 897 792 → "142 MB". */
    static String formatBytes(long bytes) {
        double mb = bytes / (1024.0 * 1024.0);
        if (mb >= 1) {
            return Math.round(mb) + " MB";
        }
        return Math.round(bytes / 1024.0) + " KB";
    }

    // =========================================================== Copias de seguridad

    /** Una fila por copia: «21/11/2026, 10:42   Antes de actualizar a 1.0.0 · 2,4 MB   [Restaurar]». */
    private void renderBackups(List<BackupInfo> backups) {
        backupList.getChildren().clear();
        restoreButtons.clear();
        if (backups.isEmpty()) {
            Label none = new Label(NO_BACKUPS);
            none.getStyleClass().add("muted");
            backupList.getChildren().add(none);
            return;
        }
        for (BackupInfo backup : backups) {
            Label date = new Label(Formats.DATE_TIME.format(backup.createdAt()));
            date.getStyleClass().add("backup-date"); // ancho fijo en el CSS: las descripciones, en columna
            Label what = new Label(String.format(BACKUP_DETAILS, backup.description(),
                    Formats.fileSize(backup.sizeBytes())));
            what.getStyleClass().add("text2");
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            Button restore = new Button(RESTORE);
            restore.setMinWidth(Region.USE_PREF_SIZE);
            restore.setOnAction(event -> onRestore(backup));
            restoreButtons.add(restore);
            HBox row = new HBox(24, date, what, spacer, restore);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("backup-row");
            if (!backupList.getChildren().isEmpty()) {
                row.getStyleClass().add("divided"); // línea de separación con la fila de arriba
            }
            backupList.getChildren().add(row);
        }
    }

    /**
     * «Restaurar»: comprueba la copia, pide confirmación, la deja preparada (con una copia de cómo
     * está todo ahora) y reinicia la app, que la pone en su sitio al arrancar (ver RestoreService).
     */
    private void onRestore(BackupInfo backup) {
        if (refuseWhileAGameRuns()) {
            return;
        }
        setRestoring(true);
        // Primero se comprueba (en segundo plano: lee la copia entera), para no preguntar en balde
        BackgroundTasks.runAndHandle(ctx.background(),
                () -> {
                    ctx.restoreService().check(backup.file());
                    return backup;
                },
                checked -> confirmRestore(checked),
                this::restoreFailed);
    }

    private void confirmRestore(BackupInfo backup) {
        String message = String.format(CONFIRM_RESTORE, Formats.DATE_TIME.format(backup.createdAt()),
                backup.description());
        if (!Dialogs.confirm(backupList, CONFIRM_RESTORE_TITLE, message, CONFIRM_RESTORE_BUTTON, false)) {
            setRestoring(false);
            return;
        }
        BackgroundTasks.runAndHandle(ctx.background(),
                () -> {
                    ctx.restoreService().prepare(backup);
                    return backup;
                },
                prepared -> restart(),
                this::restoreFailed);
    }

    /**
     * Restaurar o importar reinician la app: el tiempo de la partida en curso se guardaría en la
     * base que se va a sustituir. Mejor no dejar.
     *
     * @return true si hay un juego abierto (y ya se ha avisado)
     */
    private boolean refuseWhileAGameRuns() {
        if (ctx.launchService().isAnyRunning()) {
            Dialogs.info(backupList, GAME_RUNNING_TITLE, GAME_RUNNING);
            return true;
        }
        return false;
    }

    /** La copia o el perfil ya están preparados: se abre una VN Launcher nueva y esta se cierra. */
    private void restart() {
        if (!relauncher.getAsBoolean()) {
            // Lo pendiente se termina igualmente la próxima vez que se abra
            Dialogs.info(backupList, RESTART_MANUALLY_TITLE, RESTART_MANUALLY);
        }
        Platform.exit(); // Main.stop() cierra todo y suelta el bloqueo; la nueva está esperando
    }

    private void restoreFailed(Throwable error) {
        setRestoring(false);
        if (error instanceof InvalidDataFileException invalid) {
            Dialogs.error(backupList, CANNOT_RESTORE_TITLE, invalid.getMessage());
        } else {
            ErrorReporter.report(StartupNotices.RESTORE_FAILED, error);
        }
    }

    private void setRestoring(boolean restoring) {
        restoreButtons.forEach(button -> button.setDisable(restoring));
        importButton.setDisable(restoring);
    }

    // =========================================================== Exportar e importar el perfil

    /** «Exportar…»: se elige dónde y se escribe el .zip en segundo plano. */
    @FXML
    private void onExportProfile() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(EXPORT_TITLE);
        chooser.setInitialFileName(ctx.profileService().suggestedFileName());
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(EXPORT_FILTER, "*.zip"));
        File chosen = chooser.showSaveDialog(exportButton.getScene().getWindow());
        if (chosen == null) {
            return;
        }
        // En Linux el selector no añade la extensión si no se escribe
        Path target = chosen.getName().toLowerCase(Locale.ROOT).endsWith(".zip")
                ? chosen.toPath() : chosen.toPath().resolveSibling(chosen.getName() + ".zip");
        exportButton.setDisable(true);
        exportButton.setText(EXPORTING);
        BackgroundTasks.runAndHandle(ctx.background(),
                () -> ctx.profileService().export(target),
                manifest -> {
                    exportDone();
                    Dialogs.info(exportButton, EXPORTED_TITLE,
                            String.format(EXPORTED, DisplayPaths.forDisplay(target)));
                },
                error -> {
                    exportDone();
                    ErrorReporter.report(EXPORT_FAILED, error);
                });
    }

    private void exportDone() {
        exportButton.setDisable(false);
        exportButton.setText(EXPORT);
    }

    /**
     * «Importar…»: se elige el .zip, se abre y comprueba en segundo plano, se enseña el resumen
     * (ImportProfileDialog) y, si se confirma, se prepara y se reinicia, como al restaurar.
     */
    @FXML
    private void onImportProfile() {
        if (refuseWhileAGameRuns()) {
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle(IMPORT_TITLE);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(EXPORT_FILTER, "*.zip"));
        File chosen = chooser.showOpenDialog(importButton.getScene().getWindow());
        if (chosen == null) {
            return;
        }
        setRestoring(true);
        importButton.setText(OPENING);
        BackgroundTasks.runAndHandle(ctx.background(),
                () -> ctx.profileService().open(chosen.toPath()),
                this::confirmImport,
                this::importFailed);
    }

    private void confirmImport(ProfilePreview preview) {
        importButton.setText(IMPORT);
        if (!ImportProfileDialog.confirm(importButton, preview)) {
            setRestoring(false);
            ctx.background().execute(() -> ctx.profileService().discardPreview());
            return;
        }
        BackgroundTasks.runAndHandle(ctx.background(),
                () -> {
                    ctx.profileService().prepareImport(preview);
                    return preview;
                },
                prepared -> restart(),
                this::importFailed);
    }

    private void importFailed(Throwable error) {
        setRestoring(false);
        importButton.setText(IMPORT);
        if (error instanceof InvalidDataFileException invalid) {
            Dialogs.error(importButton, CANNOT_IMPORT_TITLE, invalid.getMessage());
        } else {
            ErrorReporter.report(StartupNotices.IMPORT_FAILED, error);
        }
    }

    @FXML
    private void onOpenBackupsFolder() {
        // La carpeta se crea con la primera copia; si aún no existe, se crea vacía para poder abrirla
        try {
            Files.createDirectories(ctx.backupService().dir());
        } catch (IOException e) {
            ErrorReporter.report(Messages.text("settings.no_ha_podido_abrir_carpeta"), e);
            return;
        }
        urlOpener.accept(ctx.backupService().dir().toUri().toString());
    }

    // =========================================================== Registro de errores

    @FXML
    private void onOpenLogsFolder() {
        ErrorReporter.openLogsFolder();
    }

    /** Versión de la app, de Java y del sistema, esquema de la base de datos... al portapapeles. */
    @FXML
    private void onCopySystemInfo() {
        BackgroundTasks.run(ctx.background(),
                () -> SystemInfo.current(ctx.database().schemaVersion(), ctx.paths().root()),
                info -> {
                    ClipboardContent content = new ClipboardContent();
                    content.putString(info);
                    Clipboard.getSystemClipboard().setContent(content);
                    copySystemInfoButton.setText(COPIED);
                    copySystemInfoButton.setGraphic(Icons.check());
                    PauseTransition reset = new PauseTransition(Duration.seconds(2));
                    reset.setOnFinished(event -> {
                        copySystemInfoButton.setText(COPY_SYSTEM_INFO);
                        copySystemInfoButton.setGraphic(null);
                    });
                    reset.play();
                },
                Messages.text("settings.no_ha_podido_leer_informacion"));
    }

    // =========================================================== Acerca de

    @FXML
    private void onOpenVndb() {
        urlOpener.accept("https://vndb.org");
    }

    @FXML
    private void onOpenLocaleEmulator() {
        urlOpener.accept("https://github.com/xupefei/Locale-Emulator");
    }

    // =========================================================== utilidades

    /** Guarda en segundo plano (escribir en la BD no debe frenar la interfaz). */
    private void save(SqlAction action) {
        BackgroundTasks.run(ctx.background(), () -> {
                    action.run();
                    return null;
                },
                ignored -> { },
                Messages.text("settings.no_ha_podido_guardar_ajuste"));
    }

    @FunctionalInterface
    private interface SqlAction {
        void run() throws Exception;
    }
}
