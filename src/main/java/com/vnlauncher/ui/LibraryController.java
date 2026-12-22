package com.vnlauncher.ui;

import com.vnlauncher.app.AppContext;
import com.vnlauncher.model.CurrentRoute;
import com.vnlauncher.model.LibraryEntry;
import com.vnlauncher.model.LibraryItem;
import com.vnlauncher.model.PlayStatus;
import com.vnlauncher.model.RouteSummary;
import com.vnlauncher.model.Shelf;
import com.vnlauncher.model.VisualNovel;
import com.vnlauncher.model.VnRelation;
import com.vnlauncher.model.VnTag;
import com.vnlauncher.service.CoverSize;
import com.vnlauncher.service.LibraryQuery;
import com.vnlauncher.service.LibraryService;
import com.vnlauncher.service.LibrarySort;
import com.vnlauncher.util.Messages;
import com.vnlauncher.util.PlayTime;
import com.vnlauncher.util.RelativeTime;
import javafx.animation.PauseTransition;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.Scene;
import javafx.event.EventHandler;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;

import java.text.MessageFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Vista "Biblioteca": franja "Continuar" con la última VN jugada, los filtros activos (el estado o
 * la estantería elegidos en la barra lateral y la etiqueta pulsada en una ficha, cada uno con su ✕),
 * el orden y la cuadrícula de portadas. Los filtros van en un {@link LibraryQuery}. Todo sale de la
 * base de datos y del disco, así que funciona sin conexión.
 */
public class LibraryController implements PlaytimeAware, ShelvesAware {

    private static final System.Logger LOG = System.getLogger(LibraryController.class.getName());

    /**
     * Portadas en proporción 2:3 (design.md, "Medidas"). Cada una se carga UNA vez al tamaño máximo y se
     * reduce al elegido (deslizador de Ctrl + rueda): así cambiar el tamaño en vivo no vuelve a leer imágenes.
     */
    private static final double COVER_LOAD_WIDTH = CoverSize.MAX;
    private static final double COVER_LOAD_HEIGHT = CoverSize.height(CoverSize.MAX);
    /** Cuánto esperar tras el último movimiento del deslizador antes de guardar el tamaño. */
    private static final javafx.util.Duration SAVE_DELAY = javafx.util.Duration.millis(400);

    /** MessageFormat con {@code choice}: «1 novela», «9 novelas». */
    private static final String COUNT = Messages.text("library.count");
    private static final String MISSING_TOOLTIP = Messages.text("library.missing_tooltip");
    private static final String STATUS_FILTER = Messages.text("library.status_filter");
    private static final String SHELF_FILTER = Messages.text("library.shelf_filter");
    private static final String EMPTY_SHELF = Messages.text("library.empty_shelf");
    private static final String NONE_IN_SHELF_WITH_TAG = Messages.text("library.none_in_shelf_with_tag");
    private static final String TAG_FILTER = Messages.text("library.tag_filter");
    private static final String NONE_MATCHING = Messages.text("library.none_matching");
    private static final String SHOW_SENSITIVE = Messages.text("library.show_sensitive");
    private static final String HIDE_SENSITIVE = Messages.text("library.hide_sensitive");
    private static final String REMOVE_FILTER = Messages.text("library.remove_filter");
    private static final String NONE_WITH_STATUS = Messages.text("library.none_with_status");
    private static final String NONE_WITH_TAG = Messages.text("library.none_with_tag");
    private static final String NONE_WITH_BOTH = Messages.text("library.none_with_both");
    private static final String WITHOUT_TAGS = Messages.text("library.without_tags");

    /**
     * Lo que carga la tarea de fondo: la biblioteca, la ruta en curso de la última VN jugada; si se
     * filtra por estantería, la estantería tal y como está ahora (vacío si ya no existe) y sus VNs;
     * y si se filtra por etiqueta, qué VNs la tienen y cuántas aún no tienen sus etiquetas guardadas.
     */
    private record LibraryData(List<LibraryItem> items, Optional<CurrentRoute> currentRoute,
                               Optional<Shelf> shelf, Set<String> inShelf, Set<String> withTag, int withoutTags,
                               Map<String, List<VnRelation>> links) {
    }

    private final AppContext ctx;
    private final Navigator navigator;
    private final Consumer<String> urlOpener;

    @FXML private Label countLabel;
    @FXML private Label coversLabel;
    @FXML private ProgressBar coversBar;
    @FXML private Button addButton;
    @FXML private VBox emptyBox;
    @FXML private HBox filtersRow;
    @FXML private FlowPane activeFiltersBox;
    @FXML private Label filterNote;
    @FXML private HBox continueCard;
    @FXML private ToggleButton revealToggle;
    @FXML private TextField searchField;
    @FXML private ComboBox<LibrarySort> sortBox;
    @FXML private Label emptyLabel;
    @FXML private TilePane grid;
    @FXML private ScrollPane libraryScroll;

    /** true mientras se pone el texto del buscador por código (no es el usuario escribiendo). */
    private boolean syncingText;
    /** Ctrl+F, en la escena donde esté la biblioteca. */
    private final EventHandler<KeyEvent> findShortcut = this::onFindShortcut;
    /** Ctrl + 0, en la misma escena. */
    private final EventHandler<KeyEvent> resetZoomShortcut = this::onResetZoomShortcut;
    /** El ancho de las portadas: todas las de la cuadrícula lo siguen, así que cambia en vivo. */
    private final DoubleProperty coverWidth = new SimpleDoubleProperty(CoverSize.DEFAULT);
    private final CoverSize.Wheel zoomWheel = new CoverSize.Wheel();
    private final PauseTransition saveCoverSize = new PauseTransition(SAVE_DELAY);
    /** true mientras se pone el tamaño guardado: eso no es un cambio del usuario y no se vuelve a guardar. */
    private boolean loadingCoverSize;

    /** Los filtros: estado o estantería, etiqueta y texto del buscador. */
    private LibraryQuery query = LibraryQuery.ALL;
    /** Para que la barra lateral resalte el estado o la estantería filtrados (lo conecta MainController). */
    private Consumer<LibraryQuery> onQueryChanged = q -> { };
    private LibraryData data = new LibraryData(List.of(), Optional.empty(), Optional.empty(), Set.of(), Set.of(), 0,
            Map.of());
    /** Las portadas que hay en pantalla, para (des)difuminarlas al marcar la casilla. */
    private final List<CoverView> covers = new ArrayList<>();

    /** @param urlOpener abre una URL o una carpeta (file:/...) con el programa del sistema */
    public LibraryController(AppContext ctx, Navigator navigator, Consumer<String> urlOpener) {
        this.ctx = ctx;
        this.navigator = navigator;
        this.urlOpener = urlOpener;
    }

    @FXML
    private void initialize() {
        showCoversProgress(false);
        grid.prefTileWidthProperty().bind(coverWidth);
        setUpCoverSize();
        addButton.setGraphic(Icons.plus());
        addButton.setGraphicTextGap(10);
        // Un "listener" se ejecuta cada vez que cambia la propiedad (aquí, marcar/desmarcar).
        // El ojo: solo dura la sesión; no toca el ajuste de difuminado
        revealToggle.selectedProperty().addListener((obs, oldValue, selected) -> {
            showReveal(selected);
            covers.forEach(cover -> cover.setRevealed(selected));
        });
        showReveal(false);

        searchField.textProperty().addListener((obs, oldText, text) -> {
            if (!syncingText) {
                setQuery(query.withText(text));
                render();
            }
        });
        searchField.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                searchField.clear(); // Esc vacía el buscador
                event.consume();
            }
        });
        searchField.sceneProperty().addListener((obs, oldScene, scene) -> {
            if (oldScene != null) {
                oldScene.removeEventFilter(KeyEvent.KEY_PRESSED, findShortcut);
                oldScene.removeEventFilter(KeyEvent.KEY_PRESSED, resetZoomShortcut);
            }
            if (scene != null) {
                scene.addEventFilter(KeyEvent.KEY_PRESSED, findShortcut);
                scene.addEventFilter(KeyEvent.KEY_PRESSED, resetZoomShortcut);
            }
        });

        sortBox.getItems().setAll(LibrarySort.values());
        sortBox.setCellFactory(list -> new SortCell());
        sortBox.setButtonCell(new SortCell());
        sortBox.setValue(LibrarySort.LAST_PLAYED);
        // El orden elegido se recuerda (y viaja con el perfil). Se lee de los ajustes en cuanto se puede
        BackgroundTasks.run(ctx.background(), () -> ctx.settingsService().librarySort(),
                sort -> {
                    sortBox.setValue(sort);
                    // Solo desde aquí se guarda lo que el usuario elija: no se pisa nada mientras se lee
                    sortBox.valueProperty().addListener((obs, oldValue, chosen) -> onSortChosen(chosen));
                },
                error -> sortBox.valueProperty().addListener((obs, oldValue, chosen) -> onSortChosen(chosen)));
        sortBox.valueProperty().addListener((obs, oldValue, sort) -> render());
    }

    /**
     * El tamaño de las portadas: la cápsula con el deslizador al final de la fila de filtros, Ctrl + rueda
     * sobre la biblioteca, y el tamaño guardado (de este ordenador) al abrir. Cada cambio se guarda 400 ms
     * después del último, para no escribir en la base de datos a cada movimiento.
     */
    private void setUpCoverSize() {
        CoverSizeControl control = new CoverSizeControl(coverWidth);
        HBox.setMargin(control, new Insets(0, 0, 0, 8));
        filtersRow.getChildren().add(control);

        libraryScroll.addEventFilter(ScrollEvent.SCROLL, event -> {
            if (!event.isShortcutDown()) {
                zoomWheel.reset();
                return;
            }
            int notches = zoomWheel.add(event.getDeltaY());
            if (notches != 0) {
                coverWidth.set(CoverSize.step(coverWidth.get(), notches));
            }
            event.consume(); // con Ctrl no se desplaza la página
        });

        saveCoverSize.setOnFinished(event -> {
            int width = CoverSize.clamp(coverWidth.get());
            BackgroundTasks.run(ctx.background(), () -> {
                        ctx.settingsService().setCoverSize(width);
                        return null;
                    },
                    saved -> { },
                    Messages.text("library.no_ha_podido_guardar_tamano"));
        });
        coverWidth.addListener((obs, was, now) -> {
            if (!loadingCoverSize) {
                saveCoverSize.playFromStart();
            }
        });
        BackgroundTasks.run(ctx.background(), () -> ctx.settingsService().coverSize(),
                width -> {
                    loadingCoverSize = true;
                    coverWidth.set(width);
                    loadingCoverSize = false;
                },
                error -> { }); // sin el ajuste se queda el de por defecto
    }

    /** Ctrl + 0: el tamaño de por defecto. Solo si la biblioteca está a la vista. */
    private void onResetZoomShortcut(KeyEvent event) {
        if (event.isShortcutDown() && (event.getCode() == KeyCode.DIGIT0 || event.getCode() == KeyCode.NUMPAD0)
                && libraryScroll.getScene() != null) {
            coverWidth.set(CoverSize.DEFAULT);
            event.consume();
        }
    }

    private void onSortChosen(LibrarySort sort) {
        BackgroundTasks.run(ctx.background(), () -> {
                    ctx.settingsService().setLibrarySort(sort);
                    return null;
                },
                saved -> { },
                Messages.text("library.no_ha_podido_guardar_orden"));
    }

    /** Ctrl+F: al buscador, con lo escrito seleccionado. Solo si la biblioteca está a la vista. */
    private void onFindShortcut(KeyEvent event) {
        Scene scene = searchField.getScene();
        if (scene != null && event.isShortcutDown() && event.getCode() == KeyCode.F
                && searchField.isVisible() && searchField.isManaged()) {
            searchField.requestFocus();
            searchField.selectAll();
            event.consume();
        }
    }

    /** El icono y la pista del ojo: abierto = las imágenes sensibles se ven. */
    private void showReveal(boolean revealed) {
        revealToggle.setGraphic(revealed ? Icons.eye() : Icons.eyeOff());
        revealToggle.setTooltip(new Tooltip(revealed ? HIDE_SENSITIVE : SHOW_SENSITIVE));
    }

    /**
     * Muestra toda la biblioteca, sin filtros («01 Biblioteca»), recargándola desde la BD: puede
     * haber VNs nuevas añadidas desde la búsqueda.
     */
    public void showAll() {
        setQuery(LibraryQuery.ALL);
        load(true);
    }

    /**
     * Solo las VNs en este estado (al pulsarlo en la barra lateral). Quita la estantería, si había
     * (son excluyentes); la etiqueta se queda: se combinan.
     */
    public void showStatus(PlayStatus status) {
        setQuery(query.withStatus(status));
        load(true);
    }

    /** Solo las VNs de esta estantería. Quita el estado, si había; la etiqueta se queda. */
    public void showShelf(Shelf shelf) {
        setQuery(query.withShelf(shelf));
        load(true);
    }

    /** Muestra solo las VNs con esta etiqueta (al pulsarla en una ficha: sin más filtros). */
    public void showTag(VnTag tag) {
        setQuery(LibraryQuery.ALL.withTag(tag));
        load(true);
    }

    /** Los filtros de ahora, para que la barra lateral resalte el estado o la estantería. */
    public LibraryQuery query() {
        return query;
    }

    /** Se llama cada vez que cambian los filtros (también al quitar uno con su ✕). */
    public void setOnQueryChanged(Consumer<LibraryQuery> listener) {
        this.onQueryChanged = listener;
    }

    private void setQuery(LibraryQuery newQuery) {
        query = newQuery;
        // Si el cambio no viene de escribir (p. ej. «Biblioteca» limpia los filtros), el buscador lo refleja
        String text = newQuery.text() == null ? "" : newQuery.text();
        if (!Objects.equals(searchField.getText(), text)) {
            syncingText = true;
            searchField.setText(text);
            syncingText = false;
        }
        onQueryChanged.accept(newQuery);
    }

    /** Se ha creado, cambiado o borrado una estantería: puede ser la que se está filtrando. */
    @Override
    public void shelvesChanged() {
        load(false);
    }

    /** Vuelve a cargar sin cambiar los filtros (al volver de una ficha). */
    public void reload() {
        load(true);
    }

    /** Un juego se ha abierto o cerrado: cambian horas, estados y la franja "Continuar". */
    @Override
    public void playtimeChanged(String vnId) {
        load(false);
    }

    /**
     * «Añadir VN»: un menú con buscar en VNDB y escanear carpetas (y, si ya se escaneó alguna, volver a escanearlas).
     */
    @FXML
    private void onAddVn() {
        BackgroundTasks.run(ctx.background(), () -> !ctx.settingsService().scanFolders().isEmpty(),
                hasFolders -> {
                    ContextMenu menu = new ContextMenu();
                    menu.getStyleClass().add("status-menu");
                    MenuItem search = new MenuItem(Messages.text("library.add_search"));
                    search.setOnAction(event -> navigator.showSearch());
                    MenuItem scan = new MenuItem(Messages.text("library.add_scan"));
                    scan.setOnAction(event -> ScanFlow.scanNewFolder(addButton, ctx, this::afterScan));
                    menu.getItems().addAll(search, scan);
                    if (hasFolders) {
                        MenuItem rescan = new MenuItem(Messages.text("library.add_rescan"));
                        rescan.setOnAction(event -> ScanFlow.rescan(addButton, ctx, this::afterScan));
                        menu.getItems().add(rescan);
                    }
                    menu.show(addButton, Side.BOTTOM, 0, 6);
                },
                Messages.text("scan.read_failed"));
    }

    /** Se han añadido juegos desde una carpeta: la biblioteca y la barra lateral se vuelven a leer. */
    private void afterScan() {
        load(false);
        navigator.refreshSidebar();
    }

    /**
     * @param repairCovers si true, después de mostrar la biblioteca intenta descargar las portadas
     *                     que falten y, si consigue alguna, vuelve a cargar (esta vez con false,
     *                     para no entrar en un bucle si no hay conexión).
     */
    private void load(boolean repairCovers) {
        LibraryService library = ctx.libraryService();
        LibraryQuery filter = query; // la lambda corre en otro hilo: mejor no leer el campo desde allí
        BackgroundTasks.run(ctx.background(), () -> {
                    List<LibraryItem> items = library.findAllWithStatus();
                    Optional<CurrentRoute> current = Optional.empty();
                    List<LibraryEntry> recent = LibraryService.recentlyPlayed(items, 1);
                    if (!recent.isEmpty()) {
                        current = library.currentRoute(recent.getFirst().vn().id());
                    }
                    Optional<Shelf> shelf = Optional.empty();
                    Set<String> inShelf = Set.of();
                    if (filter.shelf() != null) {
                        // La estantería como está ahora (puede haber cambiado de nombre o no existir ya)
                        long id = filter.shelf().id();
                        shelf = ctx.shelfService().findAll().stream().filter(s -> s.id() == id).findFirst();
                        inShelf = ctx.shelfService().vnIdsIn(id);
                    }
                    Set<String> withTag = Set.of();
                    int withoutTags = 0;
                    if (filter.tag() != null) {
                        withTag = ctx.vnDetailsService().vnIdsWithTag(filter.tag().id());
                        withoutTags = ctx.vnDetailsService().countLibraryWithoutTags();
                    }
                    return new LibraryData(items, current, shelf, inShelf, withTag, withoutTags, library.sagaLinks());
                },
                loaded -> {
                    data = loaded;
                    // La estantería filtrada se ha borrado: fuera ese filtro. Si sigue, con su nombre de ahora.
                    if (query.shelf() != null && loaded.shelf().isEmpty()) {
                        setQuery(query.withShelf(null));
                    } else if (loaded.shelf().isPresent() && query.shelf() != null
                            && loaded.shelf().get().id() == query.shelf().id()) {
                        query = query.withShelf(loaded.shelf().get());
                    }
                    render();
                    List<LibraryEntry> entries = loaded.items().stream().map(LibraryItem::entry).toList();
                    if (repairCovers && library.hasMissingCovers(entries)) {
                        downloadCovers();
                    }
                },
                Messages.text("library.no_ha_podido_cargar_biblioteca"));
    }

    /**
     * Descarga las portadas que falten mostrando el progreso ("Descargando portadas · 3 de 8").
     *
     * <p>Aquí no basta con BackgroundTasks: hace falta informar del avance DURANTE el trabajo. Un
     * Task de JavaFX tiene updateMessage/updateProgress, que se pueden llamar desde el hilo de
     * fondo; enlazando (bind) la etiqueta y la barra a messageProperty/progressProperty, JavaFX
     * las actualiza en el hilo de la interfaz él solo.
     */
    private void downloadCovers() {
        LibraryService library = ctx.libraryService();
        Task<Integer> task = new Task<>() {
            @Override
            protected Integer call() throws Exception {
                return library.downloadMissingCovers((done, total) -> {
                    updateMessage(Messages.format("library.downloading_covers", done, total));
                    updateProgress(done, total);
                });
            }
        };
        coversLabel.textProperty().bind(task.messageProperty());
        coversBar.progressProperty().bind(task.progressProperty());
        showCoversProgress(true);
        task.setOnSucceeded(event -> {
            showCoversProgress(false);
            if (task.getValue() > 0) {
                load(false);
                navigator.refreshSidebar(); // las miniaturas de "Recientes" también usan estas portadas
            }
        });
        task.setOnFailed(event -> {
            // Sin conexión, normalmente: las que falten se reintentan la próxima vez
            showCoversProgress(false);
            LOG.log(System.Logger.Level.WARNING, "No se pudieron descargar las portadas", task.getException());
        });
        ctx.background().submit(task);
    }

    private void showCoversProgress(boolean visible) {
        if (!visible) {
            coversLabel.textProperty().unbind();
            coversBar.progressProperty().unbind();
        }
        coversLabel.setVisible(visible);
        coversLabel.setManaged(visible);
        coversBar.setVisible(visible);
        coversBar.setManaged(visible);
    }

    // =========================================================== dibujo

    private void render() {
        List<LibraryItem> all = data.items();
        countLabel.setText(MessageFormat.format(COUNT, all.size()));
        renderEmptyLibrary(all.isEmpty());
        if (all.isEmpty()) {
            return;
        }
        renderContinue();
        renderActiveFilters();

        // «Título» agrupa las sagas (secuelas y precuelas oficiales); los demás órdenes no las miran
        List<LibraryItem> visible = sortBox.getValue()
                .sort(query.apply(all, data.inShelf(), data.withTag()), data.links());
        covers.clear();
        grid.getChildren().clear();
        for (LibraryItem item : visible) {
            grid.getChildren().add(createTile(item));
        }

        boolean empty = visible.isEmpty();
        emptyLabel.setText(emptyMessage());
        emptyLabel.setVisible(empty);
        emptyLabel.setManaged(empty);
    }

    /** Por qué no sale ninguna novela, según los filtros que haya. */
    private String emptyMessage() {
        if (query.hasText()) {
            return String.format(NONE_MATCHING, query.text().strip());
        }
        VnTag tag = query.tag();
        if (query.shelf() != null) {
            return tag == null ? String.format(EMPTY_SHELF, query.shelf().name())
                    : String.format(NONE_IN_SHELF_WITH_TAG, query.shelf().name(), tag.name());
        }
        PlayStatus status = query.status();
        if (tag == null) {
            return String.format(NONE_WITH_STATUS, status == null ? "" : status.label());
        }
        return status == null ? String.format(NONE_WITH_TAG, tag.name())
                : String.format(NONE_WITH_BOTH, status.label(), tag.name());
    }

    /**
     * Los filtros activos, cada uno en un chip que lo quita al pulsarlo: «Estado: Jugando ✕» y
     * «Etiqueta: Drama» con su ✕. Si se filtra por etiqueta y hay VNs cuya ficha nunca se ha abierto (sus
     * etiquetas aún no se han descargado), un aviso debajo.
     */
    private void renderActiveFilters() {
        activeFiltersBox.getChildren().clear();
        // No hace falta volver a la base de datos al quitar uno: sin él, sus datos no se usan
        if (query.status() != null) {
            activeFiltersBox.getChildren().add(filterChip(
                    String.format(STATUS_FILTER, query.status().label()), () -> {
                        setQuery(query.withStatus(null));
                        render();
                    }));
        }
        if (query.shelf() != null) {
            activeFiltersBox.getChildren().add(filterChip(
                    String.format(SHELF_FILTER, query.shelf().name()), () -> {
                        setQuery(query.withShelf(null));
                        render();
                    }));
        }
        if (query.tag() != null) {
            activeFiltersBox.getChildren().add(filterChip(
                    String.format(TAG_FILTER, query.tag().name()), () -> {
                        setQuery(query.withTag(null));
                        render();
                    }));
        }
        boolean note = query.tag() != null && data.withoutTags() > 0;
        filterNote.setText(note ? MessageFormat.format(WITHOUT_TAGS, data.withoutTags()) : "");
        filterNote.setVisible(note);
        filterNote.setManaged(note);
    }

    private static Button filterChip(String text, Runnable remove) {
        Button chip = new Button(text, Icons.close());
        chip.setContentDisplay(ContentDisplay.RIGHT);
        chip.setGraphicTextGap(10);
        chip.getStyleClass().addAll("chip", "active", "tag-filter");
        chip.setMinWidth(Region.USE_PREF_SIZE);
        chip.setTooltip(new Tooltip(REMOVE_FILTER));
        chip.setOnAction(event -> remove.run());
        return chip;
    }

    /** Con la biblioteca vacía, en vez de franja, filtros y cuadrícula: explicación + botón. */
    private void renderEmptyLibrary(boolean empty) {
        emptyBox.getChildren().clear();
        if (empty) {
            Button search = new Button(Messages.text("library.buscar_vndb"));
            search.getStyleClass().addAll("primary-button", "big-button");
            search.setOnAction(event -> navigator.showSearch());
            Button scan = new Button(Messages.text("library.scan_folder"));
            scan.getStyleClass().add("big-button");
            scan.setOnAction(event -> ScanFlow.scanNewFolder(scan, ctx, this::afterScan));
            HBox actions = new HBox(12, search, scan);
            actions.setAlignment(Pos.CENTER);
            emptyBox.getChildren().add(EmptyState.create(EmptyState.booksIcon(),
                    Messages.text("library.tu_biblioteca_esta_vacia"), actions,
                    Messages.text("library.busca_novela_vndb_anadela_datos")));
            continueCard.setVisible(false);
            continueCard.setManaged(false);
            grid.getChildren().clear();
            emptyLabel.setVisible(false);
            emptyLabel.setManaged(false);
        }
        emptyBox.setVisible(empty);
        emptyBox.setManaged(empty);
        for (Node n : List.of(filtersRow, revealToggle, addButton, countLabel)) {
            n.setVisible(!empty);
            n.setManaged(!empty);
        }
        if (empty) {
            filterNote.setVisible(false);
            filterNote.setManaged(false);
        }
    }

    /** Franja "Continuar": la VN jugada más recientemente, su ruta en curso y el botón Jugar. */
    private void renderContinue() {
        List<LibraryEntry> recent = LibraryService.recentlyPlayed(data.items(), 1);
        continueCard.getChildren().clear();
        continueCard.setVisible(!recent.isEmpty());
        continueCard.setManaged(!recent.isEmpty());
        if (recent.isEmpty()) {
            return;
        }
        LibraryEntry entry = recent.getFirst();
        VisualNovel vn = entry.vn();

        CoverView cover = new CoverView(Covers.file(ctx, entry), Covers.sensitive(ctx, entry), 62, 93,
                ctx.names().title(vn));
        cover.setRevealed(revealToggle.isSelected());

        Label caps = new Label(Messages.text("library.continuar"));
        caps.getStyleClass().addAll("caps", "continue-caps");
        Label title = new Label(ctx.names().title(vn));
        title.getStyleClass().add("card-title");
        // "Ruta Unlimited Blade Works · Rin Tohsaka · última partida hace 2 días"
        List<String> parts = new ArrayList<>();
        data.currentRoute().ifPresent(route -> {
            parts.add(Messages.format("library.route", route.routeName()));
            if (route.heroineName() != null && !route.heroineName().equals(route.routeName())) {
                parts.add(route.heroineName());
            }
        });
        boolean running = ctx.launchService().isRunning(vn.id());
        parts.add(running ? Messages.text("library.jugando_ahora")
                : Messages.format("library.last_played", RelativeTime.format(entry.lastPlayedAt(), Instant.now(), ZoneId.systemDefault())));
        Label meta = new Label(String.join(" · ", parts));
        meta.getStyleClass().add("text2");
        meta.setWrapText(true); // con la ventana estrecha, en dos líneas mejor que cortado
        VBox texts = new VBox(4, caps, title, meta);
        HBox.setHgrow(texts, Priority.ALWAYS);
        texts.setMinWidth(0);

        Button play = running ? new Button(Messages.text("library.jugando")) : new Button(Messages.text("library.jugar"), Icons.play());
        play.setGraphicTextGap(10);
        play.getStyleClass().addAll("primary-button", "big-button");
        play.setMinWidth(Region.USE_PREF_SIZE); // el botón nunca se corta ("Ju..."); cede el texto
        // Si el ejecutable ya no está, no se puede jugar: la ficha explica qué pasa y deja buscarlo
        boolean missing = data.items().stream()
                .anyMatch(i -> i.entry().vn().id().equals(vn.id()) && i.exeMissing());
        play.setDisable(running || missing);
        if (missing) {
            Tooltip.install(continueCard, new Tooltip(MISSING_TOOLTIP));
        }
        play.setOnAction(event -> {
            play.setDisable(true);
            play.setText(Messages.text("library.lanzando"));
            play.setGraphic(null);
            new LaunchFlow(ctx, navigator, play).play(vn.id(), ctx.names().title(vn),
                    () -> {
                        load(false);
                        navigator.refreshSidebar();
                    },
                    this::render); // si no se lanzó, volver a dibujar el botón como estaba
        });

        continueCard.getChildren().addAll(cover, texts);
        if (entry.useLocaleEmulator()) {
            Label le = new Label(Messages.text("library.locale_emulator"));
            le.getStyleClass().add("badge");
            le.setMinWidth(Region.USE_PREF_SIZE);
            continueCard.getChildren().add(le);
        }
        continueCard.getChildren().add(play);
        // Clic en la franja (fuera del botón) = abrir la ficha
        cover.setOnMouseClicked(event -> navigator.showVnDetail(vn.id()));
        texts.setOnMouseClicked(event -> navigator.showVnDetail(vn.id()));
    }

    private VBox createTile(LibraryItem item) {
        LibraryEntry entry = item.entry();
        VisualNovel vn = entry.vn();
        // Portada de VNDB aún sin descargar (y ninguna elegida): hueco vacío en vez de iniciales
        CoverView cover = ctx.libraryService().coverPending(vn) && !ctx.coverService().hasOverride(entry)
                ? new CoverView((String) null, false, COVER_LOAD_WIDTH, COVER_LOAD_HEIGHT, null)
                : new CoverView(Covers.file(ctx, entry), Covers.sensitive(ctx, entry), COVER_LOAD_WIDTH,
                COVER_LOAD_HEIGHT, ctx.names().title(vn));
        cover.bindSize(coverWidth); // se carga al máximo y se reduce al tamaño elegido
        cover.setRevealed(revealToggle.isSelected());
        if (item.exeMissing()) {
            cover.markMissing(); // el juego se ha movido o desinstalado
        }
        covers.add(cover);

        Label title = new Label(ctx.names().title(vn));
        title.getStyleClass().add("tile-title");
        title.maxWidthProperty().bind(coverWidth);
        Label developer = new Label(vn.developerNames());
        developer.getStyleClass().addAll("meta", "small");
        developer.maxWidthProperty().bind(coverWidth);

        // Estado (Jugando, En pausa...) y "Rutas 1/3 · 36 h" o "Sin jugar"
        Label statusPill = new Label(item.status().label());
        statusPill.getStyleClass().addAll("pill", StatusVisuals.pillClass(item.status()));
        statusPill.setMinWidth(Region.USE_PREF_SIZE); // la pastilla nunca se corta; el texto de al lado sí
        List<String> details = new ArrayList<>();
        RouteSummary routes = item.routes();
        if (routes.total() > 0) {
            details.add(Messages.format("library.routes_progress", routes.completed(), routes.total()));
        }
        details.add(PlayTime.formatShort(item.playSeconds()));
        Label detailLabel = new Label(String.join(" · ", details));
        detailLabel.getStyleClass().addAll("meta", "small");
        // FlowPane y no HBox: si "Rutas 1/3 · 36 h" no cabe al lado de la pastilla, pasa a la
        // línea de abajo en vez de cortarse con "..."
        FlowPane statusRow = new FlowPane(8, 4, statusPill, detailLabel);
        statusRow.setAlignment(Pos.CENTER_LEFT);
        statusRow.prefWrapLengthProperty().bind(coverWidth);

        VBox tile = new VBox(4, cover, title, developer, statusRow);
        VBox.setMargin(title, new Insets(8, 0, 0, 0));
        tile.getStyleClass().add("tile");
        // Clic (con el botón principal) = abrir la ficha; clic derecho = el menú de la portada
        tile.setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY) {
                navigator.showVnDetail(vn.id());
            }
        });
        tile.setOnContextMenuRequested(event -> {
            new LibraryTileMenu(ctx, navigator, urlOpener, item, () -> {
                load(false);
                navigator.refreshSidebar(); // contadores de estado y de estanterías
            }).show(tile, event.getScreenX(), event.getScreenY());
            event.consume();
        });
        return tile;
    }


    /** Celda del desplegable "Ordenar por": muestra "Último jugado" en vez de LAST_PLAYED. */
    private static class SortCell extends ListCell<LibrarySort> {
        @Override
        protected void updateItem(LibrarySort sort, boolean empty) {
            super.updateItem(sort, empty);
            setText(empty || sort == null ? null : sort.label());
        }
    }
}
