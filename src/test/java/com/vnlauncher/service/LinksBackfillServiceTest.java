package com.vnlauncher.service;

import com.sun.net.httpserver.HttpServer;
import com.vnlauncher.api.RateLimiter;
import com.vnlauncher.api.VndbClient;
import com.vnlauncher.db.Database;
import com.vnlauncher.db.repo.LibraryRepository;
import com.vnlauncher.db.repo.VnRepository;
import com.vnlauncher.model.VisualNovel;
import com.vnlauncher.model.VnRelation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LinksBackfillServiceTest {

    @TempDir
    Path tempDir;

    private HttpServer server;
    private volatile int status = 200;
    private volatile String body = "{\"results\":[],\"more\":false}";
    private final List<String> requests = new ArrayList<>();
    private VnRepository vns;
    private LibraryRepository library;
    private LinksBackfillService service;

    @BeforeEach
    void setUp() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/kana/", exchange -> {
            requests.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        Database db = new Database(tempDir.resolve("test.db"));
        db.migrate();
        vns = new VnRepository(db);
        library = new LibraryRepository(db);
        VndbClient client = new VndbClient(HttpClient.newHttpClient(),
                new RateLimiter(1000, Duration.ofMinutes(5), InstantSource.system(), d -> { }), d -> { },
                URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/kana/"));
        service = new LinksBackfillService(client, vns, Clock.fixed(Instant.parse("2026-12-22T10:00:00Z"), ZoneOffset.UTC));
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    private void oldNovel(String id) throws Exception {
        vns.save(new VisualNovel(id, "Título " + id, null, null, null, null, null, null, null, List.of()), Instant.EPOCH);
        library.add(id, Instant.EPOCH);
    }

    @Test
    void itFillsTheEnglishTitleAndTheOfficialSequelsOfOldNovels() throws Exception {
        oldNovel("v810");
        oldNovel("v5922");
        body = """
                {"results":[
                  {"id":"v810","titles":[{"lang":"en","title":"Kara no Shojo","official":true},{"lang":"ja","title":"殻ノ少女","official":true}],
                   "relations":[{"id":"v5922","relation":"seq","relation_official":true},{"id":"v21002","relation":"char","relation_official":false}]},
                  {"id":"v5922","titles":[{"lang":"en","title":"Fans","official":false}],
                   "relations":[{"id":"v810","relation":"preq","relation_official":true},{"id":"v99","relation":"seq","relation_official":false}]}
                ],"more":false}""";

        assertEquals(2, service.fillMissing());

        assertEquals("Kara no Shojo", vns.findById("v810").orElseThrow().titleEn());
        assertNull(vns.findById("v5922").orElseThrow().titleEn(), "Un título en inglés de fans no cuenta");
        assertEquals(Map.of("v810", List.of(new VnRelation("v5922", VnRelation.Kind.SEQUEL)),
                "v5922", List.of(new VnRelation("v810", VnRelation.Kind.PREQUEL))), vns.libraryRelations());
        assertTrue(vns.libraryIdsWithoutLinks(50).isEmpty());
        assertEquals(1, requests.size(), "Las dos en UNA petición");
        assertTrue(requests.getFirst().contains("\"or\""), "Filtro por varios ids a la vez");
    }

    @Test
    void novelsThatVndbNoLongerHasAreMarkedSoTheyAreNotAskedForeverAndNothingLoops() throws Exception {
        oldNovel("v1");
        body = "{\"results\":[],\"more\":false}";

        assertEquals(1, service.fillMissing());

        assertTrue(vns.libraryIdsWithoutLinks(50).isEmpty());
        assertEquals(1, requests.size());
        assertEquals(0, service.fillMissing(), "Ya no queda nada: ni una petición más");
        assertEquals(1, requests.size());
    }

    @Test
    void withNothingMissingItAsksNothing() {
        assertEquals(0, service.fillMissing());
        assertTrue(requests.isEmpty());
    }

    @Test
    void aFailureStopsQuietlyAndLeavesEverythingForTheNextStart() throws Exception {
        oldNovel("v1");
        status = 500;
        body = "error";

        assertEquals(0, service.fillMissing(), "Nunca lanza");

        assertEquals(List.of("v1"), vns.libraryIdsWithoutLinks(50), "Sigue pendiente");
    }

    @Test
    void moreThanOneBatchIsFilledWithOneRequestPerFifty() throws Exception {
        for (int i = 1; i <= 120; i++) {
            oldNovel("v" + i);
        }

        assertEquals(120, service.fillMissing());

        assertEquals(3, requests.size(), "50 + 50 + 20");
        assertTrue(vns.libraryIdsWithoutLinks(500).isEmpty());
    }
}
