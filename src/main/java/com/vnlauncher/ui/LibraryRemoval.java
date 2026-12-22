package com.vnlauncher.ui;

import com.vnlauncher.app.AppContext;
import com.vnlauncher.model.LibraryEntry;
import com.vnlauncher.util.Messages;
import javafx.scene.Node;

/**
 * «Quitar de la biblioteca», igual desde el «⋯» de la ficha que desde el menú de clic derecho de una
 * portada: no se deja con el juego abierto, se pide confirmación (diciendo que la portada elegida
 * también se borra, si la hay) y se quita en segundo plano (ver LibraryService.remove).
 */
final class LibraryRemoval {

    static final String GAME_RUNNING = Messages.text("removal.game_running");
    /** «¿Quitar "CLANNAD" de la biblioteca?» */
    static final String TITLE = Messages.text("removal.title");
    static final String TEXT = Messages.text("removal.text");
    static final String TEXT_WITH_COVER = Messages.text("removal.text_with_cover");
    static final String CONFIRM = Messages.text("removal.confirm");
    static final String FAILED = Messages.text("removal.failed");

    private LibraryRemoval() {
    }

    /**
     * Pregunta y, si se confirma, quita la VN.
     *
     * @param owner     nodo de la ventana, para los diálogos
     * @param onStart   justo antes de quitarla (p. ej. desactivar el botón); no se llama si se cancela
     * @param onRemoved cuando ya está quitada
     * @param onFailed  si falla (el error ya se ha enseñado)
     */
    static void confirmAndRemove(AppContext ctx, Node owner, LibraryEntry entry,
                                 Runnable onStart, Runnable onRemoved, Runnable onFailed) {
        String vnId = entry.vn().id();
        if (ctx.launchService().isRunning(vnId)) {
            Dialogs.error(owner, GAME_RUNNING);
            return;
        }
        String consequences = entry.coverOverride() != null ? TEXT_WITH_COVER : TEXT;
        if (!Dialogs.confirm(owner, String.format(TITLE, entry.vn().title()), consequences, CONFIRM, true)) {
            return;
        }
        onStart.run();
        BackgroundTasks.runAndHandle(ctx.background(), () -> {
                    ctx.libraryService().remove(vnId);
                    return null; // Callable debe devolver algo; aquí no hay nada útil que devolver
                },
                ignored -> onRemoved.run(),
                error -> {
                    onFailed.run();
                    ErrorReporter.report(FAILED, error);
                });
    }
}
