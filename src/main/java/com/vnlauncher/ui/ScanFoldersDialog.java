package com.vnlauncher.ui;

import com.vnlauncher.app.AppContext;
import com.vnlauncher.model.VisualNovel;
import com.vnlauncher.service.FolderScanService;
import com.vnlauncher.service.FolderScanService.Choice;
import com.vnlauncher.service.FolderScanService.LibraryState;
import com.vnlauncher.service.FolderScanService.Match;
import com.vnlauncher.service.FolderScanService.Proposal;
import com.vnlauncher.util.Messages;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;

/**
 * «Escanear carpetas»: busca los juegos de las carpetas, los propone con la novela de VNDB que cree que es cada uno
 * y deja revisar la lista antes de añadir nada: marcar o desmarcar, cambiar la novela, y «Añadir».
 *
 * <p>Se abre al momento con un «Buscando…» y la lista aparece cuando termina el escaneo (cada juego cuesta una
 * petición a VNDB, así que con muchos tarda). Cerrar el diálogo corta la búsqueda.
 */
final class ScanFoldersDialog {

    /** Lo que sale del diálogo: lo confirmado (vacío si se cerró) y cuántos juegos se encontraron. */
    record Outcome(List<Choice> choices, int gamesFound) {
    }

    private final AppContext ctx;
    private final Node owner;
    private final List<Path> roots;
    private final VBox content = new VBox(14);
    private final List<GameRow> rows = new ArrayList<>();
    private ModalDialog dialog;
    private Button addButton;
    private volatile boolean cancelled;
    private int gamesFound;

    private ScanFoldersDialog(Node owner, AppContext ctx, List<Path> roots) {
        this.owner = owner;
        this.ctx = ctx;
        this.roots = roots;
    }

    static Outcome show(Node owner, AppContext ctx, List<Path> roots) {
        return new ScanFoldersDialog(owner, ctx, roots).open();
    }

    private Outcome open() {
        dialog = new ModalDialog(owner, 980)
                .titleWithSubtitle(Messages.text("scan.dialog_title"), Messages.text("scan.dialog_subtitle"))
                .content(content);
        dialog.button("cancel", Messages.text("scan.cancel"), ModalDialog.ButtonKind.SECONDARY);
        addButton = dialog.button("add", addText(0), ModalDialog.ButtonKind.PRIMARY);
        addButton.setDisable(true);
        showWorking(Messages.text("scan.searching_folders"));

        Task<FolderScanService.Result> task = BackgroundTasks.runAndHandle(ctx.background(),
                () -> ctx.folderScanService().scan(roots, new FolderScanService.Progress() {
                    @Override
                    public void gamesFound(int games) {
                        Platform.runLater(() -> {
                            gamesFound = games;
                            showWorking(Messages.format("scan.matching", 0, games));
                        });
                    }

                    @Override
                    public void matched(int done, int total, Proposal proposal) {
                        Platform.runLater(() -> showWorking(Messages.format("scan.matching", done, total)));
                    }
                }, () -> cancelled),
                this::showResult,
                error -> Platform.runLater(() -> {
                    ErrorReporter.report(Messages.text("scan.failed"), error);
                    dialog.dismiss();
                }));

        String pressed = dialog.showAndWait();
        cancelled = true;
        task.cancel(true);
        if (!"add".equals(pressed)) {
            return new Outcome(List.of(), gamesFound);
        }
        List<Choice> choices = new ArrayList<>();
        for (GameRow row : rows) {
            if (row.isSelected()) {
                choices.add(new Choice(row.proposal.game(), row.proposal.game().exe(), row.match.vn()));
            }
        }
        return new Outcome(choices, gamesFound);
    }

    // ------------------------------------------------------------------ estados del contenido

    private void showWorking(String text) {
        ProgressIndicator spinner = new ProgressIndicator();
        spinner.setPrefSize(24, 24);
        Label label = new Label(text);
        label.getStyleClass().add("muted");
        HBox row = new HBox(12, spinner, label);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setMinHeight(80);
        content.getChildren().setAll(row);
    }

    private void showResult(FolderScanService.Result result) {
        rows.clear();
        if (result.cancelled()) {
            return; // se cerró el diálogo
        }
        VBox list = new VBox(10);
        for (Proposal proposal : result.proposals()) {
            GameRow row = new GameRow(proposal);
            rows.add(row);
            list.getChildren().add(row);
        }
        content.getChildren().clear();
        if (result.error() != null) {
            Notice notice = new Notice(Notice.Kind.WARNING)
                    .text(Messages.format("scan.error", result.error().getMessage(), result.proposals().size(),
                            result.gamesFound()));
            content.getChildren().add(notice);
        }
        if (result.proposals().isEmpty()) {
            if (result.error() == null) {
                Label none = new Label(Messages.text("scan.nothing_found"));
                none.getStyleClass().add("text-strong");
                Label hint = new Label(Messages.text("scan.nothing_found_hint"));
                hint.getStyleClass().add("muted");
                hint.setWrapText(true);
                content.getChildren().addAll(none, hint);
            }
            return;
        }
        Label summary = new Label(MessageFormat.format(Messages.text("scan.summary"), result.proposals().size()));
        summary.getStyleClass().add("muted");
        summary.setWrapText(true);
        ScrollPane scroll = new ScrollPane(list);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("plain-scroll");
        scroll.setPrefViewportHeight(Math.min(480, result.proposals().size() * 96 + 8));
        content.getChildren().addAll(summary, scroll);
        updateAddButton();
    }

    private void updateAddButton() {
        long selected = rows.stream().filter(GameRow::isSelected).count();
        addButton.setText(addText(selected));
        addButton.setDisable(selected == 0);
    }

    private static String addText(long count) {
        return MessageFormat.format(Messages.text("scan.add_n"), count);
    }

    // ------------------------------------------------------------------ una fila por juego

    private final class GameRow extends HBox {

        private final Proposal proposal;
        private Match match; // la novela elegida ahora (null si no hay ninguna)
        private final CheckBox check = new CheckBox();
        private final VBox coverBox = new VBox();
        private final Label title = new Label();
        private final Label meta = new Label();
        private final Label folderLine = new Label();
        private final Label badge = new Label();
        private final Button change = new Button();

        GameRow(Proposal proposal) {
            super(14);
            this.proposal = proposal;
            getStyleClass().add("result-card");
            setAlignment(Pos.CENTER_LEFT);
            setPadding(new Insets(10, 14, 10, 12));

            title.getStyleClass().add("tile-title");
            meta.getStyleClass().add("meta");
            folderLine.getStyleClass().addAll("meta", "small");
            folderLine.setTooltip(new Tooltip(proposal.game().exe().toString()));
            VBox texts = new VBox(3, title, meta, folderLine);
            texts.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(texts, Priority.ALWAYS);
            texts.setMinWidth(0);

            badge.getStyleClass().add("scan-badge");
            change.setMinWidth(Region.USE_PREF_SIZE);
            change.setOnAction(event -> chooseAnother());
            VBox right = new VBox(8, badge, change);
            right.setAlignment(Pos.CENTER_RIGHT);

            check.setOnAction(event -> updateAddButton());
            getChildren().addAll(check, coverBox, texts, right);
            setMatch(proposal.best().orElse(null), proposal.selectedByDefault(), false);
        }

        boolean isSelected() {
            return match != null && check.isSelected() && !check.isDisabled();
        }

        private void setMatch(Match chosen, boolean selected, boolean byUser) {
            match = chosen;
            String folderText = Messages.format("scan.folder_line", proposal.game().name(),
                    proposal.game().exe().getFileName());
            folderLine.setText(folderText);
            if (chosen == null) {
                title.setText(proposal.game().name());
                meta.setText(Messages.text("scan.no_match_meta"));
                coverBox.getChildren().setAll(new CoverView((String) null, false, 44, 66, proposal.game().name()));
                setBadge("none", Messages.text("scan.confidence_none"));
                change.setText(Messages.text("scan.search_novel"));
                check.setSelected(false);
                check.setDisable(true);
            } else {
                VisualNovel vn = chosen.vn();
                boolean sensitive = ctx.contentFilter().isSensitive(vn.imageSexual(), vn.imageViolence());
                title.setText(ctx.names().title(vn));
                meta.setText(SearchController.meta(vn));
                coverBox.getChildren().setAll(
                        new CoverView(vn.imageUrl(), sensitive, 44, 66, ctx.names().title(vn)).revealOnClick());
                change.setText(Messages.text("scan.change"));
                switch (chosen.state()) {
                    case IN_LIBRARY -> setBadge("low", Messages.text("scan.state_in_library"));
                    case IN_LIBRARY_WITHOUT_EXE -> setBadge("medium", Messages.text("scan.state_without_exe"));
                    default -> {
                        if (byUser) { // el parecido se calculó con lo que escribió el usuario, no con la carpeta
                            setBadge("high", Messages.text("scan.chosen_by_you"));
                        } else {
                            setBadge(confidenceClass(chosen), confidenceText(chosen));
                        }
                    }
                }
                boolean complete = chosen.state() == LibraryState.IN_LIBRARY;
                check.setDisable(complete);
                check.setSelected(selected && !complete);
            }
            updateAddButtonLater();
        }

        private void updateAddButtonLater() {
            if (addButton != null && rows.contains(this)) {
                updateAddButton();
            }
        }

        private String confidenceClass(Match m) {
            return m.confidence().name().toLowerCase();
        }

        private String confidenceText(Match m) {
            return Messages.text("scan.confidence_" + confidenceClass(m));
        }

        private void setBadge(String kind, String text) {
            badge.setText(text);
            badge.getStyleClass().removeAll("high", "medium", "low", "none");
            badge.getStyleClass().add(kind);
        }

        private void chooseAnother() {
            // Primero las que ya se conocen; por si ninguna es, el buscador
            Platform.runLater(() -> PickNovelDialog
                    .show(content, ctx, proposal.game().name(), proposal.searchedText(), proposal.matches())
                    .ifPresent(chosen -> setMatch(chosen, true, true)));
        }
    }
}
