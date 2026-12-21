# Plan después de la 1.0

Estado a 21/12/2026: la 1.0.0 está publicada. Este documento recoge **todo lo pendiente**, en el orden
recomendado, con lo necesario para hacer cada punto en una conversación nueva.

Cómo usarlo:
- Antes de empezar, leer [`handoff.md`](handoff.md): forma de trabajar, entorno de pruebas y
  decisiones que no se deben romper.
- Cada punto es independiente salvo donde dice «Depende de». Trae lo que ya existe, una propuesta,
  los pasos, los archivos, los tests, cómo comprobarlo y las **preguntas para el usuario**, que hay que
  hacerle antes de escribir código (él lo pide así).
- Las propuestas son eso: si el usuario decide otra cosa, manda él. Lo decidido se apunta aquí.
- Al terminar un punto: tacharlo (`~~…~~ — hecho`), anotar las decisiones tomadas y pasar lo que ya
  no se deba romper a la sección 4 de `handoff.md`.
- Las rutas de código son relativas a `src/main/java/com/vnlauncher/` salvo que digan otra cosa.

## Versiones propuestas

| Versión | Contenido | Puntos |
|---|---|---|
| 1.0.1 | Construir el instalador con una GitHub Action, más arreglos pequeños | 0, 1 |
| 1.1.0 | Descargar e instalar desde la app, tamaño de las portadas, traducción al inglés | 2, 3, 4 |
| 1.2.0 | Discord Rich Presence | 5 |
| 1.3.0 | Sincronizar con la lista de VNDB | 6 |
| algún día | Linux y Steam Deck | 7 |

La traducción (punto 4) va antes que Discord y VNDB a propósito: cada función nueva añade textos, y
cuantos menos haya cuando se monte la traducción, menos trabajo.

---

## 0. Restos de la 1.0 (pequeño)

**Preguntar primero al usuario** si ya probó en Windows, con el `.exe` instalado:
- restaurar una copia y importar un perfil (la app se reinicia sola);
- abrir la app dos veces (debe salir «VN Launcher ya está abierto»);
- exportar e importar el perfil;
- el aviso de actualizaciones y el punto de la barra lateral en el **tema claro**.

Si algo falla, arreglarlo antes de seguir (reproducir en Linux si se puede).

Arreglos pequeños:
- El «+» de «MIS ESTANTERÍAS» y el de «+ Nueva estantería» en la barra lateral son texto. Pasarlos a
  `Icons.plus()` (regla: iconos con `SVGPath`, nunca caracteres). Archivos: `ui/SidebarController.java`,
  `src/main/resources/com/vnlauncher/ui/sidebar.fxml`, `styles.css`. Comprobar en Xvfb que quedan
  centrados y del color del texto.
- Revisar otros iconos de texto que queden («▶  Jugar», «✕» de `ModalDialog.titleWithClose`, «✓  En tu
  biblioteca», chips «Estado: …  ✕»). Preguntar al usuario si quiere pasarlos todos a `Icons` o solo
  el «+»; no cambiarlos sin preguntar.

---

## 1. GitHub Action que construye el instalador

**Objetivo:** al subir una etiqueta `vX.Y.Z`, GitHub construye el instalador de Windows, calcula su
SHA-256 y deja una release en borrador con los dos archivos. El usuario solo revisa y publica.
Hace falta para el punto 2 (el SHA-256 lo usa «Descargar e instalar»).

**Qué hay ya:**
- Perfil `instalador` del `pom.xml`: `mvn clean package -P instalador` → `target/instalador/VN Launcher-X.Y.Z.exe`
  (con espacio en el nombre). Opciones de `jpackage` en `src/packaging/windows/installer.txt`.
- Necesita JDK 26 (`maven.compiler.release` = 26) y WiX Toolset 3 en Windows.
- La release 1.0.0 se subió a mano con el nombre `VN-Launcher-1.0.0.exe` (con guion). Mantener ese nombre.
- `UpdateService` lee `/releases/latest`, que **no** devuelve borradores ni prereleases: un borrador
  no avisa a nadie hasta que el usuario lo publica.

**Propuesta:** `.github/workflows/release.yml`:
1. Disparadores: `push` de etiquetas `v*` y `workflow_dispatch` (para probar sin publicar: en ese
   caso sube el instalador como artefacto del workflow y no crea release).
2. `runs-on: windows-latest` (o fijar `windows-2022` si en la imagen nueva no está WiX 3).
   `permissions: contents: write`.
3. `actions/checkout`, `actions/setup-java` (Temurin 26, caché de Maven).
4. WiX: comprobar si la imagen lo trae (`candle.exe`/`light.exe` en el PATH). Si no, instalarlo
   (`choco install wixtoolset` o la versión que admita el `jpackage` de JDK 26; comprobar en la
   documentación de `jpackage` qué versiones de WiX acepta).
5. Comprobar que la versión de la etiqueta coincide con la del `pom.xml`
   (`mvn -q help:evaluate -Dexpression=project.version -DforceStdout`); si no, fallar con un mensaje claro.
6. `mvn -B test` y después `mvn -B clean package -P instalador -DskipTests`.
7. Renombrar a `VN-Launcher-X.Y.Z.exe` y escribir `VN-Launcher-X.Y.Z.exe.sha256` con el formato de
   `sha256sum` (`<hash en minúsculas>  VN-Launcher-X.Y.Z.exe`), con `Get-FileHash -Algorithm SHA256`.
8. Notas de la release: la sección `## [X.Y.Z]` de `CHANGELOG.md` (extraerla con un script pequeño).
9. `gh release create vX.Y.Z --draft --title "VN Launcher X.Y.Z" --notes-file notas.md <exe> <sha256>`
   con `GITHUB_TOKEN`.

**Cuidado:**
- Los tests nunca han corrido en Windows. Si alguno falla allí (rutas, separadores, procesos), se
  arregla el test o el código; **nunca** se salta ni se desactiva un test para que pase.
- Subir archivos a `.github/workflows/` puede necesitar un permiso especial del token (`workflow`).
  Si el push se rechaza por eso, decírselo al usuario (puede crear el archivo desde la web de GitHub
  o dar ese permiso); no buscar otra vía.
- Sin firma de código, SmartScreen seguirá avisando. Firmar cuesta dinero: no hacerlo sin que el
  usuario lo pida.

**Documentación a tocar:** `handoff.md` («Publicar una versión»), `development.md` («Instalador para
Windows»), `README.md` si cambia algo de la instalación, `CHANGELOG.md`.

**Comprobación:** lanzar el workflow a mano (`workflow_dispatch`) en la rama y mirar que el
artefacto se descarga e instala. Después, con el usuario, publicar la 1.0.1 con la etiqueta
`v1.0.1` (subir antes la versión del `pom.xml` y el `CHANGELOG.md`). Para ver el estado de una
ejecución: `gh api repos/JulioInAction/vn-launcher/actions/runs` (en este entorno, `gh` solo funciona
con `gh api`).

**Preguntas para el usuario:**
- ¿Borrador para revisarlo (propuesta) o publicar directamente?
- ¿Subir también la versión portable (`.zip` con la carpeta)?
- ¿Qué versión estrena la Action: 1.0.1 con los arreglos del punto 0, o esperar a la 1.1.0?

---

## 2. «Descargar e instalar» desde la app

**Depende de:** punto 1 (necesita el `.exe` y su `.sha256` en cada release).

**Objetivo (pedido por el usuario):** un botón «Descargar e instalar» que baja el `.exe` de la release a
una carpeta temporal con progreso, comprueba su SHA-256 (el publicado por la Action), lo lanza y
cierra la app. Si el hash no coincide, se borra el archivo y se avisa, sin ejecutar nada.

**Qué hay ya:**
- `service/UpdateService.java`: `check()` devuelve `Result(status, release, checkedAt)`, con
  `Release(version, url)`. Lee `tag_name` y `html_url` del JSON de GitHub; solo se fía de enlaces de
  `https://github.com/JulioInAction/vn-launcher/`. Tests en `UpdateServiceTest` (servidor HTTP local).
- `ui/SettingsController.java`, `renderUpdates()`: recuadro azul «Hay una versión nueva: X» con
  «Ver novedades» (botón principal de 44 px que abre la página de la release).
- El `HttpClient` de `AppContext` sigue redirecciones (las descargas de GitHub redirigen a otro dominio).
- Para cerrar la app: `Platform.exit()`; `Main.stop()` y `AppContext.shutdown()` cierran las sesiones
  de juego abiertas y sueltan el bloqueo de instancia única.

**Propuesta:**
1. `UpdateService`: leer también `assets[]` (`name`, `browser_download_url`, `size`). `Release` gana
   `installerUrl`, `checksumUrl` y `installerSize`, que pueden faltar (releases antiguas o subidas a
   mano): entonces solo se ofrece «Ver novedades».
   - Solo se aceptan URLs que empiecen por
     `https://github.com/JulioInAction/vn-launcher/releases/download/`.
   - Nombres esperados: `VN-Launcher-<versión>.exe` y `VN-Launcher-<versión>.exe.sha256`.
2. Descarga (método nuevo, en segundo plano):
   - Carpeta temporal propia (`Files.createTempDirectory("vn-launcher-update")`), archivo `.part`.
   - El SHA-256 se calcula mientras se descarga (`DigestInputStream`) y se compara con el primer token
     del `.sha256`, sin distinguir mayúsculas.
   - Avisa del progreso (bytes descargados y total) y se puede cancelar (`Task.cancel()`).
   - Si el hash no coincide, falta el `.sha256` o el tamaño no cuadra: borrar y fallar. Nunca ejecutar
     un archivo sin comprobar.
   - Al terminar bien, renombrar el `.part` a `.exe`.
3. Lanzar: `new ProcessBuilder(exe).start()` y después `Platform.exit()`. El lanzador se inyecta
   (interfaz o función) para que los tests no ejecuten nada.
4. Interfaz, dentro del recuadro azul (`renderUpdates`):
   - Botón principal «Descargar e instalar» y, al lado, «Ver novedades» como secundario.
   - Durante la descarga: barra de progreso, «Descargando… 12,3 de 85,0 MB» (`Formats.fileSize`) y
     «Cancelar».
   - Después: «Comprobando…» y, antes de cerrar, diálogo «Se cerrará VN Launcher para instalar la X»
     con «Instalar ahora» / «Cancelar» (ver preguntas).
   - Si falla: línea en el recuadro con el motivo y «Reintentar». Sin red es un error esperado
     (aviso, no el diálogo «Algo ha fallado»).
   - Solo en Windows: en otros sistemas no hay `.exe` que instalar; solo «Ver novedades».
   - Si hay un juego abierto, avisar antes: al cerrar la app se cierra su sesión de juego.

**Tests** (`UpdateServiceTest` o uno nuevo con servidor HTTP local):
- Lee los assets y deja vacías las URLs si faltan.
- Rechaza URLs de fuera del repositorio.
- Descarga con hash correcto: el archivo queda y se llamaría al lanzador.
- Hash incorrecto o `.sha256` ausente: no queda archivo y no se lanza nada.
- Avisa del progreso y se puede cancelar a medias sin dejar el `.part`.

**Comprobación:** en Xvfb con `-Dvnlauncher.updates.url` y un servidor local que sirva un JSON con
assets que apunten a él mismo. Para eso habrá que permitir, solo en modo prueba, URLs locales (por
ejemplo, que el prefijo de confianza salga de la misma propiedad). La prueba real del instalador la
hace el usuario en Windows con una release de verdad.

**Preguntas para el usuario:**
- ¿Diálogo de confirmación antes de cerrar la app (propuesta) o cerrar directamente al terminar?
- ¿«Ver novedades» se queda como botón secundario al lado?
- ¿Se puede cancelar la descarga (propuesta: sí)?
- El instalador se abre con su asistente normal (el usuario pulsa «Instalar»). ¿Basta o se quiere
  instalación silenciosa? (Habría que comprobar qué opciones admite el `.exe` de `jpackage`.)

---

## 3. Deslizador del tamaño de las portadas (1.1)

**Objetivo:** cambiar en tiempo real el tamaño de las portadas de la biblioteca con un deslizador y
con Ctrl + rueda del ratón.

**Qué hay ya:**
- `ui/LibraryController.java`: `COVER_WIDTH = 176`, `COVER_HEIGHT = 264` (proporción 2:3), usados en
  `createTile`, `grid.setPrefTileWidth` y los `maxWidth` de título y desarrollador.
- `ui/CoverView.java`: tamaño fijo en el constructor (min, pref y max), recorte redondeado fijo, y la
  imagen se pide ya al tamaño final por la escala de la pantalla (`new Image(url, width * scale, …)`).
- La franja «Continuar» y las fichas no cambian.

**Decisión ya tomada (traspaso de la 1.0):** cada portada se carga **una sola vez** a 260 px × escala
de pantalla, con suavizado, y el `ImageView` la reduce al tamaño elegido. Si así va a tirones,
**avisar al usuario antes de cambiar de enfoque**.

**Propuesta:**
1. Rango de 120 a 260 px de ancho (alto = ancho × 1,5), por defecto 176 (el de ahora).
2. `LibraryController` tiene un `DoubleProperty coverWidth`. Lo enlazan:
   - `grid.prefTileWidthProperty()` y los `maxWidth` de los textos;
   - un `CoverView` redimensionable: constructor o fábrica nueva que reciba la propiedad y enlace
     tamaño, recorte (`Rectangle` del clip) y `fitWidth`/`fitHeight` del `ImageView`. La etiqueta
     «Sensible» y la insignia «No encontrado» se recolocan solas en el `StackPane`. El `CoverView` de
     tamaño fijo se queda como está para el resto de pantallas.
3. Deslizador en la fila de los filtros, entre los chips y «Ordenar por» (o en la cabecera, junto al
   ojo): un `Slider` con iconos de portada pequeña y grande a los lados (`Icons`).
4. Ctrl + rueda: filtro de `ScrollEvent` en el `ScrollPane` de la biblioteca; con `isShortcutDown()`
   cambia el tamaño a saltos (por ejemplo, 8 px) y consume el evento para que no se desplace la página.
5. Se guarda en `setting` (`library.cover_size`) con un retraso (`PauseTransition` de 400 ms) para no
   escribir en cada movimiento. Un valor que no se entienda o esté fuera del rango vuelve al de por defecto.
6. La lógica pura (límites, saltos de la rueda, leer el ajuste) en una clase sin interfaz con tests.

**Tests:** límites y redondeo; Ctrl + rueda arriba y abajo; ajuste por defecto, guardado y valor raro;
si es un ajuste de este ordenador, `PendingOperations.keepLocalSettings` lo conserva al importar un perfil.

**Comprobación:** biblioteca con muchas novelas (200 o más) en Xvfb; mover el deslizador y mirar que
no va a tirones ni se ven borrosas. Para tener tantas sin gastar peticiones a VNDB, preparar la base
de datos de pruebas con un script que copie filas e imágenes locales.

**Preguntas para el usuario:**
- Rango y tamaño por defecto (propuesta: 120–260, 176).
- ¿Dónde va el deslizador?
- ¿El tamaño es de este ordenador (como la ventana: no cambia al importar un perfil) o viaja con el
  perfil? Propuesta: de este ordenador, porque depende de la pantalla.
- ¿Ctrl + 0 para volver al tamaño por defecto?

---

## 4. Traducción completa al inglés (1.1)

**Objetivo:** toda la app en inglés o en español, a elegir en Ajustes.

**Qué hay ya (preparado durante la 1.0):**
- Las frases son plantillas completas (`String.format` / `MessageFormat`, plurales con `choice`), sin
  pegar trozos. Las negritas van con `<b>…</b>` y `RichText`.
- Fechas con patrones fijos en `util/Formats.java`, porque el instalador no lleva `jdk.localedata`
  (los datos de idioma que no son inglés). El inglés sí viene en `java.base`, así que
  `Locale.ENGLISH` funciona; el español hay que seguir haciéndolo a mano (por ejemplo, la coma decimal
  de `Formats.fileSize` y `VnFacts.thousands`).
- Tamaño aproximado: unos 630 literales en `ui/*.java` (no todos son texto visible), 74 textos en
  los `.fxml` y textos visibles en unos 30 archivos fuera de `ui/` (`service/`, `model/`, `util/`,
  `app/`, `api/`, `db/`): mensajes de error, nombres de enums (`PlayStatus`, `LibrarySort`, `BlurLevel`,
  `Theme`, `BackupKind`…), tablas de `VnFacts` (idiomas y plataformas), `RelativeTime`, `PlayTime`.
- Los datos de VNDB (títulos, descripciones, etiquetas) vienen en inglés y no se traducen.

**Qué NO se traduce** (son identificadores guardados, no texto):
valores de `setting` (`oscuro`, `ninguna`…), claves de color de estantería (`rosa`…), nombres de los
archivos de copia (`…-semanal.db`), carpetas internas (`pendiente/`) y el argumento `--esperar-pid`.
Lo que se ve de ellos (por ejemplo, «Semanal» en la lista de copias) sí se traduce.

**Propuesta, en commits separados que dejen la app funcionando en cada paso:**
1. **Infraestructura:**
   - `src/main/resources/com/vnlauncher/i18n/messages.properties` (español, el idioma base) y
     `messages_en.properties`. Los `.properties` se leen en UTF-8 desde Java 9.
   - Una clase de acceso (por ejemplo `util/Messages`) con `text(key)` y `format(key, args…)`
     (`MessageFormat` con el `Locale` del idioma elegido).
   - `ui/Views.load` pasa el bundle al `FXMLLoader` (`setResources`) para usar `%clave` en los `.fxml`.
   - Ajuste `language` (`es`, `en`; ver preguntas) leído al arrancar, antes de crear la primera vista.
   - Ojo con los módulos: el bundle está en el mismo módulo `com.vnlauncher` y se carga desde una clase
     suya; comprobar que se encuentra con la app empaquetada (`jlink`/`jpackage`) y no solo con
     `mvn javafx:run`.
2. **Formatos por idioma:** `Formats` (fecha y hora; propuesta en inglés: `MMM d, yyyy, h:mm a` o
   `yyyy-MM-dd HH:mm`), separador decimal y de miles, `RelativeTime` («hace 3 h» / «3 h ago»),
   `PlayTime`. Los patrones van en el bundle.
3. **Pasar los textos pantalla a pantalla:** barra lateral → biblioteca → buscar → ficha (y
   `DetailLayout`) → diálogos → ajustes → avisos y errores (`ErrorReporter`, `StartupNotices`,
   `Notice`) → servicios y enums → `VnFacts`. Claves por pantalla: `library.empty.title`,
   `detail.menu.refresh`…
4. **Selector en Ajustes → Apariencia:** un `Segmented` «Español / English» (como el del tema).
   Cambiar de idioma reinicia la app con `Relauncher` (ya existe) o se aplica al volver a abrirla
   (ver preguntas).
5. **Inglés:** Claude escribe la traducción; el usuario la revisa.

**Tests:**
- Los dos bundles tienen exactamente las mismas claves.
- Cada patrón se puede formatear sin error, y los de `choice` con 0, 1 y 2.
- Cada `%clave` de los `.fxml` existe en el bundle.
- Una prueba que busque literales con letras españolas (á, é, ñ, ¿…) en `ui/*.java` y falle si
  aparece uno nuevo fuera de una lista permitida (para no volver a meter textos sueltos).
- Los tests actuales que comparan textos en español siguen pasando con el idioma español.

**Comprobación:** recorrer todas las pantallas en Xvfb en los dos idiomas buscando textos sin
traducir, textos cortados (el inglés suele ser más corto, el alemán no) y fechas.

**Preguntas para el usuario:**
- Idioma por defecto la primera vez: ¿el del sistema (inglés si el sistema está en inglés, español en
  otro caso) o siempre español?
- ¿Cambiar de idioma reinicia la app (más sencillo y seguro) o se aplica en el momento?
- ¿El idioma es de este ordenador o viaja con el perfil? Propuesta: de este ordenador.
- Formato de fecha en inglés.
- El registro de errores (`logs/`), ¿se queda en español? Propuesta: sí, es para el desarrollador.
- ¿README en inglés también (por ejemplo, `README.en.md`)?

---

## 5. Discord Rich Presence (1.2)

**Objetivo:** mientras un juego está abierto, que el perfil de Discord muestre «Jugando a *VN* ·
*ruta en curso*», con el tiempo transcurrido y la portada.

**Qué hay ya:**
- `service/PlaytimeTracker.java`: avisa a sus `Listener` con `sessionStarted(vnId)` y
  `sessionEnded(vnId, played)`, desde su propio hilo.
- `service/LibraryService.currentRoute(vnId)`: la ruta en curso y su heroína (lo usa la franja «Continuar»).
- `ContentFilter.isSensitive(...)` dice si una portada es sensible.

**Protocolo** (IPC local de Discord, en Java puro, sin librerías; comprobar los detalles en la
documentación de Discord antes de programar):
- Windows: tubería con nombre `\\.\pipe\discord-ipc-0` (probar del 0 al 9). Java la abre como un
  archivo (`RandomAccessFile` en modo `"rw"`). Linux, si algún día hace falta: socket Unix en
  `$XDG_RUNTIME_DIR/discord-ipc-0` (`UnixDomainSocketAddress`).
- Cada mensaje: código de operación (int32 little-endian), longitud (int32 little-endian) y JSON en
  UTF-8. Operaciones: 0 HANDSHAKE, 1 FRAME, 2 CLOSE, 3 PING, 4 PONG.
- Saludo: `{"v": 1, "client_id": "<id>"}` → Discord responde con un evento `READY`.
- Actividad: `{"cmd": "SET_ACTIVITY", "args": {"pid": <pid>, "activity": {...}}, "nonce": "<uuid>"}`;
  para borrarla, `"activity": null`.
- `activity`: `details` = título; `state` = ruta en curso (si hay); `timestamps.start` = inicio de la
  sesión en segundos; `assets.large_image` = la portada (comprobar si Discord acepta una URL externa,
  como la de VNDB, o solo imágenes subidas a la aplicación; si no, el logo) y `large_text` = título.

**Propuesta:**
1. `service/discord/` con:
   - la codificación de mensajes (pura, con tests);
   - la construcción del JSON de la actividad (pura, con tests);
   - `DiscordPresenceService`, que escucha a `PlaytimeTracker`, se conecta al empezar una sesión, pone
     la actividad, la borra al acabar y se desconecta.
2. Si Discord no está abierto o falla algo: no hacer nada y apuntarlo en el registro (nivel INFO),
   sin avisos. Reintentar en la siguiente sesión de juego.
3. Privacidad: si la portada es sensible según `ContentFilter`, no mandarla (usar el logo).
4. Ajustes: tarjeta «Discord» con el interruptor «Mostrar en Discord a qué estás jugando» y una línea
   de estado («Conectado» / «Discord no está abierto»). Ajuste `discord.enabled`.
5. El *client ID* sale de una aplicación del Discord Developer Portal que **crea el usuario** (su
   nombre es lo que Discord muestra en «Jugando a …»). No es secreto: va como constante en el código.
6. Al cerrar la app (`AppContext.shutdown`), borrar la actividad y cerrar la conexión.

**Tests:** codificación y decodificación de mensajes; JSON de la actividad con y sin ruta y con
portada sensible; el servicio con un canal falso en memoria (interfaz `IpcChannel`): saludo, poner,
borrar, Discord cerrado y reconexión.

**Comprobación:** las piezas puras, con los tests. La prueba real la hace el usuario en Windows con
Discord abierto.

**Preguntas para el usuario:**
- ¿Activado por defecto o no? (Propuesta: no; se activa en Ajustes.)
- ¿Que se vea el título de la novela o solo «Jugando a una novela visual»?
- ¿Mostrar la ruta en curso?
- Que cree la aplicación en el Discord Developer Portal y pase el *client ID* (y, si hace falta, suba
  el logo como imagen de la aplicación).

---

## 6. Sincronizar con la lista de VNDB (1.3)

**Objetivo:** que los estados de la biblioteca se reflejen en la lista del usuario en VNDB (y, quizá,
traer de VNDB lo que ya tiene allí).

**Qué hay ya:**
- Ajustes tiene la tarjeta «Cuenta de VNDB» desactivada («Próximamente»): campo «Token de la API» y
  botón «Conectar» (`src/main/resources/com/vnlauncher/ui/settings-view.fxml`).
- Decisión de la 1.0 sobre las listas de VNDB: Jugando → Playing (1), Completada → Finished (2),
  En pausa → Stalled (3), Abandonada → Dropped (4); Pendiente → ninguna.
- `api/VndbClient.java` y `api/RateLimiter.java` (190 peticiones cada 5 minutos, compartidas con la búsqueda).

**API** (comprobar en <https://api.vndb.org/kana> antes de programar):
- Token en la cabecera `Authorization: token <token>`. El usuario lo crea en su perfil de VNDB, con
  permisos de lectura y escritura de la lista.
- `GET /authinfo`: comprueba el token (nombre de usuario y permisos, por ejemplo `listread` y `listwrite`).
- `PATCH /ulist/<id de la VN>`: añadir o cambiar una entrada (`labels_set`, `labels_unset`, `started`,
  `finished`, `vote`…).
- `POST /ulist`: leer la lista de un usuario (filtros y campos, como `/vn`).
- `DELETE /ulist/<id>`: quitar una entrada.

**Propuesta (a cerrar con el usuario):**
1. Primera versión, solo de la app a VNDB: al cambiar el estado de una VN (automático o a mano), se
   ponen en VNDB las etiquetas que tocan y se quitan las demás de 1 a 4. Las otras etiquetas del
   usuario (Wishlist, las suyas propias) no se tocan.
2. Sin conexión: cola de cambios pendientes en la base de datos (migración nueva, por ejemplo
   `009_vndb_sync_queue.sql`), que se envía en segundo plano respetando el `RateLimiter`.
3. La correspondencia estado → etiquetas, pura y con tests.
4. Ajustes: activar la tarjeta. Pegar el token → «Conectar» comprueba `/authinfo` → «Conectado como
   *usuario*» con «Desconectar» y «Sincronizar ahora».
5. El token **es un secreto**:
   - no escribirlo nunca en el registro;
   - **no exportarlo** en el perfil (`ProfileService`) o, si se exporta, decirlo en el diálogo;
   - al importar un perfil, conservar el de este ordenador (`PendingOperations.keepLocalSettings`).

**Tests:** correspondencia de estados; cola sin conexión y reintentos; que el token no sale en el
`.zip` del perfil ni en el registro; comprobación del token con un servidor HTTP local.

**Preguntas para el usuario:**
- ¿Solo de la app a VNDB, o también traer de VNDB (añadir a la biblioteca lo que esté en su lista)?
- ¿Se sincroniza cada cambio en el momento, o solo con «Sincronizar ahora»?
- Quitar una novela de la biblioteca, ¿la quita también de la lista de VNDB? (Propuesta: no.)
- ¿Fechas de inicio y fin a partir de las partidas? ¿Notas?
- Pendiente, ¿sin etiqueta (como se decidió) o Wishlist (5)?

---

## 7. Linux y Steam Deck (algún día)

**Situación:** en Linux la app arranca desde el código, pero no lanza juegos de Windows (no usa Wine
ni Proton). Solo hay instalador para Windows (`src/packaging/linux/portable.txt` genera una carpeta).

**Ideas, sin decidir:**
- Lanzar los `.exe` con Wine o Proton (por ejemplo, con `umu-launcher`), con un prefijo por juego.
  Afecta a `LaunchService`, `ProcessStarter`, `ProcessScanner` (detectar que el juego sigue abierto
  para contar el tiempo) y a Locale Emulator (que en Linux no aplica; habría que usar el idioma del prefijo).
- Empaquetar como AppImage o Flatpak.
- Steam Deck: pantalla de 1280×800 (el ancho mínimo de la ventana es 1200 px), manejo con mando
  (recorrido del foco de JavaFX) y añadirla a Steam como juego ajeno a Steam.

No empezar sin hablarlo con el usuario: es un proyecto grande en sí mismo.
