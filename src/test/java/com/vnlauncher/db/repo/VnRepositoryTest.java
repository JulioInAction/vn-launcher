package com.vnlauncher.db.repo;

import com.vnlauncher.db.Database;
import com.vnlauncher.model.Developer;
import com.vnlauncher.model.VisualNovel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class VnRepositoryTest {

    @TempDir
    Path tempDir;

    private VnRepository repo;

    @BeforeEach
    void setUp() throws SQLException {
        Database db = new Database(tempDir.resolve("test.db"));
        db.migrate();
        repo = new VnRepository(db);
    }

    /** VN de ejemplo; se puede cambiar la URL de la portada para algunos tests. */
    static VisualNovel clannad(String imageUrl, List<Developer> devs) {
        return new VisualNovel("v4", "CLANNAD", "クラナド", "Descripción", "2004-04-28",
                imageUrl, null, 0.0, null, devs);
    }

    @Test
    void savesAndReadsBackAllFields() throws SQLException {
        repo.save(clannad("https://t.vndb.org/cv/95/75895.jpg",
                List.of(new Developer("p24", "Key", null))), Instant.EPOCH);

        VisualNovel vn = repo.findById("v4").orElseThrow();

        assertEquals("CLANNAD", vn.title());
        assertEquals("クラナド", vn.altTitle());
        assertEquals(0.0, vn.imageSexual());
        assertNull(vn.imageViolence(), "NULL en la BD debe volver como null, no como 0.0");
        assertEquals(List.of(new Developer("p24", "Key", null)), vn.developers());
    }

    @Test
    void findByIdReturnsEmptyForUnknownVn() throws SQLException {
        assertTrue(repo.findById("v999").isEmpty());
    }

    @Test
    void savingAgainUpdatesDataAndReplacesDevelopers() throws SQLException {
        repo.save(clannad("u1", List.of(new Developer("p24", "Key", null))), Instant.EPOCH);
        repo.save(clannad("u1", List.of(new Developer("p1", "Visual Arts", null))), Instant.EPOCH);

        assertEquals(List.of(new Developer("p1", "Visual Arts", null)),
                repo.findById("v4").orElseThrow().developers());
    }

    @Test
    void keepsImagePathIfCoverUrlDidNotChange() throws SQLException {
        repo.save(clannad("https://img/1.jpg", List.of()), Instant.EPOCH);
        repo.updateImagePath("v4", "images/vn/v4.jpg");

        repo.save(clannad("https://img/1.jpg", List.of()), Instant.EPOCH);

        assertEquals("images/vn/v4.jpg", repo.findById("v4").orElseThrow().imagePath());
    }

    @Test
    void resetsImagePathIfCoverUrlChanged() throws SQLException {
        repo.save(clannad("https://img/1.jpg", List.of()), Instant.EPOCH);
        repo.updateImagePath("v4", "images/vn/v4.jpg");

        repo.save(clannad("https://img/2.jpg", List.of()), Instant.EPOCH);

        assertNull(repo.findById("v4").orElseThrow().imagePath(), "La portada nueva hay que descargarla");
    }

    private static VisualNovel withLinks(String id, String titleEn, List<com.vnlauncher.model.VnRelation> relations,
                                         boolean fetched) {
        return new VisualNovel(id, "Kara no Shoujo", "殻ノ少女", null, "2008-07-04", null, null, null, null, List.of(),
                titleEn, relations, fetched);
    }

    private static final com.vnlauncher.model.VnRelation SEQUEL =
            new com.vnlauncher.model.VnRelation("v5922", com.vnlauncher.model.VnRelation.Kind.SEQUEL);
    private static final com.vnlauncher.model.VnRelation PREQUEL =
            new com.vnlauncher.model.VnRelation("v515", com.vnlauncher.model.VnRelation.Kind.PREQUEL);

    @Test
    void theEnglishTitleAndTheLinksAreSavedAndTheRelationsReadForTheLibrary() throws Exception {
        Database db = new Database(tempDir.resolve("links.db"));
        db.migrate();
        VnRepository vns = new VnRepository(db);
        LibraryRepository library = new LibraryRepository(db);
        vns.save(withLinks("v810", "Kara no Shojo", List.of(PREQUEL, SEQUEL), true), Instant.EPOCH);
        vns.save(withLinks("v999", "Fuera", List.of(SEQUEL), true), Instant.EPOCH); // en la caché, no en la biblioteca
        library.add("v810", Instant.EPOCH);

        assertEquals("Kara no Shojo", vns.findById("v810").orElseThrow().titleEn());
        assertTrue(vns.findById("v810").orElseThrow().linksFetched());
        assertEquals(List.of(), vns.findById("v810").orElseThrow().relations(), "Las relaciones se leen aparte");
        assertEquals(java.util.Map.of("v810", List.of(PREQUEL, SEQUEL)), vns.libraryRelations(),
                "Solo las de la biblioteca");
    }

    @Test
    void savingWithoutLinksKeepsWhatWasStored() throws Exception {
        Database db = new Database(tempDir.resolve("keep.db"));
        db.migrate();
        VnRepository vns = new VnRepository(db);
        vns.save(withLinks("v810", "Kara no Shojo", List.of(SEQUEL), true), Instant.EPOCH);
        new LibraryRepository(db).add("v810", Instant.EPOCH);

        // Una VN guardada sin pedir títulos ni relaciones (linksFetched = false) no borra lo que había
        vns.save(withLinks("v810", null, List.of(), false), Instant.ofEpochSecond(100));

        assertEquals("Kara no Shojo", vns.findById("v810").orElseThrow().titleEn());
        assertEquals(java.util.Map.of("v810", List.of(SEQUEL)), vns.libraryRelations());
    }

    @Test
    void savingWithFreshLinksReplacesTheOldOnes() throws Exception {
        Database db = new Database(tempDir.resolve("replace.db"));
        db.migrate();
        VnRepository vns = new VnRepository(db);
        vns.save(withLinks("v810", "Viejo", List.of(SEQUEL), true), Instant.EPOCH);
        new LibraryRepository(db).add("v810", Instant.EPOCH);

        vns.save(withLinks("v810", null, List.of(PREQUEL), true), Instant.ofEpochSecond(100));

        assertNull(vns.findById("v810").orElseThrow().titleEn(), "VNDB ya no lo trae");
        assertEquals(java.util.Map.of("v810", List.of(PREQUEL)), vns.libraryRelations());
    }

    @Test
    void libraryNovelsWithoutLinksAreListedUntilTheyAreFilled() throws Exception {
        Database db = new Database(tempDir.resolve("fill.db"));
        db.migrate();
        VnRepository vns = new VnRepository(db);
        LibraryRepository library = new LibraryRepository(db);
        vns.save(withLinks("v1", null, List.of(), false), Instant.EPOCH);   // guardada por una versión vieja
        vns.save(withLinks("v2", "Dos", List.of(), true), Instant.EPOCH);   // ya tiene
        vns.save(withLinks("v3", null, List.of(), false), Instant.EPOCH);   // sin datos, pero fuera de la biblioteca
        library.add("v1", Instant.ofEpochSecond(1));
        library.add("v2", Instant.ofEpochSecond(2));

        assertEquals(List.of("v1"), vns.libraryIdsWithoutLinks(50));

        vns.saveLinks("v1", "Uno", List.of(SEQUEL), Instant.ofEpochSecond(5));

        assertEquals(List.of(), vns.libraryIdsWithoutLinks(50));
        assertEquals("Uno", vns.findById("v1").orElseThrow().titleEn());
        assertEquals(List.of(SEQUEL), vns.libraryRelations().get("v1"));
        vns.saveLinks("v-que-no-existe", "x", List.of(SEQUEL), Instant.EPOCH); // no revienta ni inventa nada
        assertTrue(vns.findById("v-que-no-existe").isEmpty());
    }

    @Test
    void theLimitOfTheListIsRespected() throws Exception {
        Database db = new Database(tempDir.resolve("limit.db"));
        db.migrate();
        VnRepository vns = new VnRepository(db);
        LibraryRepository library = new LibraryRepository(db);
        for (int i = 1; i <= 5; i++) {
            vns.save(withLinks("v" + i, null, List.of(), false), Instant.EPOCH);
            library.add("v" + i, Instant.ofEpochSecond(i));
        }

        assertEquals(List.of("v1", "v2"), vns.libraryIdsWithoutLinks(2), "Por orden de alta");
    }

    @Test
    void deletingTheNovelDeletesItsRelations() throws Exception {
        Database db = new Database(tempDir.resolve("cascade.db"));
        db.migrate();
        VnRepository vns = new VnRepository(db);
        vns.save(withLinks("v810", null, List.of(SEQUEL), true), Instant.EPOCH);
        new LibraryRepository(db).add("v810", Instant.EPOCH);

        try (var conn = db.getConnection(); var st = conn.createStatement()) {
            st.executeUpdate("DELETE FROM library_entry");
            st.executeUpdate("DELETE FROM vn WHERE id = 'v810'");
            try (var rs = st.executeQuery("SELECT COUNT(*) FROM vn_relation")) {
                assertEquals(0, rs.getInt(1));
            }
        }
    }
}
