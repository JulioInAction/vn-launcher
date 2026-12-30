package com.vnlauncher.service;

import com.vnlauncher.util.Messages;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * «Descargar e instalar»: baja el instalador de una release a una carpeta temporal, comprueba su
 * SHA-256 contra el {@code .sha256} que publica la Action y, si coincide, lo lanza.
 *
 * <p>La regla que no se salta: <b>nunca se ejecuta un archivo sin comprobar</b>. Si falta la huella, no
 * es válida, el tamaño no cuadra o el hash no coincide, se borra todo y se falla. Lo mismo si se
 * cancela a medias: no queda ni el {@code .part} ni la carpeta.
 *
 * <p>Los errores que el usuario debe leer son {@link UpdateException} (frase completa); el resto de
 * {@link IOException} es la red o el disco, y la pantalla lo cuenta con su propio texto.
 */
public class UpdateInstaller {

    private static final System.Logger LOG = System.getLogger(UpdateInstaller.class.getName());

    static final String TEMP_PREFIX = "vn-launcher-update";
    /**
     * DOWNLOAD_TIMEOUT es el tiempo que tiene el instalador para descargar la update
     */
    private static final Duration DOWNLOAD_TIMEOUT = Duration.ofMinutes(60);
    private static final Duration SHA_TIMEOUT = Duration.ofSeconds(30);
    private static final int BUFFER = 64 * 1024;
    /** Cada cuánto, como mucho, se avisa del progreso (para no inundar la interfaz). */
    private static final long PROGRESS_EVERY_NANOS = 100_000_000L;
    /** Una huella son 64 caracteres y el nombre; con esto sobra. */
    private static final int MAX_CHECKSUM_BYTES = 4096;
    private static final Pattern SHA256 = Pattern.compile("[0-9a-fA-F]{64}");

    /** Cómo se lanza el instalador. Se inyecta para que los tests no ejecuten nada. */
    @FunctionalInterface
    public interface Launcher {
        void launch(Path installer) throws IOException;
    }

    /** Avisa de lo descargado; {@code total} es lo que pesa el instalador según la release. */
    @FunctionalInterface
    public interface Progress {
        void update(long downloaded, long total);
    }

    /** Un fallo con una frase para el usuario: la huella no coincide, falta el archivo... */
    public static class UpdateException extends IOException {
        public UpdateException(String message) {
            super(message);
        }
    }

    private final HttpClient http;
    private final Path tempRoot;
    private final Launcher launcher;

    /**
     * @param tempRoot dónde crear la carpeta temporal; null = la del sistema
     * @param launcher cómo se ejecuta el instalador ya comprobado
     */
    public UpdateInstaller(HttpClient http, Path tempRoot, Launcher launcher) {
        this.http = http;
        this.tempRoot = tempRoot;
        this.launcher = launcher;
    }

    /**
     * Si en este ordenador se puede instalar desde la app: solo en Windows (el instalador es un
     * {@code .exe}). Con {@code -Dvnlauncher.updates.url} (modo de pruebas) también se ofrece en otros
     * sistemas, para poder ver la pantalla; allí no se ejecuta nada.
     */
    public static boolean supportedHere() {
        return isWindows() || System.getProperty("vnlauncher.updates.url") != null;
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
    }

    /** El lanzador de verdad: ejecuta el instalador en Windows; en otros sistemas solo lo apunta en el registro. */
    public static Launcher systemLauncher() {
        return installer -> {
            if (!isWindows()) {
                LOG.log(System.Logger.Level.INFO, "Instalador listo; fuera de Windows no se ejecuta: {0}", installer);
                return;
            }
            ProcessBuilder builder = new ProcessBuilder(installer.toString());
            builder.redirectOutput(ProcessBuilder.Redirect.DISCARD);
            builder.redirectError(ProcessBuilder.Redirect.DISCARD);
            builder.start(); // el instalador sigue vivo cuando esta app se cierra
        };
    }

    /**
     * Baja y comprueba el instalador. Llamar en segundo plano.
     *
     * @param progress  se avisa de cuánto se lleva (como mucho unas diez veces por segundo)
     * @param cancelled se consulta a cada trozo; si devuelve true (o se interrumpe el hilo) se
     *                  para y se borra lo descargado
     * @return el {@code .exe} ya comprobado, dentro de una carpeta temporal; si luego no se instala,
     *         {@link #discard}
     * @throws UpdateException si el archivo no es de fiar (sin huella, huella inválida, tamaño distinto o
     *                         hash que no coincide), o la descarga se cancela
     * @throws IOException     red o disco
     */
    public Path download(UpdateService.Release release, Progress progress, BooleanSupplier cancelled)
            throws IOException, InterruptedException {
        if (!release.hasInstaller()) {
            throw new UpdateException(Messages.text("updater.esta_version_no_trae_instalador"));
        }
        // La huella primero: es pequeña, y sin ella no merece la pena bajar 50 MB
        String expected = fetchChecksum(URI.create(release.checksumUrl()));

        Path dir = tempRoot == null ? Files.createTempDirectory(TEMP_PREFIX)
                : Files.createTempDirectory(tempRoot, TEMP_PREFIX);
        Path part = dir.resolve(fileName(release) + ".part");
        Path installer = dir.resolve(fileName(release));
        boolean done = false;
        try {
            String actual = downloadTo(URI.create(release.installerUrl()), part, release.installerSize(),
                    progress, cancelled);
            if (!actual.equalsIgnoreCase(expected)) {
                throw new UpdateException(Messages.text("updater.descarga_esta_danada_no_coincide"));
            }
            Files.move(part, installer, StandardCopyOption.ATOMIC_MOVE);
            done = true;
            return installer;
        } finally {
            if (!done) {
                deleteQuietly(part);
                deleteQuietly(installer);
                deleteQuietly(dir);
            }
        }
    }

    /** Ejecuta un instalador que {@link #download} ya comprobó. */
    public void launch(Path installer) throws IOException {
        launcher.launch(installer);
    }

    /** Borra un instalador descargado y su carpeta temporal (se ha cancelado o ya no hace falta). */
    public static void discard(Path installer) {
        if (installer == null) {
            return;
        }
        Path dir = installer.getParent();
        deleteQuietly(installer);
        // Solo la carpeta que hemos creado nosotros, nunca otra
        if (dir != null && dir.getFileName().toString().startsWith(TEMP_PREFIX)) {
            deleteQuietly(dir);
        }
    }

    /**
     * Borra las carpetas de instaladores que quedaron de actualizaciones anteriores (la app se cierra
     * al instalar y no puede borrar el instalador que acaba de lanzar). Solo las nuestras y con más de
     * {@code age} de antigüedad, para no tocar un instalador que aún esté en marcha.
     *
     * @param root null = la carpeta temporal del sistema
     */
    public static void cleanLeftovers(Path root, Duration age) {
        Path folder = root != null ? root : Path.of(System.getProperty("java.io.tmpdir"));
        Instant limit = Instant.now().minus(age);
        try (DirectoryStream<Path> old = Files.newDirectoryStream(folder, TEMP_PREFIX + "*")) {
            for (Path dir : old) {
                if (Files.isDirectory(dir) && !Files.isSymbolicLink(dir)
                        && Files.getLastModifiedTime(dir).toInstant().isBefore(limit)) {
                    deleteTree(dir);
                }
            }
        } catch (IOException e) {
            LOG.log(System.Logger.Level.WARNING, "No se pudieron limpiar los instaladores viejos: {0}", e.toString());
        }
    }

    private static void deleteTree(Path dir) throws IOException {
        try (Stream<Path> files = Files.walk(dir)) {
            for (Path path : (Iterable<Path>) files.sorted(Comparator.reverseOrder())::iterator) {
                deleteQuietly(path);
            }
        }
    }

    // ------------------------------------------------------------------ descarga

    private static String fileName(UpdateService.Release release) {
        return "VN-Launcher-" + release.version() + ".exe";
    }

    /** El hash que dice el {@code .sha256}: el primer «trozo» del archivo ({@code <hash>  <nombre>}). */
    private String fetchChecksum(URI uri) throws IOException, InterruptedException {
        HttpResponse<InputStream> response = http.send(request(uri, SHA_TIMEOUT), HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream body = response.body()) {
            if (response.statusCode() != 200) {
                throw new UpdateException(Messages.text("updater.no_ha_encontrado_huella_sha"));
            }
            byte[] bytes = body.readNBytes(MAX_CHECKSUM_BYTES + 1);
            if (bytes.length > MAX_CHECKSUM_BYTES) {
                throw invalidChecksum();
            }
            String[] tokens = new String(bytes, StandardCharsets.UTF_8).strip().split("\\s+");
            if (tokens.length == 0 || !SHA256.matcher(tokens[0]).matches()) {
                throw invalidChecksum();
            }
            return tokens[0].toLowerCase(Locale.ROOT);
        }
    }

    private static UpdateException invalidChecksum() {
        return new UpdateException(Messages.text("updater.huella_sha_256_esta_version"));
    }

    /** Escribe el archivo calculando el SHA-256 sobre la marcha. Devuelve el hash, en minúsculas. */
    private String downloadTo(URI uri, Path part, long expectedSize, Progress progress, BooleanSupplier cancelled)
            throws IOException, InterruptedException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Java siempre trae SHA-256", e); // no puede pasar
        }
        HttpResponse<InputStream> response = http.send(request(uri, DOWNLOAD_TIMEOUT), HttpResponse.BodyHandlers.ofInputStream());
        long written = 0;
        long lastReport = System.nanoTime();
        try (InputStream body = response.body()) {
            if (response.statusCode() != 200) {
                throw new IOException("GitHub respondió " + response.statusCode());
            }
            try (InputStream in = new DigestInputStream(body, digest);
                 OutputStream out = Files.newOutputStream(part, StandardOpenOption.CREATE_NEW,
                         StandardOpenOption.WRITE)) {
                byte[] buffer = new byte[BUFFER];
                int read;
                while ((read = in.read(buffer)) != -1) {
                    if (cancelled.getAsBoolean() || Thread.currentThread().isInterrupted()) {
                        throw new UpdateException(Messages.text("updater.descarga_cancelada"));
                    }
                    written += read;
                    if (written > expectedSize) { // más de lo que dice la release: no es el archivo
                        throw sizeMismatch();
                    }
                    out.write(buffer, 0, read);
                    long now = System.nanoTime();
                    if (now - lastReport >= PROGRESS_EVERY_NANOS) {
                        lastReport = now;
                        progress.update(written, expectedSize);
                    }
                }
            }
        }
        if (written != expectedSize) {
            throw sizeMismatch();
        }
        progress.update(written, expectedSize);
        return HexFormat.of().formatHex(digest.digest());
    }

    private static UpdateException sizeMismatch() {
        return new UpdateException(Messages.text("updater.descarga_esta_danada_no_pesa"));
    }

    private static HttpRequest request(URI uri, Duration duration) {
        return HttpRequest.newBuilder(uri)
                .header("User-Agent", "vn-launcher")
                .timeout(duration)
                .GET()
                .build();
    }

    private static void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            LOG.log(System.Logger.Level.WARNING, "No se pudo borrar {0}: {1}", path, e.toString());
        }
    }
}
