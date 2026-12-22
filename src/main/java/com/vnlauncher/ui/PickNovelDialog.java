package com.vnlauncher.ui;

import com.vnlauncher.api.VndbException;
import com.vnlauncher.app.AppContext;
import com.vnlauncher.model.SearchHit;
import com.vnlauncher.model.VisualNovel;
import com.vnlauncher.service.FolderScanService;
import com.vnlauncher.service.FolderScanService.Match;
import com.vnlauncher.util.Messages;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Optional;

/**
 * «Cambiar…» una novela propuesta al escanear una carpeta: una lista con las candidatas (al principio, las que ya
 * se encontraron) y un buscador por si ninguna es. Elegir una devuelve esa novela.
 */
final class PickNovelDialog {

    private final AppContext ctx;
    private final Node owner;
    private final String searchedText;
    private final TextField field = new TextField();
    private final VBox results = new VBox(8);
    private final Label status = new Label();
    private final String folderName;
    private ModalDialog dialog;
    private Match picked;

    private PickNovelDialog(Node owner, AppContext ctx, String folderName, String searchedText) {
        this.owner = owner;
        this.ctx = ctx;
        this.searchedText = searchedText;
        this.folderName = folderName;
    }

    /**
     * @param folderName   para el subtítulo
     * @param searchedText lo que se buscó antes (vuelve a salir en el buscador)
     * @param initial      las candidatas que ya se conocen
     * @return la novela elegida, o vacío si se cerró sin elegir
     */
    static Optional<Match> show(Node owner, AppContext ctx, String folderName, String searchedText, List<Match> initial) {
        PickNovelDialog picker = new PickNovelDialog(owner, ctx, folderName, searchedText);
        return picker.open(initial);
    }

    private Optional<Match> open(List<Match> initial) {
        field.setText(searchedText);
        field.setPromptText(Messages.text("scan.pick_prompt"));
        HBox.setHgrow(field, Priority.ALWAYS);
        Button search = new Button(Messages.text("scan.pick_search"));
        search.getStyleClass().add("primary-button");
        search.setOnAction(event -> runSearch());
        field.setOnAction(event -> runSearch());
        HBox searchRow = new HBox(10, field, search);
        searchRow.setAlignment(Pos.CENTER_LEFT);

        status.getStyleClass().add("muted");
        status.setWrapText(true);
        ScrollPane scroll = new ScrollPane(results);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("plain-scroll");
        scroll.setPrefViewportHeight(360);
        scroll.setMinViewportHeight(200);

        dialog = new ModalDialog(owner, 640)
                .titleWithSubtitle(Messages.text("scan.pick_title"), Messages.format("scan.pick_subtitle", folderName))
                .content(searchRow)
                .content(status)
                .content(scroll);
        dialog.button("cancel", Messages.text("scan.cancel"), ModalDialog.ButtonKind.SECONDARY);
        render(initial);
        dialog.showAndWait();
        return Optional.ofNullable(picked);
    }

    private void runSearch() {
        String text = field.getText() == null ? "" : field.getText().strip();
        if (text.isEmpty()) {
            return;
        }
        status.setText(Messages.text("scan.pick_searching"));
        results.getChildren().clear();
        BackgroundTasks.runAndHandle(ctx.background(), () -> {
                    List<SearchHit> hits = ctx.catalogService().search(text);
                    return ctx.folderScanService().rank(text, hits);
                },
                this::render,
                error -> {
                    if (error instanceof VndbException) {
                        status.setText(Messages.text("scan.pick_error"));
                    } else {
                        ErrorReporter.report(Messages.text("scan.pick_error"), error);
                    }
                });
    }

    private void render(List<Match> matches) {
        status.setText(matches.isEmpty() ? Messages.text("scan.pick_none") : "");
        results.getChildren().clear();
        for (Match match : matches) {
            results.getChildren().add(row(match));
        }
    }

    private Node row(Match match) {
        VisualNovel vn = match.vn();
        boolean sensitive = ctx.contentFilter().isSensitive(vn.imageSexual(), vn.imageViolence());
        CoverView cover = new CoverView(vn.imageUrl(), sensitive, 44, 66, ctx.names().title(vn)).revealOnClick();
        Label title = new Label(ctx.names().title(vn));
        title.getStyleClass().add("tile-title");
        Label meta = new Label(SearchController.meta(vn));
        meta.getStyleClass().add("meta");
        VBox texts = new VBox(3, title, meta);
        texts.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(texts, Priority.ALWAYS);
        texts.setMinWidth(0);
        Button use = new Button(Messages.text("scan.pick_use"));
        use.setMinWidth(Region.USE_PREF_SIZE);
        use.setOnAction(event -> {
            picked = match;
            dialog.dismiss();
        });
        HBox row = new HBox(14, cover, texts, use);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(8, 12, 8, 8));
        row.getStyleClass().add("result-card");
        return row;
    }
}
