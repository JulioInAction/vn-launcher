package com.vnlauncher.service;

import com.vnlauncher.model.LibraryEntry;
import com.vnlauncher.model.LibraryItem;
import com.vnlauncher.model.PlayStatus;
import com.vnlauncher.model.RouteSummary;
import com.vnlauncher.model.VisualNovel;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LibrarySortTest {

    private static LibraryItem item(String title, long addedAt, Long lastPlayed, long seconds) {
        VisualNovel vn = new VisualNovel("v-" + title, title, null, null, null, null, null, null, null, List.of());
        LibraryEntry entry = new LibraryEntry(vn, Instant.ofEpochSecond(addedAt), null, null, null, false, null,
                lastPlayed == null ? null : Instant.ofEpochSecond(lastPlayed), null);
        return new LibraryItem(entry, PlayStatus.PENDING, RouteSummary.NONE, seconds, false, false);
    }

    private static final List<LibraryItem> ITEMS = List.of(
            item("clannad", 1, 500L, 3600),
            item("Air", 3, null, 0),
            item("Kanon", 2, 900L, 60),
            item("Baldr Sky", 4, null, 7200));

    private static List<String> sorted(LibrarySort sort) {
        return ITEMS.stream().sorted(sort.comparator()).map(i -> i.entry().vn().title()).toList();
    }

    @Test
    void lastPlayedFirstAndNeverPlayedAtTheEndByTitle() {
        assertEquals(List.of("Kanon", "clannad", "Air", "Baldr Sky"), sorted(LibrarySort.LAST_PLAYED));
    }

    @Test
    void titleIgnoresCase() {
        assertEquals(List.of("Air", "Baldr Sky", "clannad", "Kanon"), sorted(LibrarySort.TITLE));
    }

    @Test
    void recentlyAddedAndPlayTime() {
        assertEquals(List.of("Baldr Sky", "Air", "Kanon", "clannad"), sorted(LibrarySort.RECENTLY_ADDED));
        assertEquals(List.of("Baldr Sky", "clannad", "Kanon", "Air"), sorted(LibrarySort.PLAY_TIME));
    }

    @Test
    void titleSortGroupsOfficialSagasInReadingOrder() {
        VisualNovel first = new VisualNovel("v810", "Kara no Shoujo", null, null, "2008", null, null, null, null, List.of());
        VisualNovel second = new VisualNovel("v5922", "Kara no Shoujo - The Second Episode", null, null, "2013", null,
                null, null, null, List.of());
        VisualNovel last = new VisualNovel("v17012", "Kara no Shoujo - The Last Episode", null, null, "2020", null,
                null, null, null, List.of());
        List<LibraryItem> items = new java.util.ArrayList<>(ITEMS);
        for (VisualNovel vn : List.of(last, second, first)) {
            items.add(new LibraryItem(new LibraryEntry(vn, Instant.EPOCH, null, null, null, false, null, null, null),
                    PlayStatus.PENDING, RouteSummary.NONE, 0, false, false));
        }
        java.util.Map<String, List<com.vnlauncher.model.VnRelation>> links = java.util.Map.of(
                "v810", List.of(new com.vnlauncher.model.VnRelation("v5922", com.vnlauncher.model.VnRelation.Kind.SEQUEL)),
                "v5922", List.of(new com.vnlauncher.model.VnRelation("v17012", com.vnlauncher.model.VnRelation.Kind.SEQUEL)));

        List<String> titles = LibrarySort.TITLE.sort(items, links).stream().map(i -> i.entry().vn().title()).toList();

        assertEquals(List.of("Air", "Baldr Sky", "clannad", "Kanon", "Kara no Shoujo",
                "Kara no Shoujo - The Second Episode", "Kara no Shoujo - The Last Episode"), titles);
    }

    @Test
    void otherSortsIgnoreSagas() {
        java.util.Map<String, List<com.vnlauncher.model.VnRelation>> links = java.util.Map.of(
                "v-Air", List.of(new com.vnlauncher.model.VnRelation("v-Kanon", com.vnlauncher.model.VnRelation.Kind.SEQUEL)));

        assertEquals(sorted(LibrarySort.PLAY_TIME),
                LibrarySort.PLAY_TIME.sort(ITEMS, links).stream().map(i -> i.entry().vn().title()).toList());
    }
}
