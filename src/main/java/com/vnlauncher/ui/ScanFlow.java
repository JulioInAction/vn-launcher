package com.vnlauncher.ui;

import com.vnlauncher.app.AppContext;
import com.vnlauncher.service.FolderScanService;
import com.vnlauncher.util.Messages;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.stage.DirectoryChooser;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Todo lo que pasa al escanear carpetas de juegos desde la biblioteca o los ajustes: elegir la carpeta (o volver a
 * escanear las que se recuerdan), abrir la lista para revisar, añadir lo confirmado y recordar las carpetas.
 */
final class ScanFlow {

    private ScanFlow() {
    }

    /** «Escanear una carpeta…»: se elige una y se escanea. */
    static void scanNewFolder(Node owner, AppContext ctx, Runnable onChanged) {
        BackgroundTasks.run(ctx.background(), () -> ctx.settingsService().scanFolders(),
                saved -> {
                    DirectoryChooser chooser = new DirectoryChooser();
                    chooser.setTitle(Messages.text("scan.choose_folder"));
                    // Empieza donde se escaneó la última vez
                    saved.stream().reduce((first, second) -> second).filter(Files::isDirectory)
                            .ifPresent(last -> chooser.setInitialDirectory(last.toFile()));
                    File chosen = chooser.showDialog(owner.getScene().getWindow());
                    if (chosen != null) {
                        Platform.runLater(() -> run(owner, ctx, List.of(chosen.toPath()), onChanged));
                    }
                },
                Messages.text("scan.read_failed"));
    }

    /** «Escanear de nuevo»: las carpetas que se escanearon antes. */
    static void rescan(Node owner, AppContext ctx, Runnable onChanged) {
        BackgroundTasks.run(ctx.background(), () -> ctx.settingsService().scanFolders(),
                saved -> {
                    if (saved.isEmpty()) {
                        scanNewFolder(owner, ctx, onChanged);
                    } else {
                        Platform.runLater(() -> run(owner, ctx, saved, onChanged));
                    }
                },
                Messages.text("scan.read_failed"));
    }

    private static void run(Node owner, AppContext ctx, List<Path> roots, Runnable onChanged) {
        ScanFoldersDialog.Outcome outcome = ScanFoldersDialog.show(owner, ctx, roots);
        if (outcome.gamesFound() > 0) {
            remember(ctx, roots);
        }
        if (outcome.choices().isEmpty()) {
            onChanged.run(); // por si se han recordado carpetas nuevas
            return;
        }
        BackgroundTasks.runAndHandle(ctx.background(), () -> ctx.folderScanService().apply(outcome.choices()),
                applied -> {
                    Dialogs.info(owner, Messages.text("scan.done_title"), summary(applied));
                    onChanged.run();
                },
                error -> {
                    onChanged.run(); // puede que algo se haya añadido antes del fallo
                    ErrorReporter.report(Messages.text("scan.apply_failed"), error);
                });
    }

    /** Guarda las carpetas escaneadas (una vez cada una) para poder escanearlas de nuevo. */
    private static void remember(AppContext ctx, List<Path> roots) {
        BackgroundTasks.run(ctx.background(), () -> {
                    List<Path> all = new ArrayList<>(ctx.settingsService().scanFolders());
                    for (Path root : roots) {
                        Path normalized = root.toAbsolutePath().normalize();
                        if (!all.contains(normalized)) {
                            all.add(normalized);
                        }
                    }
                    ctx.settingsService().setScanFolders(all);
                    return all;
                },
                saved -> { },
                Messages.text("scan.save_failed"));
    }

    private static String summary(FolderScanService.Applied applied) {
        List<String> lines = new ArrayList<>();
        if (applied.added() > 0) {
            lines.add(Messages.format("scan.result_added", applied.added()));
        }
        if (applied.executablesSet() > 0) {
            lines.add(Messages.format("scan.result_executables", applied.executablesSet()));
        }
        if (applied.skipped() > 0) {
            lines.add(Messages.format("scan.result_skipped", applied.skipped()));
        }
        if (applied.failed() > 0) {
            lines.add(Messages.format("scan.result_failed", applied.failed()));
        }
        return lines.isEmpty() ? Messages.text("scan.result_nothing") : String.join("\n", lines);
    }
}
