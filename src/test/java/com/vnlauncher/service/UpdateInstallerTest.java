package com.vnlauncher.service;

import com.sun.net.httpserver.HttpServer;
import com.vnlauncher.service.UpdateInstaller.UpdateException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class UpdateInstallerTest {

    private static final String EXE = "VN-Launcher-1.0.1.exe";

    @TempDir
    Path tempDir;

    private HttpServer server;
    private byte[] installerBytes;
    private volatile String checksumBody;
    private volatile int checksumStatus = 200;
    private final AtomicInteger installerRequests = new AtomicInteger();
    private final List<Path> launched = new ArrayList<>();
    private UpdateInstaller installer;
    private Path tempRoot;

    @BeforeEach
    void setUp() throws Exception {
        installerBytes = new byte[1_000_000];
        new Random(7).nextBytes(installerBytes);
        checksumBody = sha256(installerBytes) + "  " + EXE + "\n";

        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/" + EXE, exchange -> {
            installerRequests.incrementAndGet();
            exchange.sendResponseHeaders(200, installerBytes.length);
            try {
                exchange.getResponseBody().write(installerBytes);
            } catch (IOException e) {
                // el cliente cortó (cancelar): normal
            }
            exchange.close();
        });
        server.createContext("/" + EXE + ".sha256", exchange -> {
            byte[] bytes = checksumBody.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(checksumStatus, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();

        tempRoot = Files.createDirectory(tempDir.resolve("tmp"));
        installer = new UpdateInstaller(HttpClient.newHttpClient(), tempRoot, launched::add);
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    private static String sha256(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    private UpdateService.Release release() {
        return release(installerBytes.length);
    }

    private UpdateService.Release release(long size) {
        String base = "http://127.0.0.1:" + server.getAddress().getPort() + "/";
        return new UpdateService.Release("1.0.1", "https://github.com/JulioInAction/vn-launcher/releases/tag/v1.0.1",
                base + EXE, base + EXE + ".sha256", size);
    }

    private long leftovers() throws IOException {
        try (Stream<Path> files = Files.list(tempRoot)) {
            return files.count();
        }
    }

    @Test
    void aDownloadWithTheRightHashLeavesTheInstallerReadyAndReportsProgress() throws Exception {
        List<long[]> progress = new ArrayList<>();

        Path file = installer.download(release(), (done, total) -> progress.add(new long[]{done, total}), () -> false);

        assertEquals(EXE, file.getFileName().toString());
        assertArrayEquals(installerBytes, Files.readAllBytes(file));
        assertFalse(Files.exists(file.resolveSibling(EXE + ".part")), "El .part se renombra");
        assertFalse(progress.isEmpty());
        long[] last = progress.getLast();
        assertEquals(installerBytes.length, last[0], "El último aviso es el total");
        assertEquals(installerBytes.length, last[1]);
        assertTrue(launched.isEmpty(), "Descargar no ejecuta nada");

        installer.launch(file);
        assertEquals(List.of(file), launched);
    }

    @Test
    void theChecksumFileMayBeUppercaseAndHaveNoName() throws Exception {
        checksumBody = sha256(installerBytes).toUpperCase() + "\r\n";

        assertTrue(Files.exists(installer.download(release(), (d, t) -> { }, () -> false)));
    }

    @Test
    void aWrongHashDeletesEverythingAndFails() throws Exception {
        checksumBody = "0".repeat(64) + "  " + EXE + "\n";

        UpdateException error = assertThrows(UpdateException.class,
                () -> installer.download(release(), (d, t) -> { }, () -> false));

        assertTrue(error.getMessage().contains("SHA-256"));
        assertEquals(0, leftovers(), "No queda ni el .part ni la carpeta");
        assertTrue(launched.isEmpty());
    }

    @Test
    void withoutTheChecksumNothingIsDownloaded() throws Exception {
        checksumStatus = 404;

        assertThrows(UpdateException.class, () -> installer.download(release(), (d, t) -> { }, () -> false));

        assertEquals(0, installerRequests.get(), "Sin huella ni se baja el instalador");
        assertEquals(0, leftovers());
    }

    @Test
    void anInvalidChecksumFileIsRefused() throws Exception {
        for (String bad : List.of("hola", "", "abc123  " + EXE, "z".repeat(64) + "  " + EXE, "a".repeat(5000))) {
            checksumBody = bad;
            assertThrows(UpdateException.class, () -> installer.download(release(), (d, t) -> { }, () -> false),
                    "Debería rechazar: " + bad.substring(0, Math.min(10, bad.length())));
        }
        assertEquals(0, installerRequests.get());
        assertEquals(0, leftovers());
    }

    @Test
    void aSizeThatDoesNotMatchTheReleaseIsRefused() throws Exception {
        assertThrows(UpdateException.class,
                () -> installer.download(release(installerBytes.length - 1), (d, t) -> { }, () -> false),
                "Pesa más de lo que dice la release");
        assertEquals(0, leftovers());

        assertThrows(UpdateException.class,
                () -> installer.download(release(installerBytes.length + 1), (d, t) -> { }, () -> false),
                "Pesa menos");
        assertEquals(0, leftovers());
    }

    @Test
    void cancellingHalfwayLeavesNoPartFile() throws Exception {
        AtomicInteger checks = new AtomicInteger();

        assertThrows(IOException.class,
                () -> installer.download(release(), (d, t) -> { }, () -> checks.incrementAndGet() > 3));

        assertEquals(0, leftovers(), "Ni el .part ni la carpeta");
        assertTrue(launched.isEmpty());
    }

    @Test
    void aReleaseWithoutInstallerIsRefused() {
        UpdateService.Release bare = new UpdateService.Release("1.0.1", "https://github.com/JulioInAction/vn-launcher");

        assertThrows(UpdateException.class, () -> installer.download(bare, (d, t) -> { }, () -> false));
    }

    @Test
    void oldInstallerFoldersAreCleanedButNotRecentOnesNorOthers() throws Exception {
        Path old = Files.createDirectory(tempRoot.resolve("vn-launcher-update111"));
        Files.writeString(old.resolve(EXE), "x");
        Files.setLastModifiedTime(old, java.nio.file.attribute.FileTime.from(java.time.Instant.now().minusSeconds(3 * 86400)));
        Path recent = Files.createDirectory(tempRoot.resolve("vn-launcher-update222"));
        Files.writeString(recent.resolve(EXE), "x");
        Path other = Files.createDirectory(tempRoot.resolve("otra-carpeta"));
        Files.setLastModifiedTime(other, java.nio.file.attribute.FileTime.from(java.time.Instant.now().minusSeconds(3 * 86400)));

        UpdateInstaller.cleanLeftovers(tempRoot, java.time.Duration.ofDays(1));

        assertFalse(Files.exists(old), "La vieja se borra, con lo que tenga dentro");
        assertTrue(Files.exists(recent), "Una reciente podría ser un instalador en marcha");
        assertTrue(Files.exists(other), "Una carpeta que no es nuestra no se toca");
    }

    @Test
    void discardRemovesTheInstallerAndItsFolderButNothingElse() throws Exception {
        Path file = installer.download(release(), (d, t) -> { }, () -> false);
        Path folder = file.getParent();

        UpdateInstaller.discard(file);

        assertFalse(Files.exists(file));
        assertFalse(Files.exists(folder));

        // Un archivo de otra carpeta: se borra el archivo, pero la carpeta no es nuestra y se queda
        Path foreign = Files.createDirectory(tempDir.resolve("mis-cosas"));
        Path other = Files.writeString(foreign.resolve(EXE), "x");
        UpdateInstaller.discard(other);
        assertFalse(Files.exists(other));
        assertTrue(Files.exists(foreign));

        UpdateInstaller.discard(null); // no revienta
    }
}
