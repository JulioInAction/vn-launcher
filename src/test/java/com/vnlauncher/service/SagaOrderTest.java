package com.vnlauncher.service;

import com.vnlauncher.model.LibraryEntry;
import com.vnlauncher.model.LibraryItem;
import com.vnlauncher.model.PlayStatus;
import com.vnlauncher.model.RouteSummary;
import com.vnlauncher.model.VisualNovel;
import com.vnlauncher.model.VnRelation;
import com.vnlauncher.model.VnRelation.Kind;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SagaOrderTest {

    private static LibraryItem item(String id, String title, String released) {
        VisualNovel vn = new VisualNovel(id, title, null, null, released, null, null, null, null, List.of());
        LibraryEntry entry = new LibraryEntry(vn, Instant.EPOCH, null, null, null, false, null, null, null);
        return new LibraryItem(entry, PlayStatus.PENDING, RouteSummary.NONE, 0, false, false);
    }

    /** Un dibujo de «B es la secuela de A» tal como lo cuenta VNDB: A→seq B y B→preq A. */
    private static void sequel(Map<String, List<VnRelation>> links, String first, String second) {
        links.computeIfAbsent(first, k -> new ArrayList<>()).add(new VnRelation(second, Kind.SEQUEL));
        links.computeIfAbsent(second, k -> new ArrayList<>()).add(new VnRelation(first, Kind.PREQUEL));
    }

    private static List<String> titles(List<LibraryItem> items) {
        return items.stream().map(i -> i.entry().vn().title()).toList();
    }

    private static final LibraryItem KARA1 = item("v810", "Kara no Shoujo", "2008-07-04");
    private static final LibraryItem KARA2 = item("v5922", "Kara no Shoujo - The Second Episode", "2013-02-08");
    private static final LibraryItem KARA3 = item("v17012", "Kara no Shoujo - The Last Episode", "2020-12-18");

    @Test
    void theSagaGoesInReadingOrderNotAlphabetically() {
        Map<String, List<VnRelation>> links = new HashMap<>();
        sequel(links, "v810", "v5922");
        sequel(links, "v5922", "v17012");

        // Alfabéticamente «The Last Episode» iría antes que «The Second Episode»
        List<LibraryItem> sorted = SagaOrder.order(List.of(KARA3, KARA2, KARA1), links);

        assertEquals(List.of("Kara no Shoujo", "Kara no Shoujo - The Second Episode",
                "Kara no Shoujo - The Last Episode"), titles(sorted));
    }

    @Test
    void sagasAndSingleNovelsAreOrderedByTheTitleOfTheirFirstOne() {
        Map<String, List<VnRelation>> links = new HashMap<>();
        sequel(links, "v810", "v5922");
        sequel(links, "v5922", "v17012");
        LibraryItem air = item("v1", "Air", "2000-09-08");
        LibraryItem clannad = item("v4", "clannad", "2004-04-28");
        LibraryItem zero = item("v9", "Zero", "2010");

        List<LibraryItem> sorted = SagaOrder.order(List.of(zero, KARA3, clannad, KARA1, air, KARA2), links);

        assertEquals(List.of("Air", "clannad", "Kara no Shoujo", "Kara no Shoujo - The Second Episode",
                "Kara no Shoujo - The Last Episode", "Zero"), titles(sorted));
    }

    @Test
    void aSagaTakesItsPlaceFromItsFirstNovelEvenIfThatTitleSortsLater() {
        // «Zeta» es la primera de la saga y «Alfa 2», la segunda: la saga va donde «Zeta»
        Map<String, List<VnRelation>> links = new HashMap<>();
        sequel(links, "v1", "v2");
        LibraryItem zeta = item("v1", "Zeta", "2001");
        LibraryItem alfa2 = item("v2", "Alfa 2", "2005");
        LibraryItem medio = item("v3", "Medio", "2003");

        assertEquals(List.of("Medio", "Zeta", "Alfa 2"), titles(SagaOrder.order(List.of(alfa2, medio, zeta), links)));
    }

    @Test
    void aMissingMiddleNovelStillKeepsTheSagaTogether() {
        // La 2.ª no está en la biblioteca: la 1.ª y la 3.ª se enlazan a ella, y quedan juntas y en orden
        Map<String, List<VnRelation>> links = new HashMap<>();
        links.put("v810", List.of(new VnRelation("v5922", Kind.SEQUEL)));
        links.put("v17012", List.of(new VnRelation("v5922", Kind.PREQUEL)));
        LibraryItem between = item("v7", "Kanon", "2000");

        List<LibraryItem> sorted = SagaOrder.order(List.of(KARA3, between, KARA1), links);

        assertEquals(List.of("Kanon", "Kara no Shoujo", "Kara no Shoujo - The Last Episode"), titles(sorted));
    }

    @Test
    void relationsAreEnoughFromOneSideOnly() {
        // Solo la secuela declara la precuela: basta
        Map<String, List<VnRelation>> links = new HashMap<>();
        links.put("v5922", List.of(new VnRelation("v810", Kind.PREQUEL)));

        assertEquals(List.of("Kara no Shoujo", "Kara no Shoujo - The Second Episode"),
                titles(SagaOrder.order(List.of(KARA2, KARA1), links)));
    }

    @Test
    void branchesAreOrderedByReleaseDateThenTitle() {
        // v1 tiene dos secuelas: la más antigua primero
        Map<String, List<VnRelation>> links = new HashMap<>();
        sequel(links, "v1", "v2");
        sequel(links, "v1", "v3");
        LibraryItem root = item("v1", "Raíz", "2001");
        LibraryItem late = item("v2", "Aaa tarde", "2010");
        LibraryItem early = item("v3", "Zzz pronto", "2005");

        assertEquals(List.of("Raíz", "Zzz pronto", "Aaa tarde"),
                titles(SagaOrder.order(List.of(late, early, root), links)));
    }

    @Test
    void novelsWithoutADateGoLastAndTbaToo() {
        Map<String, List<VnRelation>> links = new HashMap<>();
        sequel(links, "v1", "v2");
        sequel(links, "v1", "v3");
        sequel(links, "v1", "v4");
        LibraryItem root = item("v1", "Raíz", "2001");
        LibraryItem none = item("v2", "Sin fecha", null);
        LibraryItem tba = item("v3", "Pronto", "TBA");
        LibraryItem dated = item("v4", "Con fecha", "2020");

        assertEquals(List.of("Raíz", "Con fecha", "Pronto", "Sin fecha"),
                titles(SagaOrder.order(List.of(none, tba, dated, root), links)));
    }

    @Test
    void aCycleInTheDataDoesNotHangNorLoseNovels() {
        Map<String, List<VnRelation>> links = new HashMap<>();
        sequel(links, "v1", "v2");
        sequel(links, "v2", "v3");
        sequel(links, "v3", "v1"); // VNDB con datos rotos
        LibraryItem a = item("v1", "A", "2001");
        LibraryItem b = item("v2", "B", "2002");
        LibraryItem c = item("v3", "C", "2003");

        List<LibraryItem> sorted = SagaOrder.order(List.of(c, a, b), links);

        assertEquals(3, sorted.size());
        assertEquals(List.of("A", "B", "C"), titles(sorted), "Por fecha cuando no hay otro criterio");
    }

    @Test
    void aNovelThatIsItsOwnSequelIsJustAlone() {
        Map<String, List<VnRelation>> links = new HashMap<>();
        links.put("v1", List.of(new VnRelation("v1", Kind.SEQUEL)));

        assertEquals(List.of("Sola"), titles(SagaOrder.order(List.of(item("v1", "Sola", "2001")), links)));
    }

    @Test
    void withoutRelationsItIsPlainAlphabeticalOrderIgnoringCase() {
        List<LibraryItem> items = List.of(item("v3", "clannad", null), item("v1", "Air", null),
                item("v2", "Baldr Sky", null), item("v4", "Kanon", null));

        assertEquals(List.of("Air", "Baldr Sky", "clannad", "Kanon"), titles(SagaOrder.order(items, Map.of())));
        assertEquals(List.of(), SagaOrder.order(List.of(), Map.of()));
    }

    @Test
    void relationsToNovelsOutsideTheListOrLeftoverKeysAreIgnored() {
        Map<String, List<VnRelation>> links = new HashMap<>();
        sequel(links, "v1", "v999");               // la otra no está
        links.put("v555", List.of(new VnRelation("v1", Kind.SEQUEL))); // una clave que ya no está en la biblioteca

        List<LibraryItem> sorted = SagaOrder.order(
                List.of(item("v2", "Beta", "2002"), item("v1", "Alfa", "2001")), links);

        assertEquals(List.of("Alfa", "Beta"), titles(sorted));
    }

    @Test
    void aLongSagaDoesNotOverflowTheStack() {
        Map<String, List<VnRelation>> links = new HashMap<>();
        List<LibraryItem> items = new ArrayList<>();
        for (int i = 0; i < 5000; i++) {
            items.add(item("v" + i, String.format("Novela %05d", i), "2000"));
            if (i > 0) {
                sequel(links, "v" + (i - 1), "v" + i);
            }
        }
        List<LibraryItem> shuffled = new ArrayList<>(items);
        java.util.Collections.reverse(shuffled);

        assertEquals(titles(items), titles(SagaOrder.order(shuffled, links)));
    }
}
