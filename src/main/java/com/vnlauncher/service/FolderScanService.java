package com.vnlauncher.service;

import com.vnlauncher.api.VndbException;
import com.vnlauncher.model.GameFolder;
import com.vnlauncher.model.LibraryEntry;
import com.vnlauncher.model.SearchHit;
import com.vnlauncher.model.VisualNovel;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * «Escanear una carpeta»: encuentra los juegos que hay en ella ({@link GameFolderScanner}), propone para cada uno
 * qué novela de VNDB es (buscando el nombre de su carpeta) y, con lo que el usuario confirme, los añade a la
 * biblioteca con su ejecutable.
 *
 * <p>Nada entra en la biblioteca sin que el usuario lo vea antes: esto solo propone. Cada juego cuesta una petición
 * a VNDB, con el límite compartido con el resto de la app (se espera si hace falta).
 */
public class FolderScanService {

    /** Cuántas novelas candidatas se guardan por juego (la mejor y unas alternativas para «Cambiar»). */
    static final int MAX_CANDIDATES = 5;
    static final double HIGH = 0.85;
    static final double MEDIUM = 0.6;

    /** Qué tan seguro es el parecido entre la carpeta y la mejor novela encontrada. */
    public enum Confidence { HIGH, MEDIUM, LOW, NONE }

    /** Cómo está ya la novela en la biblioteca. */
    public enum LibraryState {
        /** No está: se añadiría. */
        NEW,
        /** Está, pero sin ejecutable: solo se le pondría el de esta carpeta. */
        IN_LIBRARY_WITHOUT_EXE,
        /** Está y ya tiene ejecutable: no se toca. */
        IN_LIBRARY
    }

    /** Una novela candidata para un juego, con lo parecida que es y si ya está en la biblioteca. */
    public record Match(SearchHit hit, double score, LibraryState state) {
        public VisualNovel vn() {
            return hit.vn();
        }

        /** Qué tan segura es esta coincidencia por lo que se parece su nombre al de la carpeta. */
        public Confidence confidence() {
            return score >= HIGH ? Confidence.HIGH : score >= MEDIUM ? Confidence.MEDIUM : Confidence.LOW;
        }
    }

    /**
     * @param searchedText lo que se buscó en VNDB (el nombre de la carpeta, limpio)
     * @param matches      las candidatas, la más parecida primero; vacío si VNDB no encontró nada
     */
    public record Proposal(GameFolder game, String searchedText, List<Match> matches) {

        public Proposal {
            matches = List.copyOf(matches);
        }

        public Optional<Match> best() {
            return matches.stream().findFirst();
        }

        public Confidence confidence() {
            return best().map(Match::confidence).orElse(Confidence.NONE);
        }

        /** Si sale marcada de entrada: la coincidencia es buena y no está ya completa en la biblioteca. */
        public boolean selectedByDefault() {
            Confidence confidence = confidence();
            return (confidence == Confidence.HIGH || confidence == Confidence.MEDIUM)
                    && best().orElseThrow().state() != LibraryState.IN_LIBRARY;
        }
    }

    /** Lo que ha salido de un escaneo: las propuestas y, si algo lo cortó, por qué. */
    public record Result(List<Proposal> proposals, int gamesFound, VndbException error, boolean cancelled) {
        public boolean complete() {
            return error == null && !cancelled;
        }
    }

    /** Lo que el usuario ha confirmado para un juego. */
    public record Choice(GameFolder game, Path exe, VisualNovel vn) {
    }

    /** Lo que ha pasado al añadir. */
    public record Applied(int added, int executablesSet, int skipped, int failed) {
    }

    /** Avisos mientras se escanea. */
    public interface Progress {
        /** Se han encontrado {@code games} juegos en las carpetas; ahora se buscan en VNDB. */
        void gamesFound(int games);

        /** Se ha buscado el juego número {@code done} de {@code total}. */
        void matched(int done, int total, Proposal proposal);
    }

    /** Pone el ejecutable de una novela ya guardada (LaunchService.setExecutable). */
    @FunctionalInterface
    public interface ExecutableSetter {
        void set(String vnId, Path exe) throws SQLException;
    }

    private final CatalogService catalog;
    private final LibraryService library;
    private final ExecutableSetter executables;

    public FolderScanService(CatalogService catalog, LibraryService library, ExecutableSetter executables) {
        this.catalog = catalog;
        this.library = library;
        this.executables = executables;
    }

    /**
     * Escanea las carpetas y propone una novela para cada juego. Llamar en segundo plano. Si falla la red a medias,
     * se devuelve lo que se había conseguido y el error en {@link Result#error()}.
     */
    public Result scan(List<Path> roots, Progress progress, BooleanSupplier cancelled) throws SQLException {
        Set<Path> knownExes = new HashSet<>();
        Map<String, LibraryEntry> inLibrary = new LinkedHashMap<>();
        for (LibraryEntry entry : library.findAll()) {
            inLibrary.put(entry.vn().id(), entry);
            if (entry.exePath() != null && !entry.exePath().isBlank()) {
                knownExes.add(Path.of(entry.exePath()).toAbsolutePath().normalize());
            }
        }
        List<GameFolder> games = new ArrayList<>();
        Set<Path> seenFolders = new HashSet<>();
        for (Path root : roots) {
            for (GameFolder game : GameFolderScanner.scan(root, knownExes, cancelled)) {
                if (seenFolders.add(game.folder())) { // una carpeta dentro de otra elegida dos veces
                    games.add(game);
                }
            }
        }
        progress.gamesFound(games.size());

        List<Proposal> proposals = new ArrayList<>();
        for (GameFolder game : games) {
            if (cancelled.getAsBoolean()) {
                return new Result(proposals, games.size(), null, true);
            }
            try {
                Proposal proposal = propose(game, inLibrary);
                proposals.add(proposal);
                progress.matched(proposals.size(), games.size(), proposal);
            } catch (VndbException e) {
                return new Result(proposals, games.size(), e, false);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return new Result(proposals, games.size(), null, true);
            }
        }
        return new Result(proposals, games.size(), null, false);
    }

    /**
     * Puntúa unos resultados de búsqueda contra un texto (el de la carpeta o el que ha escrito el usuario) y mira
     * cuáles están ya en la biblioteca. Para «Cambiar» la novela propuesta. Llamar en segundo plano.
     */
    public List<Match> rank(String text, List<SearchHit> hits) throws SQLException {
        Map<String, LibraryEntry> inLibrary = new LinkedHashMap<>();
        for (LibraryEntry entry : library.findAll()) {
            inLibrary.put(entry.vn().id(), entry);
        }
        List<Match> matches = new ArrayList<>();
        for (SearchHit hit : hits) {
            matches.add(new Match(hit, score(text, hit.vn()), stateOf(hit.vn().id(), inLibrary)));
        }
        matches.sort(Comparator.comparingDouble(Match::score).reversed());
        return matches;
    }

    /** Busca en VNDB el nombre de la carpeta y ordena lo que encuentra por parecido. */
    Proposal propose(GameFolder game, Map<String, LibraryEntry> inLibrary) throws VndbException, InterruptedException {
        String text = GameNames.searchText(game.name());
        List<Match> matches = new ArrayList<>();
        if (!GameNames.normalize(text).isEmpty()) {
            for (SearchHit hit : catalog.search(text).stream().limit(MAX_CANDIDATES).toList()) {
                matches.add(new Match(hit, score(text, hit.vn()), stateOf(hit.vn().id(), inLibrary)));
            }
        }
        // sorted es estable: a igual parecido se queda el orden de relevancia de VNDB
        matches.sort(Comparator.comparingDouble(Match::score).reversed());
        return new Proposal(game, text, matches);
    }

    static double score(String searched, VisualNovel vn) {
        double best = GameNames.similarity(searched, vn.title());
        best = Math.max(best, GameNames.similarity(searched, vn.altTitle()));
        return Math.max(best, GameNames.similarity(searched, vn.titleEn()));
    }

    private static LibraryState stateOf(String vnId, Map<String, LibraryEntry> inLibrary) {
        LibraryEntry entry = inLibrary.get(vnId);
        if (entry == null) {
            return LibraryState.NEW;
        }
        return entry.hasExecutable() ? LibraryState.IN_LIBRARY : LibraryState.IN_LIBRARY_WITHOUT_EXE;
    }

    /**
     * Añade a la biblioteca lo que el usuario ha confirmado, cada una con su ejecutable. Una novela que ya estaba con
     * ejecutable no se toca; una que estaba sin él, lo recibe. Dos juegos confirmados para la misma novela: el primero
     * gana. Llamar en segundo plano.
     */
    public Applied apply(List<Choice> choices) throws InterruptedException {
        int added = 0;
        int executablesSet = 0;
        int skipped = 0;
        int failed = 0;
        for (Choice choice : choices) {
            String id = choice.vn().id();
            try {
                Optional<LibraryEntry> existing = library.find(id);
                if (existing.isPresent() && existing.get().hasExecutable()) {
                    skipped++;
                    continue;
                }
                if (existing.isEmpty()) {
                    library.addToLibrary(choice.vn());
                }
                executables.set(id, choice.exe());
                if (existing.isEmpty()) {
                    added++;
                } else {
                    executablesSet++;
                }
            } catch (SQLException | RuntimeException e) {
                failed++;
            }
        }
        return new Applied(added, executablesSet, skipped, failed);
    }
}
