package com.vnlauncher.ui;

import com.vnlauncher.app.AppContext;
import com.vnlauncher.model.BlurLevel;
import com.vnlauncher.model.GameCharacter;
import com.vnlauncher.model.LibraryEntry;
import com.vnlauncher.model.PlayStatus;
import com.vnlauncher.model.Route;
import com.vnlauncher.model.RouteProgress;
import com.vnlauncher.model.RouteSummary;
import com.vnlauncher.model.SearchHit;
import com.vnlauncher.model.Shelf;
import com.vnlauncher.model.VisualNovel;
import com.vnlauncher.model.VnCharacter;
import com.vnlauncher.model.VnDetails;
import com.vnlauncher.model.VnTag;
import com.vnlauncher.service.GameFiles;
import com.vnlauncher.util.Messages;
import com.vnlauncher.util.VnFacts;
import com.vnlauncher.util.PlayTime;
import com.vnlauncher.util.RelativeTime;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.DoubleBinding;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;
import javafx.scene.text.Text;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Ficha de una VN. Dos modos (ver {@link DetailLayout}):
 * <ul>
 *   <li>{@code LIBRARY}: una VN de la biblioteca (vn-detail-*.png), descrita abajo;</li>
 *   <li>{@code PREVIEW}: un resultado de la búsqueda que aún no está en la biblioteca
 *       (vn-preview-*.png). Sin estado, estanterías, rutas ni ejecutable; con «Añadir a la
 *       biblioteca», que la convierte en la ficha de la biblioteca sin salir de la pantalla.</li>
 * </ul>
 *
 * <p>Ficha de una VN de la biblioteca (vn-detail-*.png): cabecera con la portada, el título,
 * los chips de estado y estanterías, «Jugar» con «Opciones del juego» y «⋯», los datos en una línea,
 * las etiquetas, la descripción y la galería; debajo, las rutas y los personajes principales.
 *
 * <p>Recibe el AppContext entero en vez de cada servicio por separado porque usa casi todos;
 * con ocho parámetros en el constructor se volvía ilegible.
 */
public class VnDetailController implements PlaytimeAware, ShelvesAware {

    // --- Columnas de la cabecera (vn-detail-*.png)
    private static final double COVER_COLUMN = 220;
    private static final double COLUMN_GAP = 28;
    private static final double INFO_MIN = 400;
    private static final double GALLERY_MIN = 520;
    private static final double GALLERY_MAX = ScreenshotGallery.MAX_WIDTH;
    /** Ancho de página a partir del cual caben las tres columnas: 220 + 28 + 400 + 28 + 520. */
    static final double THREE_COLUMNS_MIN = COVER_COLUMN + COLUMN_GAP + INFO_MIN + COLUMN_GAP + GALLERY_MIN;

    // --- Vista previa
    private static final String ADD = Messages.text("detail.add");
    private static final String ADDING = Messages.text("detail.adding");
    private static final String CHARACTERS_SUBTITLE_PREVIEW = Messages.text("detail.characters_subtitle_preview");
    private static final String NO_CHARACTERS_PREVIEW = Messages.text("detail.no_characters_preview");

    private static final String CHARACTERS_ERROR = Messages.text("detail.characters_error");

    /** Descripción recortada a 3 líneas hasta pulsar «Leer más». */
    private static final int DESCRIPTION_LINES = 3;

    // --- Textos de la fila de datos: plantillas completas; lo que va entre <b> sale en negrita
    private static final String PLAYED = Messages.text("detail.played");
    private static final String LAST_PLAYED = Messages.text("detail.last_played");
    private static final String PLAYING_NOW = Messages.text("detail.playing_now");
    private static final String NEVER_PLAYED = Messages.text("detail.never_played");
    private static final String ROUTES = Messages.text("detail.routes");
    private static final String NO_ROUTES = Messages.text("detail.no_routes");

    // --- Botones y menú «⋯»
    private static final String OPTIONS_TOOLTIP = Messages.text("detail.options_tooltip");
    private static final String MORE_TOOLTIP = Messages.text("detail.more_tooltip");
    private static final String OPEN_CONFIG = Messages.text("detail.open_config");
    private static final String OPEN_VNDB = Messages.text("detail.open_vndb");
    private static final String REFRESH = Messages.text("detail.refresh");
    private static final String REMOVE = Messages.text("detail.remove");

    // --- Lo que pasa al actualizar desde VNDB (a la derecha del «⋯»)
    private static final String REFRESHING = Messages.text("detail.refreshing");
    /** «Esperando al límite de VNDB (1:42)…» */
    private static final String WAITING = Messages.text("detail.waiting");
    private static final String REFRESHED = Messages.text("detail.refreshed");

    // --- Ejecutable perdido (fase 7)
    private static final String PLAY = Messages.text("detail.play");
    private static final String CHOOSE_EXE = Messages.text("detail.choose_exe");
    private static final String EXE_MISSING_TITLE = Messages.text("detail.exe_missing_title");
    private static final String FIND_EXE = Messages.text("detail.find_exe");
    /** Un círculo con «!» dentro, de 22 px. */
    private static final String MISSING_ICON = "M11 1.5A9.5 9.5 0 1 0 11.01 1.5Z M11 6.5V12 M11 15.3V15.5";

    private final AppContext ctx;
    private final Navigator navigator;
    private final Consumer<String> urlOpener;
    private final String vnId;
    /** De dónde se viene: a dónde lleva «‹» de arriba. */
    private final DetailLayout.Back back;
    /** El resultado de la búsqueda que se está viendo; null con una VN de la biblioteca. */
    private final SearchHit previewHit;
    /** PREVIEW hasta que se añade la VN; entonces pasa a LIBRARY sin cambiar de pantalla. */
    private DetailLayout.Mode mode;

    // --- cabecera
    @FXML private ScrollPane scroll;
    @FXML private VBox pageContent;
    @FXML private HBox headerRow;
    @FXML private VBox noticeBox;
    @FXML private Button backButton;
    @FXML private StackPane coverBox;
    @FXML private Label titleLabel;
    @FXML private Label altTitleLabel;
    @FXML private Label metaLabel;
    @FXML private Label devStatusPill;
    @FXML private FlowPane chipsRow;
    @FXML private VBox exeNoticeBox;
    @FXML private Button playButton;
    @FXML private Button optionsButton;
    @FXML private Button moreButton;
    @FXML private Button addButton;
    @FXML private Label notInLibraryNote;
    @FXML private FlowPane factCardsRow;
    @FXML private HBox refreshBox;
    @FXML private ProgressIndicator refreshSpinner;
    @FXML private Label refreshStatus;
    @FXML private FlowPane statsRow;
    @FXML private VBox tagsContainer;
    @FXML private Label descriptionLabel;
    @FXML private Hyperlink readMoreLink;
    // --- rutas y personajes
    @FXML private VBox routesContainer;
    @FXML private CheckBox showSpoilersCheck;
    @FXML private CheckBox showSensitiveCheck;
    @FXML private Label charactersSubtitle;
    @FXML private Label charactersStatus;
    @FXML private FlowPane charactersPane;

    private RoutesPane routesPane;
    private LaunchFlow launchFlow;
    private TagChips tagChips;
    /** Galería de capturas; null si la VN no tiene (o aún no se han cargado). */
    private ScreenshotGallery gallery;
    /** Dónde está la galería: true = tercera columna, false = debajo, null = aún sin colocar. */
    private Boolean galleryWide;
    /** Ancho útil de la página (sin márgenes). Ver {@link #initialize()}. */
    private final DoubleProperty pageWidth = new SimpleDoubleProperty();

    private LibraryEntry entry;
    /** Si siguen ahí el ejecutable y el programa de configuración (se mira en segundo plano). */
    private GameFiles files = new GameFiles(GameFiles.FileStatus.NOT_SET, GameFiles.FileStatus.NOT_SET);
    /** Segundos jugados (suma de sesiones), para la fila de datos. */
    private long playSeconds;
    /** «Opciones del juego» mientras está abierto (para pintarle los cambios); si no, null. */
    private GameOptionsDialog optionsDialog;
    /** true mientras se actualiza desde VNDB (el «⋯» no deja pedirlo otra vez). */
    private boolean refreshing;
    /** Cuenta atrás de «Esperando al límite de VNDB (1:42)…». */
    private Timeline refreshCountdown;
    /** Borra «✓ Actualizado» a los 3 segundos. */
    private final PauseTransition refreshDoneHide = new PauseTransition(javafx.util.Duration.seconds(3));
    private StatusPicker statusPicker;
    private ShelfChips shelfChips;
    /** Todas las estanterías (para el menú y para comprobar el nombre de una nueva). */
    private List<Shelf> allShelves = List.of();
    private boolean descriptionExpanded = false;
    /** La descripción entera, con sus párrafos (la etiqueta enseña la recortada o esta). */
    private String descriptionText = "";
    /** true mientras se está lanzando (entre pulsar Jugar y que el juego arranque). */
    private boolean launching = false;
    /** Personajes cargados (todos, incluidos los spoiler); null mientras se cargan. */
    private List<VnCharacter> characters;
    /** Rutas actuales de la VN. */
    private List<Route> routes = List.of();
    /** Etiquetas y capturas; null mientras se cargan. */
    private VnDetails details;
    /** Personajes spoiler que el usuario ha destapado uno a uno con "Mostrar". */
    private final Set<String> revealedSpoilers = new HashSet<>();

    private VnDetailController(AppContext ctx, Navigator navigator, Consumer<String> urlOpener, String vnId,
                               DetailLayout.Back back, SearchHit previewHit) {
        this.ctx = ctx;
        this.navigator = navigator;
        this.urlOpener = urlOpener;
        this.vnId = vnId;
        this.back = back;
        this.previewHit = previewHit;
        this.mode = previewHit == null ? DetailLayout.Mode.LIBRARY : DetailLayout.Mode.PREVIEW;
    }

    /** La ficha de una VN de la biblioteca; «‹» vuelve a {@code back}. */
    static VnDetailController library(AppContext ctx, Navigator navigator, Consumer<String> urlOpener,
                                      String vnId, DetailLayout.Back back) {
        return new VnDetailController(ctx, navigator, urlOpener, vnId, back, null);
    }

    /** La vista previa de un resultado de la búsqueda; «‹ Buscar» vuelve a ella tal como estaba. */
    static VnDetailController preview(AppContext ctx, Navigator navigator, Consumer<String> urlOpener,
                                      SearchHit hit) {
        return new VnDetailController(ctx, navigator, urlOpener, hit.vn().id(), DetailLayout.Back.SEARCH, hit);
    }

    @FXML
    private void initialize() {
        launchFlow = new LaunchFlow(ctx, navigator, playButton);
        // Fila de chips: primero el estado y detrás las estanterías con su «+»
        statusPicker = new StatusPicker(this::onStatusChosen);
        statusPicker.setDisable(true); // hasta que se cargue la VN
        chipsRow.getChildren().add(statusPicker);
        shelfChips = new ShelfChips(chipsRow, this::addToShelf, this::removeFromShelf, this::createShelfAndAdd);
        // Botones cuadrados con icono: engranaje (Opciones del juego) y «⋯» (Más opciones)
        optionsButton.setGraphic(Icons.gear());
        optionsButton.setTooltip(new Tooltip(OPTIONS_TOOLTIP));
        moreButton.setGraphic(Icons.moreDots());
        moreButton.setTooltip(new Tooltip(MORE_TOOLTIP));
        for (Button button : List.of(playButton, optionsButton, moreButton)) {
            button.setDisable(true); // hasta que se cargue la VN
        }
        addButton.setGraphic(Icons.plus());
        addButton.setGraphicTextGap(10);
        backButton.setText(back.label());
        backButton.setGraphic(Icons.chevronLeft());
        refreshSpinner.setVisible(false);
        refreshDoneHide.setOnFinished(event -> clearRefreshStatus());

        // La zona de avisos, solo cuando tiene alguno
        noticeBox.managedProperty().bind(Bindings.isNotEmpty(noticeBox.getChildren()));
        // La descripción se recorta a 3 líneas: depende del ancho, así que se recalcula al cambiar
        descriptionLabel.widthProperty().addListener((obs, old, width) -> fitDescription());

        // Rutas: un componente propio (RoutesPane) que avisa cuando cambian las rutas.
        routesPane = new RoutesPane(ctx.routeService(), ctx.background(), ctx.imageCache(),
                ctx.contentFilter(), vnId);
        routesPane.setOnRoutesChanged(changed -> {
            routes = changed;
            renderStats();
            renderStatus();             // el estado automático depende de las rutas
            navigator.refreshSidebar(); // y los contadores de la barra, del estado
            renderCharacters(); // actualizar "Tiene ruta" / "Marcar con ruta"
        });
        routesContainer.getChildren().add(routesPane);

        // Ancho de la página para colocar la galería. Se mide el "viewport" del ScrollPane (la
        // parte visible), que depende solo de la ventana: el ancho del contenido no sirve, porque
        // con la galería a la derecha el contenido no puede encoger por debajo de las tres columnas.
        scroll.viewportBoundsProperty().addListener((obs, old, bounds) -> pageWidth.set(
                bounds.getWidth() - pageContent.getPadding().getLeft() - pageContent.getPadding().getRight()));
        pageWidth.addListener((obs, old, width) -> placeGallery());

        // Etiquetas: pulsar una abre la biblioteca filtrada por ella
        tagChips = new TagChips(navigator::showLibraryWithTag);
        tagsContainer.getChildren().add(tagChips);
        show(tagsContainer, false); // hasta que se carguen (sin ellas no deja hueco)

        // Personajes: se cargan a la vez, en otra tarea (la primera vez tardan: VNDB + imágenes).
        // «Mostrar spoilers» vale también para las etiquetas.
        showSpoilersCheck.selectedProperty().addListener((obs, oldValue, selected) -> {
            renderCharacters();
            renderTags();
        });
        // Valor inicial de "Mostrar spoilers": el de Ajustes → Contenido
        BackgroundTasks.run(ctx.background(), () -> ctx.settingsService().showSpoilers(),
                showSpoilersCheck::setSelected, error -> { });
        showSensitiveCheck.selectedProperty().addListener((obs, oldValue, selected) -> renderCharacters());

        applyMode();
        if (mode == DetailLayout.Mode.PREVIEW) {
            startPreview();
        } else {
            startLibrary();
            loadDetails();
            loadCharacters();
        }
    }

    // =========================================================== vista previa y biblioteca

    /** Enseña u oculta cada parte de la ficha según el modo (lo decide {@link DetailLayout}). */
    private void applyMode() {
        DetailLayout.Sections sections = DetailLayout.sections(mode);
        show(chipsRow, sections.statusAndShelves());
        show(playButton, sections.playActions());
        show(optionsButton, sections.playActions());
        show(refreshBox, sections.playActions());
        show(addButton, sections.addAction());
        show(notInLibraryNote, sections.addAction());
        show(statsRow, sections.dataLine());
        show(factCardsRow, sections.factCards() && !factCardsRow.getChildren().isEmpty());
        show(exeNoticeBox, sections.exeNotice() && files.exeMissing());
        show(routesContainer, sections.routes());
        show(devStatusPill, sections.factCards() && !devStatusPill.getText().isEmpty());
        // 330 de portada y, en la biblioteca, 50 más reservados para «Cambiar portada»
        coverBox.setMinHeight(sections.changeCover() ? 380 : 330);
        tagChips.setClickable(sections.tagsClickable());
        charactersSubtitle.setText(sections.characterRoutes()
                ? Messages.text("detail.rol_primary_vndb_marca_cuales") : CHARACTERS_SUBTITLE_PREVIEW);
    }

    /** Lo que solo tiene la ficha de la biblioteca: estanterías, la VN guardada, partidas y rutas. */
    private void startLibrary() {
        loadShelves();
        loadHeader();
        reloadPlayData(); // tiempo jugado (suma de sesiones)
        routesPane.reload();
    }

    /**
     * La vista previa: los datos del resultado se pintan ya (ya los tenemos de la búsqueda) y, a la
     * vez, se guardan la VN y lo que se vio de ella. Etiquetas, capturas y personajes se leen de la
     * base de datos y necesitan la VN guardada, así que se cargan cuando está.
     */
    private void startPreview() {
        VisualNovel vn = previewHit.vn();
        renderPreviewVn(vn);
        moreButton.setDisable(false);
        BackgroundTasks.run(ctx.background(),
                () -> {
                    ctx.previewService().remember(vn, ctx.catalogService().cachedDetails(vnId).orElse(null));
                    return null;
                },
                saved -> {
                    if (mode == DetailLayout.Mode.PREVIEW) { // por si se añadió mientras tanto
                        loadDetails();
                        loadCharacters();
                    }
                },
                Messages.text("detail.no_ha_podido_guardar_ficha"));
    }

    /** Título, desarrollador, estado de desarrollo, tarjetas, portada y descripción del resultado. */
    private void renderPreviewVn(VisualNovel vn) {
        boolean sensitive = ctx.contentFilter().isSensitive(vn.imageSexual(), vn.imageViolence());
        coverBox.getChildren().setAll(
                new CoverView(vn.imageUrl(), sensitive, 220, 330, ctx.names().title(vn)).revealOnClick());
        titleLabel.setText(ctx.names().title(vn));
        String otherName = ctx.names().subtitle(vn);
        altTitleLabel.setText(otherName == null ? "" : otherName);
        altTitleLabel.setManaged(otherName != null);
        metaLabel.setText(SearchController.meta(vn));
        String devStatus = VnFacts.devStatus(previewHit.stats().devStatus());
        devStatusPill.setText(devStatus == null ? "" : devStatus);
        renderDescription(vn.description());

        factCardsRow.getChildren().clear();
        for (DetailLayout.FactCard card : DetailLayout.factCards(previewHit.stats())) {
            Label label = new Label(card.label());
            label.getStyleClass().add("fact-label");
            Label value = new Label(card.value());
            value.getStyleClass().add("fact-value");
            value.setWrapText(true);
            value.setMaxWidth(380);
            VBox box = new VBox(4, label, value);
            box.getStyleClass().add("fact-card");
            factCardsRow.getChildren().add(box);
        }
        applyMode(); // las tarjetas y la etiqueta de estado ya existen: mostrarlas
    }

    /** «Añadir a la biblioteca»: se guarda la VN y la misma ficha pasa a ser la de la biblioteca. */
    @FXML
    private void onAdd() {
        VisualNovel vn = previewHit.vn();
        addButton.setDisable(true);
        addButton.setText(ADDING);
        BackgroundTasks.run(ctx.background(),
                () -> {
                    ctx.previewService().remember(vn, ctx.catalogService().cachedDetails(vnId).orElse(null));
                    ctx.libraryService().addToLibrary(vn);
                    return null;
                },
                added -> switchToLibrary(),
                error -> {
                    addButton.setDisable(false);
                    addButton.setText(ADD);
                    ErrorReporter.report(Messages.text("detail.no_ha_podido_anadir_novela"), error);
                });
    }

    /**
     * Se ha quitado de la biblioteca una VN que se había visto como vista previa: la misma ficha vuelve
     * a ser la vista previa, en el sitio (en vez de mandar a la biblioteca).
     */
    private void switchToPreview() {
        mode = DetailLayout.Mode.PREVIEW;
        entry = null;
        files = new GameFiles(GameFiles.FileStatus.NOT_SET, GameFiles.FileStatus.NOT_SET);
        noticeBox.getChildren().clear();
        addButton.setDisable(false);
        addButton.setText(ADD);
        moreButton.setDisable(false);
        renderPreviewVn(previewHit.vn()); // portada de VNDB, tarjetas y estado; también aplica el modo
        renderTags();
        renderCharacters(); // sin «Marcar con ruta»
        navigator.refreshSidebar();
    }

    /**
     * La VN acaba de entrar en la biblioteca: la ficha pasa a ser la de la biblioteca, en el sitio.
     * Las tarjetas dejan su lugar a la línea de datos («sin partidas todavía · sin rutas»).
     */
    private void switchToLibrary() {
        mode = DetailLayout.Mode.LIBRARY;
        applyMode();
        navigator.refreshSidebar(); // cambia el número de «Pendientes»
        startLibrary();
        renderTags();       // ahora se pueden pulsar
        renderCharacters(); // y con «Marcar con ruta»
    }

    /** Personajes: la primera vez tardan (VNDB + imágenes); después salen de la base de datos. */
    private void loadCharacters() {
        charactersStatus.setText(Messages.text("detail.cargando_personajes"));
        charactersStatus.setManaged(true);
        BackgroundTasks.run(ctx.background(), () -> ctx.characterService().getPrimaryCharacters(vnId),
                loaded -> {
                    characters = loaded;
                    renderCharacters();
                },
                error -> {
                    // Sin conexión la primera vez: aviso en su sitio. Otro error no debería pasar.
                    if (ErrorReporter.isExpected(error)) {
                        charactersStatus.setText(String.format(CHARACTERS_ERROR, error.getMessage()));
                    } else {
                        charactersStatus.setText("");
                        ErrorReporter.report(Messages.text("detail.no_han_podido_cargar_personajes"), error);
                    }
                });
    }

    /**
     * Etiquetas y capturas: la primera vez se piden a VNDB (1 petición, como los personajes);
     * después salen de la base de datos, también sin conexión.
     */
    private void loadDetails() {
        BackgroundTasks.run(ctx.background(), () -> ctx.vnDetailsService().get(vnId),
                loaded -> {
                    details = loaded;
                    renderTags();
                    renderGallery();
                },
                error -> {
                    if (!ErrorReporter.isExpected(error)) {
                        ErrorReporter.report(Messages.text("detail.no_han_podido_cargar_etiquetas"), error);
                        return;
                    }
                    // Sin conexión la primera vez: se vuelven a pedir al abrir la ficha otra vez
                    Label message = new Label(Messages.text("detail.no_han_podido_cargar_etiquetas_2"));
                    message.getStyleClass().add("muted");
                    message.setWrapText(true);
                    tagsContainer.getChildren().setAll(message);
                    show(tagsContainer, true);
                });
    }

    private void renderTags() {
        if (details == null) {
            return;
        }
        boolean showSexual = ctx.contentFilter().level() == BlurLevel.NONE;
        List<VnTag> tags = details.tagsToShow(showSpoilersCheck.isSelected(), showSexual);
        tagChips.setTags(tags);
        tagsContainer.getChildren().setAll(tagChips); // por si antes había un aviso de error
        show(tagsContainer, !tags.isEmpty());       // sin etiquetas, la sección no se ve
    }

    /** Crea la galería con las capturas (o la quita si no hay ninguna) y la coloca. */
    private void renderGallery() {
        if (gallery != null) {
            ((Pane) gallery.getParent()).getChildren().remove(gallery);
            gallery = null;
        }
        if (details.screenshots().isEmpty()) {
            return; // sin capturas no hay galería: la información ocupa ese sitio
        }
        ScreenshotSet shots = new ScreenshotSet(details.screenshots(), ctx.screenshotService(),
                ctx.background(), ctx.contentFilter());
        ScreenshotGallery created = new ScreenshotGallery(shots);
        created.setMaxHeight(Region.USE_PREF_SIZE); // en la fila de la cabecera, que no la estire
        // Clic en la captura principal: visor a pantalla completa. Al cerrarlo, la galería se queda
        // en la última captura que se vio.
        created.setOnOpen(index -> ScreenshotViewer.show(scroll, titleLabel.getText(), shots, index,
                created::select));
        gallery = created;
        galleryWide = null; // colocarla aunque no cambie el ancho
        placeGallery();
    }

    /**
     * Pone la galería como tercera columna de la cabecera (si caben las tres) o debajo de ella,
     * alineada a la izquierda y con 680 px como mucho. Se llama con cada cambio de ancho, pero solo
     * mueve la galería cuando se cruza el umbral (THREE_COLUMNS_MIN), no en cada píxel.
     */
    private void placeGallery() {
        if (gallery == null || pageWidth.get() <= 0) {
            return;
        }
        boolean wide = pageWidth.get() >= THREE_COLUMNS_MIN;
        if (galleryWide != null && galleryWide == wide) {
            return;
        }
        galleryWide = wide;
        if (gallery.getParent() != null) {
            ((Pane) gallery.getParent()).getChildren().remove(gallery);
        }
        if (wide) {
            // Ancho: lo que sobre tras la portada y 400 px de información, entre 520 y 680. Va
            // enlazado (binding) al ancho de la página: se recalcula solo, sin mover nada.
            DoubleBinding width = Bindings.createDoubleBinding(() -> Math.clamp(
                    pageWidth.get() - COVER_COLUMN - 2 * COLUMN_GAP - INFO_MIN, GALLERY_MIN, GALLERY_MAX), pageWidth);
            // min = pref = max: así la HBox, cuando le falta sitio, solo encoge la información
            gallery.minWidthProperty().bind(width);
            gallery.prefWidthProperty().bind(width);
            gallery.maxWidthProperty().bind(width);
            headerRow.getChildren().add(gallery);
        } else {
            gallery.minWidthProperty().unbind();
            gallery.prefWidthProperty().unbind();
            gallery.maxWidthProperty().unbind();
            gallery.setMinWidth(0);
            gallery.setPrefWidth(GALLERY_MAX);
            gallery.setMaxWidth(GALLERY_MAX); // la VBox la estira hasta aquí, a la izquierda
            pageContent.getChildren().add(pageContent.getChildren().indexOf(headerRow) + 1, gallery);
        }
    }

    // =========================================================== cabecera

    /** La VN leída de la base de datos y si siguen ahí sus archivos (mirado en el mismo hilo de fondo). */
    private record Loaded(LibraryEntry entry, GameFiles files) {
    }

    /** Lee la VN y pinta la cabecera. */
    private void loadHeader() {
        BackgroundTasks.run(ctx.background(),
                () -> ctx.libraryService().find(vnId).map(e -> new Loaded(e, GameFiles.of(e))),
                found -> {
                    if (found.isEmpty()) {
                        navigator.showLibrary(); // ya no está en la biblioteca
                        return;
                    }
                    renderVn(found.get().entry());
                    renderLaunchInfo(found.get());
                    optionsButton.setDisable(false);
                    moreButton.setDisable(false);
                },
                Messages.text("detail.no_ha_podido_cargar_ficha"));
    }

    /**
     * Portada (la elegida en la galería o la de VNDB) con su control «Cambiar portada» debajo, y
     * los datos de la VN que vienen de VNDB: títulos, desarrollador y descripción.
     */
    private void renderVn(LibraryEntry loaded) {
        VisualNovel vn = loaded.vn();
        // Si es sensible, clic en la portada para mostrarla u ocultarla
        CoverView cover = new CoverView(Covers.file(ctx, loaded), Covers.sensitive(ctx, loaded), 220, 330, ctx.names().title(vn))
                .revealOnClick();
        // Debajo, a 6 px, el control para cambiarla: siempre ocupa sus 44 px (50 en total con la
        // separación), así que al abrirse no mueve nada
        CoverChanger changer = new CoverChanger(220, () -> CoverGallery.show(playButton, ctx, loaded, () -> {
            loadHeader();               // pinta la portada nueva
            navigator.refreshSidebar(); // y en «Recientes»
        }));
        coverBox.getChildren().setAll(new VBox(CoverChanger.GAP, cover, changer));

        titleLabel.setText(ctx.names().title(vn));
        routesPane.setVnTitle(ctx.names().title(vn));
        String otherName = ctx.names().subtitle(vn);
        altTitleLabel.setText(otherName == null ? "" : otherName);
        altTitleLabel.setManaged(otherName != null);
        metaLabel.setText(SearchController.meta(vn));
        renderDescription(vn.description());
    }

    /**
     * Parte de la cabecera que cambia al configurar o lanzar el juego. La ruta del ejecutable ya
     * no se ve en la ficha: va en el tooltip de «Jugar» y en «Opciones del juego».
     */
    private void renderLaunchInfo(Loaded loaded) {
        entry = loaded.entry();
        files = loaded.files();
        playButton.setTooltip(entry.hasExecutable() ? new Tooltip(entry.exePath()) : null);
        renderPlayButton();
        renderExeNotice();
        renderStatus();
        renderStats();
        if (optionsDialog != null) {
            optionsDialog.update(entry, files); // si está abierto, que enseñe lo recién guardado
        }
    }

    /**
     * Si el ejecutable ya no está (juego movido o desinstalado): aviso en rojo entre los chips y
     * las acciones, con la ruta y «Buscar el .exe». Si lo que falta es el programa de
     * configuración, no se avisa aquí: solo se marca en «Opciones del juego».
     */
    private void renderExeNotice() {
        exeNoticeBox.getChildren().clear();
        show(exeNoticeBox, files.exeMissing());
        if (!files.exeMissing()) {
            return;
        }
        SVGPath icon = new SVGPath();
        icon.setContent(MISSING_ICON);
        icon.getStyleClass().add("exe-notice-icon");
        Label title = new Label(EXE_MISSING_TITLE);
        title.getStyleClass().add("exe-notice-title");
        Label path = new Label(entry.exePath());
        path.getStyleClass().addAll("mono", "exe-notice-path");
        path.setTextOverrun(OverrunStyle.LEADING_ELLIPSIS);
        path.setTooltip(new Tooltip(entry.exePath()));
        path.setMinWidth(0);
        VBox texts = new VBox(2, title, path);
        texts.setMinWidth(0);
        HBox.setHgrow(texts, Priority.ALWAYS);
        Button find = new Button(FIND_EXE);
        find.setMinWidth(Region.USE_PREF_SIZE);
        find.setOnAction(event -> launchFlow.chooseExecutable(vnId, ctx.names().title(entry.vn()), entry.exePath(),
                this::reloadPlayData));
        HBox notice = new HBox(14, icon, texts, find);
        notice.setAlignment(Pos.CENTER_LEFT);
        notice.getStyleClass().add("exe-notice");
        exeNoticeBox.getChildren().add(notice);
    }

    /**
     * El selector «Estado»: el fijado a mano (si hay) y el que saldría solo con las rutas y las
     * partidas. Se vuelve a pintar al cambiar las rutas o al jugar.
     */
    private void renderStatus() {
        if (entry == null) {
            return;
        }
        PlayStatus automatic = PlayStatus.of(RouteSummary.of(routes), entry.lastPlayedAt());
        statusPicker.setValue(entry.statusOverride(), automatic);
        statusPicker.setDisable(false);
    }

    // =========================================================== Estanterías

    /** Las estanterías de esta VN y todas (en segundo plano). */
    private void loadShelves() {
        record Shelves(List<Shelf> mine, List<Shelf> all) {
        }
        BackgroundTasks.run(ctx.background(),
                () -> new Shelves(ctx.shelfService().shelvesOf(vnId), ctx.shelfService().findAll()),
                loaded -> {
                    allShelves = loaded.all();
                    shelfChips.setShelves(loaded.mine(), loaded.all());
                },
                Messages.text("detail.no_han_podido_leer_estanterias"));
    }

    /** Se ha cambiado alguna estantería desde la barra lateral (nombre, color, borrada...). */
    @Override
    public void shelvesChanged() {
        if (mode == DetailLayout.Mode.LIBRARY) { // la vista previa no tiene estanterías
            loadShelves();
        }
    }

    private void addToShelf(Shelf shelf) {
        saveShelves(() -> ctx.shelfService().addVn(shelf.id(), vnId));
    }

    private void removeFromShelf(Shelf shelf) {
        saveShelves(() -> ctx.shelfService().removeVn(shelf.id(), vnId));
    }

    /** «+ Nueva estantería…» en el menú: se crea y la VN entra directamente en ella. */
    private void createShelfAndAdd() {
        ShelfDialog.create(chipsRow, allShelves).ifPresent(result -> saveShelves(() -> {
            Shelf created = ctx.shelfService().create(result.name(), result.color());
            ctx.shelfService().addVn(created.id(), vnId);
        }));
    }

    /** Guarda en segundo plano; después, chips de la ficha y contadores de la barra al día. */
    private void saveShelves(ShelfWork work) {
        BackgroundTasks.run(ctx.background(),
                () -> {
                    work.run();
                    return null;
                },
                done -> navigator.shelvesChanged(), // también vuelve a pintar estos chips
                Messages.text("detail.no_ha_podido_guardar_estanteria"));
    }

    /** Trabajo con las estanterías que puede lanzar SQLException (un Runnable normal no puede). */
    @FunctionalInterface
    private interface ShelfWork {
        void run() throws java.sql.SQLException;
    }

    /** Elegido en el selector: un estado fijado a mano, o null para volver a «Automático». */
    private void onStatusChosen(PlayStatus status) {
        BackgroundTasks.run(ctx.background(),
                () -> {
                    ctx.libraryService().setStatus(vnId, status);
                    return status;
                },
                saved -> {
                    reloadPlayData();           // vuelve a leer la VN (con su estado) y lo pinta
                    navigator.refreshSidebar(); // los contadores de cada estado
                },
                Messages.text("detail.no_ha_podido_guardar_estado"));
    }

    /** Muestra u oculta un nodo sin que ocupe sitio cuando está oculto. */
    private static void show(javafx.scene.Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }

    /**
     * «Jugar» (con su triángulo), «Lanzando...» o «Jugando...». Sin ejecutable elegido, el botón principal es
     * «Elegir ejecutable»; con uno que ya no está, «Jugar» se queda desactivado (el aviso de
     * encima explica por qué y deja buscarlo).
     */
    private void renderPlayButton() {
        boolean running = ctx.launchService().isRunning(vnId);
        boolean noExe = entry != null && !entry.hasExecutable();
        boolean plain = running || launching || noExe;
        playButton.setText(running ? Messages.text("detail.jugando") : launching ? Messages.text("detail.lanzando") : noExe ? CHOOSE_EXE : PLAY);
        playButton.setGraphic(plain ? null : Icons.play());
        playButton.setGraphicTextGap(10);
        playButton.setDisable(entry == null || running || launching || files.exeMissing());
    }

    /** Recarga los datos de juego: última partida y tiempo total (en segundo plano). */
    private void reloadPlayData() {
        // Un record local: solo existe dentro de este método, para devolver dos valores juntos
        record PlayData(Optional<Loaded> loaded, long seconds) {
        }
        BackgroundTasks.run(ctx.background(),
                () -> new PlayData(ctx.libraryService().find(vnId).map(e -> new Loaded(e, GameFiles.of(e))),
                        ctx.libraryService().totalPlaySeconds(vnId)),
                data -> {
                    playSeconds = data.seconds();
                    data.loaded().ifPresent(this::renderLaunchInfo);
                },
                Messages.text("detail.no_ha_podido_leer_tiempo"));
    }

    /**
     * La fila de datos: «37 min jugados · última partida hace 3 h · 0 de 4 rutas», con los valores
     * en negrita, los puntos en -vn-faint y la barra de las rutas al lado.
     */
    private void renderStats() {
        if (entry == null) {
            return;
        }
        RouteProgress progress = ctx.routeService().progressOf(routes);
        String lastPlayed = ctx.launchService().isRunning(vnId) ? PLAYING_NOW
                : entry.lastPlayedAt() == null ? NEVER_PLAYED
                : String.format(LAST_PLAYED, RelativeTime.format(entry.lastPlayedAt(), Instant.now(),
                        ZoneId.systemDefault()));
        String routeText = progress.total() == 0 ? NO_ROUTES
                : String.format(ROUTES, progress.completed(), progress.total());
        List<Node> parts = RichText.blocks(List.of(
                String.format(PLAYED, PlayTime.format(playSeconds)), lastPlayed, routeText));
        if (progress.total() > 0) {
            // La barra va pegada a «0 de 4 rutas»: si salta de línea, salta con ella
            ProgressBar bar = new ProgressBar(progress.fraction());
            bar.getStyleClass().addAll("thin-bar", "routes-mini-bar");
            bar.setMinWidth(80);
            bar.setPrefWidth(80);
            bar.setMaxWidth(80);
            HBox routesPart = new HBox(12, parts.getLast(), bar);
            routesPart.setAlignment(Pos.CENTER_LEFT);
            parts.set(parts.size() - 1, routesPart);
        }
        statsRow.getChildren().setAll(parts);
    }

    private void renderDescription(String description) {
        boolean empty = description == null || description.isBlank();
        descriptionText = empty ? Messages.text("detail.sin_descripcion") : description;
        fitDescription();
    }

    /**
     * Recorta la descripción a {@link #DESCRIPTION_LINES} líneas (con «…» al final) y enseña «Leer
     * más» solo si de verdad no cabe. Cuántas líneas ocupa depende del ancho, así que se mide con un
     * Text igual que la etiqueta (misma letra, interlineado y ancho) cada vez que cambia el ancho.
     */
    private void fitDescription() {
        double width = descriptionLabel.getWidth();
        if (width <= 0) {
            descriptionLabel.setText(descriptionText);
            return; // aún sin colocar: se vuelve a llamar cuando tenga ancho
        }
        Text probe = new Text(descriptionText);
        probe.setFont(descriptionLabel.getFont());
        probe.setLineSpacing(descriptionLabel.getLineSpacing());
        probe.setWrappingWidth(width);
        double fullHeight = probe.getLayoutBounds().getHeight();
        probe.setText(String.join("\n", java.util.Collections.nCopies(DESCRIPTION_LINES, "Ag")));
        // + un interlineado: la etiqueta lo cuenta también detrás de la última línea al recortar
        double maxHeight = probe.getLayoutBounds().getHeight() + descriptionLabel.getLineSpacing();
        boolean overflows = fullHeight > maxHeight + 1;
        // Recortada, los párrafos van seguidos: una línea en blanco gastaría una de las tres
        descriptionLabel.setText(overflows && !descriptionExpanded
                ? descriptionText.replaceAll("\\s*\\n+\\s*", " ") : descriptionText);
        show(readMoreLink, overflows);
        readMoreLink.setText(descriptionExpanded ? Messages.text("detail.leer_menos") : Messages.text("detail.leer_mas"));
        // Con un alto máximo, la etiqueta corta el texto ella sola y pone «…» al final
        descriptionLabel.setMaxHeight(overflows && !descriptionExpanded ? Math.ceil(maxHeight) : Region.USE_PREF_SIZE);
    }

    @FXML
    private void onToggleDescription() {
        descriptionExpanded = !descriptionExpanded;
        fitDescription();
    }

    private void onOpenVndb() {
        urlOpener.accept("https://vndb.org/" + vnId);
    }

    /**
     * «⋯» (Más opciones): abrir el programa de configuración (si hay uno), ver en VNDB, actualizar
     * desde VNDB y, separado y en rojo, quitar de la biblioteca.
     */
    @FXML
    private void onMore() {
        ContextMenu menu = new ContextMenu();
        menu.getStyleClass().add("more-menu");
        List<DetailLayout.MenuEntry> entries = DetailLayout.menu(mode, entry != null && entry.hasConfigExecutable());
        for (int i = 0; i < entries.size(); i++) {
            DetailLayout.MenuEntry which = entries.get(i);
            // Raya tras el programa de configuración y antes de «Quitar» (que además va en rojo)
            if (which == DetailLayout.MenuEntry.REMOVE && i > 0) {
                menu.getItems().add(new SeparatorMenuItem());
            }
            menu.getItems().add(menuItemFor(which));
            if (which == DetailLayout.MenuEntry.OPEN_CONFIG && i < entries.size() - 1) {
                menu.getItems().add(new SeparatorMenuItem());
            }
        }
        menu.show(moreButton, Side.BOTTOM, 0, 6);
    }

    private MenuItem menuItemFor(DetailLayout.MenuEntry which) {
        return switch (which) {
            case OPEN_CONFIG -> menuItem(OPEN_CONFIG, this::onOpenConfig);
            case OPEN_VNDB -> menuItem(OPEN_VNDB, this::onOpenVndb);
            case REFRESH -> {
                MenuItem refresh = menuItem(REFRESH, this::onRefresh);
                refresh.setDisable(refreshing);
                yield refresh;
            }
            case REMOVE -> {
                MenuItem remove = menuItem(REMOVE, this::onRemove);
                remove.getStyleClass().add("danger-item");
                yield remove;
            }
        };
    }

    private static MenuItem menuItem(String text, Runnable action) {
        MenuItem item = new MenuItem(text);
        item.setOnAction(event -> action.run());
        return item;
    }

    /**
     * "Actualizar desde VNDB": vuelve a pedir la ficha, los personajes y las etiquetas y capturas,
     * y repinta la pantalla.
     * Las rutas, el tiempo de juego y el ejecutable no cambian (son datos del usuario).
     */
    private void onRefresh() {
        noticeBox.getChildren().clear();
        refreshing = true;
        showRefreshProgress();
        BackgroundTasks.run(ctx.background(), () -> ctx.refreshService().refresh(vnId),
                result -> {
                    refreshing = false;
                    if (!result.found()) {
                        clearRefreshStatus();
                        noticeBox.getChildren().setAll(new Notice(Notice.Kind.WARNING)
                                .title(Messages.text("detail.vndb_ya_no_tiene_esta"))
                                .text(Messages.text("detail.puede_hayan_borrado_o_unido")));
                        return;
                    }
                    showRefreshDone();
                    loadHeader();
                    loadCharacters();
                    loadDetails();
                    navigator.refreshSidebar(); // la portada o el título pueden haber cambiado
                },
                error -> {
                    refreshing = false;
                    clearRefreshStatus(); // los errores van en su aviso, no en esta línea
                    noticeBox.getChildren().setAll(Notice.vndbError(error, this::onRefresh));
                });
    }

    /**
     * A la derecha del «⋯», mientras se actualiza: un indicador de carga y «Actualizando…» o, si
     * hay que esperar por el límite de VNDB, «Esperando al límite de VNDB (1:42)…» con la cuenta
     * atrás (la tarea espera sola; esto solo lo cuenta).
     */
    private void showRefreshProgress() {
        refreshDoneHide.stop();
        refreshStatus.getStyleClass().remove("done");
        refreshStatus.setGraphic(null);
        refreshSpinner.setVisible(true);
        stopCountdown();
        Runnable tick = () -> {
            Duration wait = ctx.rateLimiter().timeUntilAvailable();
            refreshStatus.setText(wait.isZero() ? REFRESHING
                    : String.format(WAITING, wait.toMinutes(), wait.toSecondsPart()));
            if (wait.isZero()) {
                stopCountdown();
            }
        };
        tick.run();
        if (!ctx.rateLimiter().timeUntilAvailable().isZero()) {
            refreshCountdown = new Timeline(new KeyFrame(javafx.util.Duration.seconds(1), event -> tick.run()));
            refreshCountdown.setCycleCount(Timeline.INDEFINITE);
            refreshCountdown.play();
        }
    }

    /** «Actualizado» con su ✓, en azul, que se va solo a los 3 segundos. */
    private void showRefreshDone() {
        stopCountdown();
        refreshSpinner.setVisible(false);
        refreshStatus.setText(REFRESHED);
        refreshStatus.setGraphic(Icons.check());
        refreshStatus.getStyleClass().add("done");
        refreshDoneHide.playFromStart();
    }

    private void clearRefreshStatus() {
        stopCountdown();
        refreshSpinner.setVisible(false);
        refreshStatus.setText("");
        refreshStatus.setGraphic(null);
        refreshStatus.getStyleClass().remove("done");
    }

    private void stopCountdown() {
        if (refreshCountdown != null) {
            refreshCountdown.stop();
            refreshCountdown = null;
        }
    }

    // =========================================================== lanzar el juego

    @FXML
    private void onPlay() {
        if (entry == null) {
            return;
        }
        if (!entry.hasExecutable()) {
            // «Elegir ejecutable»: el selector de archivos; al guardarlo, el botón pasa a «Jugar»
            launchFlow.chooseExecutable(vnId, ctx.names().title(entry.vn()), null, this::reloadPlayData);
            return;
        }
        launching = true;
        renderPlayButton();
        launchFlow.play(vnId, ctx.names().title(entry.vn()),
                () -> {
                    launching = false;
                    reloadPlayData();   // última partida + botón "Jugando..."
                    navigator.refreshSidebar(); // "Recientes" y estantería "Jugando"
                },
                () -> {
                    launching = false;
                    reloadPlayData();   // puede haber cambiado el ejecutable o LE en el intento
                });
    }

    /** Un juego se ha abierto o cerrado (aviso de MainController). */
    @Override
    public void playtimeChanged(String changedVnId) {
        if (mode == DetailLayout.Mode.LIBRARY && vnId.equals(changedVnId)) {
            reloadPlayData();
        }
    }

    // =========================================================== Opciones del juego

    /** Engranaje: ejecutable, programa de configuración y Locale Emulator (GameOptionsDialog). */
    @FXML
    private void onOptions() {
        if (entry == null) {
            return;
        }
        optionsDialog = new GameOptionsDialog(optionsButton, entry, files, new GameOptionsDialog.Actions() {
            @Override
            public void chooseExecutable(Node owner) {
                // Con un LaunchFlow anclado al diálogo: el selector de archivos sale encima de él
                new LaunchFlow(ctx, navigator, owner).chooseExecutable(vnId, ctx.names().title(entry.vn()),
                        entry.exePath(), VnDetailController.this::reloadPlayData);
            }

            @Override
            public void chooseConfig(Node owner) {
                // Empieza en la carpeta del programa actual o, si no hay, en la del juego
                String startFrom = entry.hasConfigExecutable() ? entry.configExePath() : entry.exePath();
                new LaunchFlow(ctx, navigator, owner).chooseConfig(vnId, ctx.names().title(entry.vn()), startFrom,
                        VnDetailController.this::reloadPlayData);
            }

            @Override
            public void removeConfig() {
                onRemoveConfig();
            }

            @Override
            public void setLocaleEmulator(boolean use, Node owner) {
                onLocaleEmulatorToggled(use, owner);
            }
        });
        optionsDialog.showAndWait();
        optionsDialog = null;
    }

    /** «Abrir programa de configuración» en el «⋯». */
    private void onOpenConfig() {
        launchFlow.openConfig(vnId, ctx.names().title(entry.vn()), () -> { },
                this::reloadPlayData); // por si se eligió otro .exe en el diálogo de error
    }

    private void onRemoveConfig() {
        // Solo se olvida la ruta; el archivo no se toca. Por eso no hace falta confirmar.
        BackgroundTasks.run(ctx.background(), () -> {
                    ctx.launchService().setConfigExecutable(vnId, null);
                    return null;
                },
                ignored -> reloadPlayData(),
                Messages.text("detail.no_ha_podido_quitar_programa"));
    }

    /** El interruptor de «Opciones del juego». {@code owner}: un nodo del diálogo, para el aviso. */
    private void onLocaleEmulatorToggled(boolean selected, Node owner) {
        if (entry == null || selected == entry.useLocaleEmulator()) {
            return; // nada que guardar
        }
        BackgroundTasks.run(ctx.background(), () -> {
                    ctx.launchService().setUseLocaleEmulator(vnId, selected);
                    // Si se activa y no sabemos dónde está LEProc.exe, avisar ya
                    return selected && ctx.settingsService().localeEmulatorPath().isEmpty();
                },
                needsPath -> {
                    reloadPlayData();
                    if (needsPath) {
                        ModalDialog dialog = new ModalDialog(owner, 480)
                                .title(Messages.text("detail.falta_indicar_donde_esta_locale"), false)
                                .text(Messages.text("detail.elige_archivo_leproc_exe_ajustes"));
                        dialog.button("later", Messages.text("detail.mas_tarde"), ModalDialog.ButtonKind.SECONDARY);
                        dialog.button("settings", Messages.text("detail.ir_ajustes"), ModalDialog.ButtonKind.PRIMARY);
                        if ("settings".equals(dialog.showAndWait())) {
                            if (optionsDialog != null) {
                                optionsDialog.close(); // primero se cierra «Opciones del juego»
                            }
                            navigator.showSettings();
                        }
                    }
                },
                Messages.text("detail.no_ha_podido_guardar_opcion"));
    }

    // =========================================================== personajes

    /**
     * Dibuja las tarjetas de personaje. Los spoiler aparecen tapados ("Oculto por spoiler")
     * salvo que esté marcado "Mostrar spoilers" o se hayan destapado uno a uno.
     */
    private void renderCharacters() {
        if (characters == null) {
            return;
        }
        boolean showSpoilers = showSpoilersCheck.isSelected();
        boolean showSensitive = showSensitiveCheck.isSelected();
        boolean routeActions = DetailLayout.sections(mode).characterRoutes();
        // Ids de los personajes que ya tienen alguna ruta (un Set para buscar rápido)
        Set<String> withRoute = routes.stream()
                .map(Route::characterId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        charactersPane.getChildren().clear();
        for (VnCharacter vc : characters) {
            GameCharacter c = vc.character();
            Path file = c.imagePath() == null ? null : ctx.imageCache().resolve(c.imagePath());
            boolean hidden = vc.isSpoiler() && !showSpoilers && !revealedSpoilers.contains(c.id());
            CharacterCard.Options options = new CharacterCard.Options(hidden,
                    ctx.contentFilter().isSensitive(c.imageSexual(), c.imageViolence()),
                    showSensitive, withRoute.contains(c.id()));
            charactersPane.getChildren().add(new CharacterCard(vc, file, options,
                    routeActions ? () -> routesPane.addRouteFor(vc) : null,
                    () -> {
                        revealedSpoilers.add(c.id());
                        renderCharacters();
                    }));
        }
        // El diálogo de rutas solo ofrece personajes spoiler si se están mostrando
        if (routeActions) {
            routesPane.setCharacters(characters, showSpoilers);
        }

        long spoilerCount = characters.stream().filter(VnCharacter::isSpoiler).count();
        showSpoilersCheck.setVisible(spoilerCount > 0);
        showSpoilersCheck.setManaged(spoilerCount > 0);
        boolean anySensitive = characters.stream().map(VnCharacter::character)
                .anyMatch(ch -> ctx.contentFilter().isSensitive(ch.imageSexual(), ch.imageViolence()));
        showSensitiveCheck.setVisible(anySensitive);
        showSensitiveCheck.setManaged(anySensitive);
        charactersStatus.setText("");
        charactersStatus.setManaged(false);
        if (characters.isEmpty()) {
            // Estado vacío (empty-characters-dark.png): las rutas se pueden crear igualmente. En la vista
            // previa no hay rutas: solo se dice que no hay personajes.
            Button addRoute = new Button(Messages.text("detail.anadir_ruta"), Icons.plus());
            addRoute.setGraphicTextGap(10);
            addRoute.setOnAction(event -> routesPane.openCreateDialog());
            VBox empty = routeActions
                    ? EmptyState.create(null, NO_CHARACTERS_PREVIEW, addRoute,
                            Messages.text("detail.puedes_crear_rutas_igualmente_escribir"))
                    : EmptyState.create(null, NO_CHARACTERS_PREVIEW, null);
            empty.getStyleClass().add("empty-dashed");
            // Que ocupe todo el ancho de la sección
            empty.prefWidthProperty().bind(charactersPane.widthProperty());
            charactersPane.getChildren().setAll(empty);
        }
    }

    // =========================================================== otras acciones

    /**
     * «‹ Biblioteca»: vuelve a la biblioteca como estaba (con su filtro de estado o de etiqueta). Si se
     * vino de la búsqueda, «‹ Buscar»: vuelve a ella intacta, con sus resultados y su selección.
     */
    @FXML
    private void onBack() {
        if (back == DetailLayout.Back.SEARCH) {
            navigator.backToSearch();
        } else {
            navigator.backToLibrary();
        }
    }

    /** «Quitar de la biblioteca» en el «⋯». */
    private void onRemove() {
        LibraryRemoval.confirmAndRemove(ctx, moreButton, entry,
                () -> moreButton.setDisable(true),
                // Si se llegó por la vista previa, se vuelve a ella; si no, a la biblioteca
                previewHit != null ? this::switchToPreview : navigator::showLibrary,
                () -> moreButton.setDisable(false));
    }
}
