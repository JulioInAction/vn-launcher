package com.vnlauncher.service;

import com.vnlauncher.model.GameFolder;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;

/**
 * Busca juegos dentro de una carpeta: cada carpeta que tenga un {@code .exe} (descartando instaladores,
 * desinstaladores, configuración y redistribuibles) es un juego. Mira hasta {@link #MAX_DEPTH} niveles, así que
 * vale tanto {@code Juegos/CLANNAD/clannad.exe} como {@code Juegos/Key/CLANNAD/clannad.exe}.
 *
 * <p>En cuanto una carpeta tiene un ejecutable de juego, es un juego y no se mira dentro de ella: así no salen
 * como juegos sueltos sus carpetas {@code bin}, {@code tools} o {@code redist}. Sin interfaz y con tests.
 */
public final class GameFolderScanner {

    /** Niveles de carpetas por debajo de la elegida: {@code Juegos / Marca / Juego}. */
    static final int MAX_DEPTH = 3;
    /** Para no recorrer un disco entero por equivocación. */
    static final int MAX_FOLDERS_VISITED = 20_000;
    static final int MAX_GAMES = 1_000;

    /** Nombres de ejecutables que no son el juego (sin la extensión, en minúsculas). */
    private static final Pattern NOT_A_GAME = Pattern.compile(String.join("|",
            "unins\\d*", "uninst\\w*", "uninstall\\w*", "setup\\w*", "install\\w*", "installer\\w*",
            "vc_?redist.*", "vcredist.*", "dxsetup", "dxwebsetup", "directx.*", "dotnet.*", "ndp\\d.*", "oalinst",
            "physx.*", "xnafx.*", "msvc.*", "windowsinstaller.*", "7z.*", "winrar.*",
            "config\\w*", "configuration\\w*", "settings?", "options?", "setting\\w*", "cfg\\w*",
            "launchersetup", "leproc", "legui", "localeemulator", "lec", "ntlea\\w*", "applocale", "chcp",
            "crash\\w*", "unitycrashhandler\\w*", "notification_helper", "report\\w*", "bugreport\\w*",
            "update\\w*", "updater\\w*", "patch\\w*", "autorun", "readme", "register\\w*", "keygen\\w*",
            "設定", "環境設定", "コンフィグ", "オプション", "アンインストール.*", "セットアップ.*", "インストール.*",
            "起動設定", "画面設定"), Pattern.CASE_INSENSITIVE);

    /** Carpetas que nunca se recorren. */
    private static final Set<String> SKIPPED_FOLDERS = Set.of(
            "$recycle.bin", "system volume information", "windows", "program files", "program files (x86)",
            "programdata", "appdata", "node_modules", ".git", "__macosx");

    private GameFolderScanner() {
    }

    /**
     * @param root       la carpeta elegida por el usuario
     * @param knownExes  ejecutables que ya están en la biblioteca (rutas absolutas normalizadas): no se proponen
     * @param cancelled  se consulta a cada carpeta; si da true, se para y se devuelve lo encontrado hasta ahora
     * @return los juegos, ordenados por la ruta de su carpeta
     */
    public static List<GameFolder> scan(Path root, Set<Path> knownExes, BooleanSupplier cancelled) {
        List<GameFolder> found = new ArrayList<>();
        int[] visited = {0};
        visit(root.toAbsolutePath().normalize(), 0, knownExes, cancelled, found, visited);
        found.sort(Comparator.comparing(g -> g.folder().toString(), String.CASE_INSENSITIVE_ORDER));
        return found;
    }

    private static void visit(Path folder, int depth, Set<Path> knownExes, BooleanSupplier cancelled,
                              List<GameFolder> found, int[] visited) {
        if (cancelled.getAsBoolean() || found.size() >= MAX_GAMES || visited[0]++ >= MAX_FOLDERS_VISITED) {
            return;
        }
        List<Path> exes = new ArrayList<>();
        List<Path> subfolders = new ArrayList<>();
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(folder)) {
            for (Path entry : entries) {
                if (Files.isSymbolicLink(entry)) {
                    continue; // no se siguen enlaces: podrían salirse de la carpeta o dar vueltas en círculo
                }
                if (Files.isRegularFile(entry) && isGameExe(entry)) {
                    exes.add(entry);
                } else if (Files.isDirectory(entry) && !isSkipped(entry)) {
                    subfolders.add(entry);
                }
            }
        } catch (IOException | RuntimeException e) {
            return; // sin permiso o ilegible: se ignora
        }
        if (!exes.isEmpty()) {
            Path main = mainExe(folder, exes);
            List<Path> others = exes.stream().filter(p -> !p.equals(main)).sorted().toList();
            if (!isKnown(folder, exes, knownExes)) {
                found.add(new GameFolder(folder, main, others));
            }
            return; // un juego: no se mira dentro
        }
        if (depth >= MAX_DEPTH) {
            return;
        }
        subfolders.stream().sorted().forEach(sub -> visit(sub, depth + 1, knownExes, cancelled, found, visited));
    }

    /** Si alguno de los ejecutables de la carpeta ya está en la biblioteca, el juego ya está añadido. */
    private static boolean isKnown(Path folder, List<Path> exes, Set<Path> knownExes) {
        return exes.stream().anyMatch(exe -> knownExes.contains(exe.toAbsolutePath().normalize()));
    }

    static boolean isGameExe(Path file) {
        return isGameExeName(file.getFileName().toString());
    }

    /** Si un nombre de archivo es el de un ejecutable de juego (y no un instalador, una utilidad...). */
    static boolean isGameExeName(String name) {
        if (!name.toLowerCase(Locale.ROOT).endsWith(".exe")) {
            return false;
        }
        String stem = name.substring(0, name.length() - 4).strip();
        return !stem.isEmpty() && !NOT_A_GAME.matcher(stem).matches();
    }

    private static boolean isSkipped(Path folder) {
        String name = folder.getFileName().toString().toLowerCase(Locale.ROOT);
        return SKIPPED_FOLDERS.contains(name) || name.startsWith("$");
    }

    /**
     * El ejecutable más probable: el que más se parece al nombre de la carpeta; si ninguno, el más grande (el
     * juego suele pesar más que sus utilidades).
     */
    static Path mainExe(Path folder, List<Path> exes) {
        String folderKey = GameNames.normalize(folder.getFileName() == null ? "" : folder.getFileName().toString());
        return exes.stream().max(Comparator
                .comparingDouble((Path p) -> similarityToFolder(p, folderKey))
                .thenComparingLong(GameFolderScanner::size)
                .thenComparing(Comparator.<Path>naturalOrder().reversed())).orElseThrow();
    }

    private static double similarityToFolder(Path exe, String folderKey) {
        String name = exe.getFileName().toString();
        String stem = GameNames.normalize(name.substring(0, name.length() - 4));
        if (stem.isEmpty() || folderKey.isEmpty()) {
            return 0;
        }
        // Una letra suelta («a.exe») estaría «dentro» de casi cualquier nombre: la contención solo cuenta desde 3 letras
        boolean contained = Math.min(stem.length(), folderKey.length()) >= 3
                && (folderKey.contains(stem) || stem.contains(folderKey));
        if (contained) {
            return 1.0;
        }
        // Un parecido pequeño es casualidad (comparten una letra): no debe pesar más que el tamaño
        double ratio = GameNames.ratio(stem, folderKey);
        return ratio >= 0.5 ? ratio * 0.5 : 0;
    }

    private static long size(Path file) {
        try {
            return Files.size(file);
        } catch (IOException e) {
            return 0;
        }
    }
}
