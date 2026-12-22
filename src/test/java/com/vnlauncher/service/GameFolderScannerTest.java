package com.vnlauncher.service;

import com.vnlauncher.model.GameFolder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class GameFolderScannerTest {

    @TempDir
    Path root;

    private Path file(String relative, int size) throws IOException {
        Path path = root.resolve(relative);
        Files.createDirectories(path.getParent());
        return Files.write(path, new byte[size]);
    }

    private List<String> folders(List<GameFolder> games) {
        return games.stream().map(g -> root.relativize(g.folder()).toString().replace('\\', '/')).collect(Collectors.toList());
    }

    private List<GameFolder> scan() {
        return GameFolderScanner.scan(root, Set.of(), () -> false);
    }

    @Test
    void everyFolderWithAnExecutableIsAGameAtAnyOfTheFirstThreeLevels() throws Exception {
        file("CLANNAD/clannad.exe", 10);
        file("Key/Little Busters/lb.exe", 10);
        file("Marcas/Innocent Grey/Kara no Shoujo/karanosyoujo.exe", 10);
        file("Marcas/Innocent Grey/Kara no Shoujo/otra/muy/profunda/extra.exe", 10);

        assertEquals(List.of("CLANNAD", "Key/Little Busters", "Marcas/Innocent Grey/Kara no Shoujo"), folders(scan()));
    }

    @Test
    void gamesDeeperThanThreeLevelsAreNotLookedFor() throws Exception {
        file("a/b/c/d/juego.exe", 10);

        assertEquals(List.of(), scan());
        file("a/b/c/juego.exe", 10);
        assertEquals(List.of("a/b/c"), folders(scan()));
    }

    @Test
    void installersUninstallersAndConfigProgramsAreNotGames() throws Exception {
        file("Juego/unins000.exe", 99);
        file("Juego/vcredist_x86.exe", 99);
        file("Juego/DXSETUP.exe", 99);
        file("Juego/config.exe", 99);
        file("Juego/LEProc.exe", 99);
        file("Juego/setup.exe", 99);
        file("Juego/UnityCrashHandler64.exe", 99);
        file("Juego/juego.exe", 1);

        GameFolder game = scan().getFirst();

        assertEquals("juego.exe", game.exe().getFileName().toString());
        assertEquals(List.of(), game.otherExes(), "Lo descartado no se ofrece como alternativa");
    }

    @Test
    void aFolderWithOnlyUtilitiesIsNotAGame() throws Exception {
        file("Herramientas/unins000.exe", 10);
        file("Herramientas/setup.exe", 10);

        assertEquals(List.of(), scan());
    }

    @Test
    void theExecutableThatLooksLikeTheFolderWinsOverTheBiggerOne() throws Exception {
        file("Fate stay night/fate.exe", 10);
        file("Fate stay night/grande.exe", 5000);

        GameFolder game = scan().getFirst();

        assertEquals("fate.exe", game.exe().getFileName().toString());
        assertEquals(List.of("grande.exe"), game.otherExes().stream().map(p -> p.getFileName().toString()).toList());
    }

    @Test
    void withoutAnyResemblanceTheBiggestExecutableIsProposed() throws Exception {
        file("Juego raro/a.exe", 10);
        file("Juego raro/b.exe", 900);

        assertEquals("b.exe", scan().getFirst().exe().getFileName().toString());
    }

    @Test
    void aGameIsNotLookedIntoSoItsToolsFoldersAreNotGames() throws Exception {
        file("Juego/juego.exe", 10);
        file("Juego/bin/herramienta.exe", 10);
        file("Juego/tools/otra.exe", 10);

        assertEquals(List.of("Juego"), folders(scan()));
    }

    @Test
    void gamesAlreadyInTheLibraryAreLeftOut() throws Exception {
        Path known = file("Ya/ya.exe", 10);
        file("Nuevo/nuevo.exe", 10);

        List<GameFolder> games = GameFolderScanner.scan(root, Set.of(known.toAbsolutePath().normalize()), () -> false);

        assertEquals(List.of("Nuevo"), folders(games));
    }

    @Test
    void theChosenFolderItselfCanBeAGame() throws Exception {
        file("juego.exe", 10);

        assertEquals(List.of(""), folders(scan()));
    }

    @Test
    void otherFilesAndWindowsFoldersAreIgnored() throws Exception {
        file("Juego/leeme.txt", 10);
        file("Juego/datos.dll", 10);
        file("$RECYCLE.BIN/x/papelera.exe", 10);
        file("Program Files/Cosa/cosa.exe", 10);

        assertEquals(List.of(), scan());
    }

    @Test
    void symbolicLinksAreNotFollowed() throws Exception {
        file("Real/juego.exe", 10);
        Path link = root.resolve("Enlace");
        try {
            Files.createSymbolicLink(link, root.resolve("Real"));
        } catch (UnsupportedOperationException | IOException e) {
            return; // sin permiso para crear enlaces (Windows sin modo desarrollador): no hay nada que probar
        }

        assertEquals(List.of("Real"), folders(scan()));
    }

    @Test
    void cancellingStopsEarlyAndKeepsWhatWasFound() throws Exception {
        file("A/a.exe", 10);
        file("B/b.exe", 10);
        int[] calls = {0};

        List<GameFolder> games = GameFolderScanner.scan(root, Set.of(), () -> ++calls[0] > 2);

        assertTrue(games.size() < 2, "Se paró antes de acabar");
    }

    @Test
    void aMissingFolderGivesNothingInsteadOfFailing() {
        assertEquals(List.of(), GameFolderScanner.scan(root.resolve("no-existe"), Set.of(), () -> false));
    }

    @Test
    void executableNamesAreCheckedWithoutCaseAndOnlyForExe() {
        assertTrue(GameFolderScanner.isGameExe(Path.of("Juego.EXE")));
        assertFalse(GameFolderScanner.isGameExe(Path.of("UNINS000.EXE")));
        assertFalse(GameFolderScanner.isGameExe(Path.of("juego.bat")));
        assertFalse(GameFolderScanner.isGameExe(Path.of(".exe")));
        assertTrue(GameFolderScanner.isGameExe(Path.of("Setsuna.exe")), "Empieza como «setup», pero no lo es");
        // Nombres japoneses (como texto: el sistema de archivos de pruebas puede no admitirlos)
        assertFalse(GameFolderScanner.isGameExeName("設定.exe"));
        assertFalse(GameFolderScanner.isGameExeName("環境設定.exe"));
        assertFalse(GameFolderScanner.isGameExeName("アンインストール.exe"));
        assertTrue(GameFolderScanner.isGameExeName("殻ノ少女.exe"));
    }
}
