package com.vnlauncher.service;

import com.sun.net.httpserver.HttpServer;
import com.vnlauncher.api.RateLimiter;
import com.vnlauncher.api.VndbClient;
import com.vnlauncher.db.Database;
import com.vnlauncher.db.repo.LibraryRepository;
import com.vnlauncher.db.repo.PlaySessionRepository;
import com.vnlauncher.db.repo.RouteRepository;
import com.vnlauncher.db.repo.VnRepository;
import com.vnlauncher.model.GameFolder;
import com.vnlauncher.model.LibraryEntry;
import com.vnlauncher.model.VisualNovel;
import com.vnlauncher.service.FolderScanService.Confidence;
import com.vnlauncher.service.FolderScanService.LibraryState;
import com.vnlauncher.util.AppPaths;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FolderScanServiceTest {

    @TempDir
    Path tempDir;

    private HttpServer server;
    /** Texto buscado (en minúsculas) → respuesta JSON de VNDB. Lo que no esté, devuelve «sin resultados». */
    private final Map<String, String> answers = new HashMap<>();
    private final List<String> searches = new ArrayList<>();
    private volatile int status = 200;
    private LibraryService library;
    private FolderScanService service;
    private final Map<String, Path> executables = new HashMap<>();
    private Path games;

    private static String vn(String id, String title, String alt) {
        return "{\"id\":\"" + id + "\",\"title\":\"" + title + "\",\"alttitle\":"
                + (alt == null ? "null" : "\"" + alt + "\"") + ",\"released\":\"2004\"}";
    }

    @BeforeEach
    void setUp() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/kana/", exchange -> {
            String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String reply = "{\"results\":[],\"more\":false}";
            for (Map.Entry<String, String> answer : answers.entrySet()) {
                if (request.toLowerCase().contains("\"" + answer.getKey() + "\"")) {
                    reply = "{\"results\":[" + answer.getValue() + "],\"more\":false}";
                }
            }
            searches.add(request);
            byte[] bytes = reply.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        VndbClient client = new VndbClient(HttpClient.newHttpClient(),
                new RateLimiter(1000, Duration.ofMinutes(5), InstantSource.system(), d -> { }), d -> { },
                URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/kana/"));
        Database db = new Database(tempDir.resolve("test.db"));
        db.migrate();
        Clock clock = Clock.fixed(Instant.parse("2026-12-22T10:00:00Z"), ZoneOffset.UTC);
        library = new LibraryService(new VnRepository(db), new LibraryRepository(db), new RouteRepository(db),
                new PlaySessionRepository(db), new ImageCacheService(HttpClient.newHttpClient(), new AppPaths(tempDir)),
                clock);
        LibraryRepository libraryRepository = new LibraryRepository(db);
        service = new FolderScanService(new CatalogService(client), library, (id, exe) -> {
            executables.put(id, exe);
            libraryRepository.updateExePath(id, exe.toAbsolutePath().toString());
        });
        games = Files.createDirectory(tempDir.resolve("juegos"));
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    private Path game(String folder, String exe) throws IOException {
        Path dir = Files.createDirectories(games.resolve(folder));
        return Files.write(dir.resolve(exe), new byte[10]);
    }

    private FolderScanService.Result scan() throws Exception {
        return service.scan(List.of(games), new FolderScanService.Progress() {
            public void gamesFound(int count) { }

            public void matched(int done, int total, FolderScanService.Proposal proposal) { }
        }, () -> false);
    }

    @Test
    void eachGameGetsTheMostSimilarNovelAndAnExactNameIsHighConfidence() throws Exception {
        game("[Key] CLANNAD", "clannad.exe");
        answers.put("clannad", vn("v5", "CLANNAD Side Stories", null) + "," + vn("v4", "CLANNAD", "クラナド"));

        FolderScanService.Result result = scan();

        assertTrue(result.complete());
        assertEquals(1, result.gamesFound());
        FolderScanService.Proposal proposal = result.proposals().getFirst();
        assertEquals("CLANNAD", proposal.searchedText(), "Sin los corchetes de la marca");
        assertEquals("v4", proposal.best().orElseThrow().vn().id(), "El más parecido, aunque VNDB lo dé segundo");
        assertEquals(Confidence.HIGH, proposal.confidence());
        assertTrue(proposal.selectedByDefault());
        assertEquals(LibraryState.NEW, proposal.best().orElseThrow().state());
        assertEquals(2, proposal.matches().size(), "Las alternativas para «Cambiar»");
    }

    @Test
    void anyOfTheNamesOfTheNovelCounts() throws Exception {
        // El título romanizado no se parece, pero el original (o el inglés) sí
        game("Kara no Shoujo", "karanosyoujo.exe");
        answers.put("kara no shoujo", vn("v810", "Shell Girl", "Kara no Shoujo"));

        assertEquals(Confidence.HIGH, scan().proposals().getFirst().confidence());
    }

    @Test
    void aGameVndbDoesNotKnowHasNoMatchAndIsNotSelected() throws Exception {
        game("Cosa rara", "cosa.exe");

        FolderScanService.Proposal proposal = scan().proposals().getFirst();

        assertEquals(Confidence.NONE, proposal.confidence());
        assertTrue(proposal.best().isEmpty());
        assertFalse(proposal.selectedByDefault());
    }

    @Test
    void aWeakResemblanceIsLowConfidenceAndNotSelected() throws Exception {
        game("Kanon", "kanon.exe");
        answers.put("kanon", vn("v9", "Air Another Story", null));

        FolderScanService.Proposal proposal = scan().proposals().getFirst();

        assertEquals(Confidence.LOW, proposal.confidence());
        assertFalse(proposal.selectedByDefault());
        assertEquals("v9", proposal.best().orElseThrow().vn().id(), "Aun así se ofrece, por si es esa");
    }

    @Test
    void gamesAlreadyInTheLibraryWithTheirExecutableAreNotProposedAgain() throws Exception {
        Path exe = game("CLANNAD", "clannad.exe");
        answers.put("clannad", vn("v4", "CLANNAD", null));
        library.addToLibrary(new VisualNovel("v4", "CLANNAD", null, null, null, null, null, null, null, List.of()));
        service.apply(List.of());
        executablesTo("v4", exe);

        FolderScanService.Result result = scan();

        assertEquals(0, result.gamesFound(), "La carpeta ya tiene su ejecutable en la biblioteca");
        assertTrue(searches.isEmpty(), "Ni se busca");
    }

    private void executablesTo(String id, Path exe) throws Exception {
        // Como si el usuario ya hubiera puesto el ejecutable en la ficha
        new LibraryRepository(new Database(tempDir.resolve("test.db"))).updateExePath(id, exe.toAbsolutePath().toString());
    }

    @Test
    void aNovelInTheLibraryWithoutExecutableIsOfferedToGetOne() throws Exception {
        game("CLANNAD", "clannad.exe");
        answers.put("clannad", vn("v4", "CLANNAD", null));
        library.addToLibrary(new VisualNovel("v4", "CLANNAD", null, null, null, null, null, null, null, List.of()));

        FolderScanService.Proposal proposal = scan().proposals().getFirst();

        assertEquals(LibraryState.IN_LIBRARY_WITHOUT_EXE, proposal.best().orElseThrow().state());
        assertTrue(proposal.selectedByDefault());
    }

    @Test
    void aFailureOfVndbStopsAndKeepsWhatWasMatched() throws Exception {
        game("A juego", "a.exe");
        game("B juego", "b.exe");
        answers.put("a juego", vn("v1", "A juego", null));
        int[] calls = {0};
        // El servidor falla en la segunda búsqueda
        server.removeContext("/kana/");
        server.createContext("/kana/", exchange -> {
            exchange.getRequestBody().readAllBytes();
            boolean first = calls[0]++ == 0;
            byte[] bytes = (first ? "{\"results\":[" + vn("v1", "A juego", null) + "],\"more\":false}" : "error")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(first ? 200 : 500, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });

        FolderScanService.Result result = scan();

        assertFalse(result.complete());
        assertNotNull(result.error());
        assertEquals(1, result.proposals().size(), "Lo que se consiguió antes del fallo");
        assertEquals(2, result.gamesFound());
    }

    @Test
    void cancellingStopsTheSearchesAndSaysSo() throws Exception {
        game("A juego", "a.exe");
        game("B juego", "b.exe");
        int[] done = {0};

        FolderScanService.Result result = service.scan(List.of(games), new FolderScanService.Progress() {
            public void gamesFound(int count) { }

            public void matched(int d, int total, FolderScanService.Proposal p) {
                done[0]++;
            }
        }, () -> done[0] >= 1);

        assertTrue(result.cancelled());
        assertEquals(1, result.proposals().size());
    }

    @Test
    void applyAddsTheNovelWithItsExecutableAndSkipsWhatAlreadyHasOne() throws Exception {
        Path exe1 = game("CLANNAD", "clannad.exe");
        Path exe2 = game("CLANNAD copia", "clannad.exe");
        VisualNovel clannad = new VisualNovel("v4", "CLANNAD", null, null, null, null, null, null, null, List.of());
        VisualNovel kanon = new VisualNovel("v9", "Kanon", null, null, null, null, null, null, null, List.of());
        GameFolder g1 = new GameFolder(exe1.getParent(), exe1, List.of());
        GameFolder g2 = new GameFolder(exe2.getParent(), exe2, List.of());

        FolderScanService.Applied applied = service.apply(List.of(
                new FolderScanService.Choice(g1, exe1, clannad),
                new FolderScanService.Choice(g2, exe2, clannad),   // la misma novela otra vez: gana la primera
                new FolderScanService.Choice(g1, exe1, kanon)));

        assertEquals(2, applied.added());
        assertEquals(1, applied.skipped());
        assertEquals(0, applied.failed());
        LibraryEntry entry = library.find("v4").orElseThrow();
        assertEquals(exe1.toAbsolutePath().toString(), entry.exePath());
        assertEquals(exe1, executables.get("v4"));
    }

    @Test
    void applyGivesAnExecutableToANovelThatHadNone() throws Exception {
        Path exe = game("CLANNAD", "clannad.exe");
        VisualNovel clannad = new VisualNovel("v4", "CLANNAD", null, null, null, null, null, null, null, List.of());
        library.addToLibrary(clannad);

        FolderScanService.Applied applied = service.apply(List.of(
                new FolderScanService.Choice(new GameFolder(exe.getParent(), exe, List.of()), exe, clannad)));

        assertEquals(0, applied.added());
        assertEquals(1, applied.executablesSet());
        assertTrue(library.find("v4").orElseThrow().hasExecutable());
    }
}
