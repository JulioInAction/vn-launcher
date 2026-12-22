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
| 1.1.0 | Descargar e instalar desde la app, tamaño de las portadas, orden por sagas y nombres japoneses o localizados, traducción al inglés | 2, 3, 8, 4 |
| 1.2.0 | Discord Rich Presence | 5 |
| 1.3.0 | Sincronizar con la lista de VNDB | 6 |
| algún día | Linux y Steam Deck | 7 |

El punto 8 (sagas y nombres) se numeró el último porque se añadió después, pero va antes de la
traducción: añade ajustes y textos.

La traducción (punto 4) va antes que Discord y VNDB a propósito: cada función nueva añade textos, y
cuantos menos haya cuando se monte la traducción, menos trabajo.

---

## ~~0. Restos de la 1.0 (pequeño)~~ — hecho

El usuario probó en Windows, con el `.exe` instalado, restaurar y exportar/importar el perfil, la
instancia única y el aviso de actualizaciones en el tema claro: todo bien.

Decisión del usuario: pasar **todos** los iconos de texto a vectores (no solo el «+»). Hecho:
«+», «✕», «✓», «‹», «▶» y las flechas de «Subir» y «Bajar» son ahora `Icons` y siguen el color de su
botón con `-vn-icon` (regla en `handoff.md`, sección 4, y en `design.md`). Comprobado en Xvfb en los
dos temas. Se dejó como texto la pista «← → para pasar» del visor de capturas, porque son flechas
dentro de una frase, no un icono.

---

## ~~1. GitHub Action que construye el instalador~~ — hecho

`.github/workflows/release.yml`, descrita en `development.md` («Release automática») y `handoff.md`
(«Publicar una versión»). Decisiones del usuario: la release sale **en borrador**, solo el `.exe` y su
`.sha256` (sin versión portable) y la estrena la 1.0.1. Probada de punta a punta: la ejecución a mano
(2 min 17 s en `windows-latest`, con WiX y Temurin 26 ya incluidos, y los 270 tests pasando en Windows)
y después la de la etiqueta `v1.0.1`, que dejó el borrador con los dos archivos. La 1.0.1 está
publicada.

Lección: la release se crea **solo** subiendo la etiqueta desde la terminal. Si se crea a mano desde la
web, la Action falla al final con «Ya existe una release» y hay que borrarla (la etiqueta se queda) y
volver a lanzar la ejecución con «Re-run all jobs».

Sin firma de código, SmartScreen seguirá avisando; firmar cuesta dinero y no se hace sin que el usuario
lo pida.

---

## ~~2. «Descargar e instalar» desde la app~~ — hecho (falta la prueba real en Windows)

En Ajustes → Acerca de, el recuadro azul «Hay una versión nueva» ofrece «Descargar e instalar». Baja el
`.exe` de la release a una carpeta temporal con barra de progreso («Descargando… 5,0 MB de 12,0 MB»),
comprueba su SHA-256 con el `.sha256` de la release, pide confirmar («Se cerrará VN Launcher para
instalar la X», con «Instalar ahora» / «Cancelar»), lanza el instalador y cierra la app.

Decisiones del usuario:
- Diálogo de confirmación antes de cerrar (no se cierra directamente).
- **Sin «Ver novedades» al lado**: con instalador solo está «Descargar e instalar». «Ver novedades»
  sigue saliendo cuando la release no trae instalador (antiguas, subidas a mano) y en sistemas que no
  son Windows.
- Descarga cancelable («Cancelar»; no deja ni el `.part` ni la carpeta).
- El instalador se abre con su asistente normal, no en silencio.

Cómo está hecho:
- `UpdateService.Release` gana `installerUrl`, `checksumUrl` y `installerSize` (`hasInstaller()`). Solo
  acepta los archivos `VN-Launcher-<versión>.exe` y `.exe.sha256` alojados en
  `https://github.com/JulioInAction/vn-launcher/releases/download/` (sin `..`, parámetros ni otro nombre).
- `service/UpdateInstaller`: primero baja la huella (si falta o no vale, ni se baja el instalador);
  descarga a `.part` calculando el SHA-256 al vuelo; comprueba tamaño y hash; renombra a `.exe`. Cualquier
  fallo o cancelación borra todo. El lanzador se inyecta (`Launcher`) y `discard` borra un instalador ya
  descargado. `cleanLeftovers` borra, al arrancar, las carpetas `vn-launcher-update*` de más de un día
  (la app se cierra al instalar y no puede borrar el instalador que lanzó).
- `SettingsController`: estados `IDLE / DOWNLOADING / VERIFYING / FAILED`. Si se sale de Ajustes mientras
  baja, la descarga se cancela. Con un juego abierto, el diálogo lo avisa (el juego sigue abierto, pero
  se deja de contar su tiempo). Sin red es un error esperado (línea en el recuadro y «Reintentar»).
- Solo en Windows (`UpdateInstaller.supportedHere()`). Con `-Dvnlauncher.updates.url` también se ofrece
  en otros sistemas, y las descargas de confianza pasan a ser las de ese mismo servidor; allí el lanzador
  solo apunta en el registro, no ejecuta nada.

Probado: tests con servidor HTTP local (hash bueno y malo, sin huella, huella inválida, tamaño que no
cuadra, cancelar a medias, URLs de fuera) y la interfaz en Xvfb con `tools/fake-release-server/server.py`
(progreso, cancelar, hash malo con «Reintentar», confirmar y cerrar; sin restos en la carpeta temporal).

**Falta la prueba real en Windows**, con una release de verdad más nueva que la instalada: que el
asistente se abra, que no se pelee con la app aún cerrándose y que sustituya la versión conservando los
datos.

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

---

## 8. Orden por sagas y nombres japoneses o localizados (1.1)

**Petición del usuario (22/12/2026):** que en la biblioteca el orden por nombre tenga en cuenta la saga
(por ejemplo, «Kara no Shoujo», «Kara no Shoujo - The Second Episode» y «Kara no Shoujo - The Last
Episode», en ese orden y juntas) y, si se puede, una opción para ver los nombres en japonés o localizados
cuando la novela los tenga.

### Qué hay ya
- `service/LibrarySort.java`: «Título» ordena por `vn.title()` sin distinguir mayúsculas
  (`String.CASE_INSENSITIVE_ORDER`); todos los órdenes desempatan por título. Con eso, «… - The Last
  Episode» saldría **antes** que «… - The Second Episode» (la L va antes que la S).
- Tabla `vn`: `title` (el título de VNDB, romanizado cuando el original no es latino) y `alt_title` (el
  título original, normalmente en japonés). `VisualNovel.title()` y `altTitle()`.
- VNDB devuelve las relaciones entre novelas (`relations.id`, `title`, `relation`, `relation_official`),
  pero **hoy no se guardan**: solo se piden en el panel de la búsqueda, para mostrar «Secuela de X»
  (`VndbClient.VN_DETAIL_FIELDS`, `CatalogService.mainRelation`). No hay tabla de relaciones.
- VNDB también devuelve `titles` (`lang`, `title`, `latin`, `official`, `main`): todos los nombres por
  idioma. Tampoco se piden ni se guardan.
- `LibraryQuery.normalize` ya sirve para comparar nombres sin mayúsculas ni tildes.

### Datos reales de VNDB (comprobados el 22/12/2026)
- «Kara no Shoujo» (v810) → `seq` «Kara no Shoujo - The Second Episode» (v5922) → `seq` «Kara no Shoujo - The
  Last Episode» (v17012). Cada una declara también la inversa (`preq`), así que la cadena se puede seguir
  desde cualquier extremo.
- Pero «Kara no Shoujo» tiene además `preq` «Cartagra» (v515, oficial) y una `char` (personajes
  compartidos) **no oficial** con Danganronpa Forge:Re. Y Cartagra tiene `fan` (fandisc) y `char`
  (PP -Pianissimo-). Hay que decidir qué tipos de relación forman una «saga»: si valen todas, medio
  catálogo acaba en la misma saga.
- Nombres: «Kara no Shoujo» (v810) lleva `title` «Kara no Shoujo», `alttitle` «殻ノ少女» y, en `titles`, un
  título oficial en inglés «Kara no Shojo» (otra romanización), uno en japonés, y chinos. «Cartagra»
  trae el inglés «Cartagra ~Affliction of the Soul~», muy distinto del romanizado. Muchas novelas solo
  tienen el japonés.

### Decisiones del usuario (22/12/2026)
- **Sagas:** solo cuentan las secuelas/precuelas **oficiales** (`seq`/`preq` con `relation_official` en
  verdadero). Cualquier relación no oficial no cuenta **en absoluto**, ni para agrupar ni para ordenar.
  El resto de tipos (`char`, `fan`, `side`...) tampoco, como en la propuesta.
- **Nombres:** se sigue la propuesta de abajo (ajuste «Nombres de las novelas» con Romanizado / Original /
  Localizado).
- Lo demás (si el orden por sagas va siempre o con interruptor, idioma de «Localizado», etc.) sigue
  abierto: se pregunta al empezar el punto.

### A. Orden por saga
Propuesta:
1. **Qué es una saga:** las novelas de la biblioteca unidas por relaciones oficiales `seq`/`preq`
   (secuela/precuela), seguidas como un grafo; también cuentan si el eslabón del medio no está en la
   biblioteca (A y C que son secuela de B, aunque B no esté, quedan juntas). **No** forman saga `char`,
   `alt`, `set`, `fan`, `side`, `par`, `orig` ni `ser` salvo que el usuario diga otra cosa (ver preguntas).
   Las no oficiales no cuentan.
2. **Orden dentro de la saga:** precuela antes que secuela (orden topológico de la cadena); si hay ramas
   o empate, por fecha de salida y luego por título.
3. **Orden entre sagas y novelas sueltas:** alfabético por el título de la **primera** novela de cada
   saga. Una novela suelta cuenta como una saga de una sola.
4. Se aplica a «Título» (que quizá pase a llamarse «Nombre»). Los demás órdenes no cambian. Ver preguntas
   sobre si es siempre o con un interruptor.
5. **Datos:** migración nueva (la siguiente libre; hoy sería la `009`; si se hace antes que el punto 6,
   la cola de VNDB pasa a la `010`) con `vn_relation(vn_id, related_id, relation, official)` y
   `ON DELETE CASCADE` desde `vn`. Se rellena al añadir una VN y en «Actualizar desde VNDB» pidiendo
   `relations.*` junto a lo demás. Las que ya están en la biblioteca se rellenan una vez, en segundo
   plano al arrancar, con pocas peticiones (`/vn` admite filtro por varios `id` y hasta 100 resultados por
   página: unas 2 peticiones para 200 novelas, con el `RateLimiter` compartido).
6. **Lógica pura y con tests** en una clase sin interfaz (por ejemplo `service/SagaOrder`): recibe las
   novelas de la biblioteca y las relaciones, y devuelve el orden.

Casos límite que hay que cubrir: ciclos (datos raros de VNDB: no puede colgarse ni repetir novelas),
una saga con una novela que falta, dos novelas con la misma precuela, relaciones a novelas que ya no
existen, novelas sin relaciones guardadas todavía (se ordenan como sueltas, sin fallar) y orden estable
cuando coinciden los títulos.

### B. Nombres japoneses o localizados
Propuesta:
1. **Ajuste «Nombres de las novelas»** (en Ajustes → Apariencia, con un `Segmented` como el del tema):
   - «Romanizado» (como ahora, por defecto),
   - «Original» (japonés u otro idioma original; si no hay, el romanizado),
   - «Localizado» (el título oficial en el idioma elegido; si no hay, el romanizado).
2. **Idioma para «Localizado»:** hay que elegirlo, porque la app está en español y VNDB casi nunca trae
   título oficial en español; lo normal es el inglés. Propuesta: lista corta (inglés, español, el resto
   de los que aparezcan) o, más simple, «inglés, y español si lo hay».
3. **Datos:** migración con `vn_title(vn_id, lang, title, latin, official, main)` y `titles.*` en las
   mismas peticiones que las relaciones (mismo relleno único en segundo plano para lo ya guardado).
4. **Dónde se aplica:** portadas de la biblioteca, «Continuar», resultados de la búsqueda, ficha y menús.
   Una función única (por ejemplo `VnTitles.display(vn, preference)`) para que no se repita la lógica.
   El título secundario (hoy el original) pasa a ser el otro: con «Original», el secundario es el
   romanizado.
5. **Interacción con el orden:** «Título» ordena por el nombre que se está viendo (con «Original», por
   el japonés: kana y kanji en orden de código, que no es el orden de lectura; ver preguntas).
6. El buscador de la biblioteca (`LibraryQuery`) debe encontrar la novela por cualquiera de sus nombres,
   se vea el que se vea.
7. Con la traducción al inglés (punto 4), los textos nuevos entran en las plantillas desde el principio.

### Tests
- Orden de sagas: el ejemplo de Kara no Shoujo (1, 2 y «The Last Episode» juntas y en orden aunque
  alfabéticamente la tercera iría antes que la segunda), con una novela suelta antes y otra después, y los
  casos límite de arriba.
- Qué relaciones cuentan (oficial/no oficial, `char`, `fan`...).
- `VnTitles.display`: cada preferencia, con y sin título original o localizado, y el idioma elegido.
- La migración (tablas nuevas, `ON DELETE CASCADE`) y el relleno único para lo que ya hay.
- El buscador encuentra por todos los nombres; el orden «Título» sigue el nombre mostrado.
- Si los ajustes nuevos son de este ordenador, `PendingOperations.keepLocalSettings`; si viajan con el
  perfil, que se exporten e importen.

### Comprobación
Biblioteca de prueba en Xvfb con la saga de Kara no Shoujo (v810, v5922, v17012), Cartagra (v515) y
varias novelas sueltas (copiando filas, sin gastar peticiones): el orden, y cambiar entre los tres modos
de nombre mirando que no se corta ningún título largo (los japoneses y los ingleses pesan distinto).

### Preguntas para el usuario
- **Qué relaciones forman una saga.** Propuesta: solo secuela/precuela oficiales. ¿Entran también las
  «misma serie» (`ser`), los fandiscs, las historias paralelas o las del mismo universo? Con Cartagra →
  Kara no Shoujo, ¿quieres que vayan en la misma saga (la propuesta, porque VNDB las enlaza como
  secuela) o separadas?
- **¿Siempre o con interruptor?** ¿«Título» agrupa sagas siempre, o prefieres un orden aparte («Título
  (por sagas)») o un interruptor «Agrupar sagas» junto a «Ordenar por»?
- **¿Se ve que son una saga?** Solo el orden (propuesta) o además algo en la interfaz: una pestaña
  «Sagas», un título de grupo en la cuadrícula, un chip en la ficha («Saga: Kara no Shoujo, 2 de 3»).
- **Nombres localizados:** ¿en qué idioma (inglés, español si lo hay)? ¿Y «Original» solo japonés o el
  idioma original de cada novela?
- **Nombre mostrado y orden:** ¿«Título» ordena por el nombre que se ve (propuesta) o siempre por el
  romanizado, que es el que ordena bien? Con japonés, ¿está bien el orden por código de carácter?
- **El nombre secundario:** hoy sale el original debajo del título en algunos sitios. ¿Se queda como
  «el otro nombre» o se quita?
- ¿El ajuste es de este ordenador o viaja con el perfil? (Propuesta: viaja con el perfil, como «Ordenar
  por»; es preferencia del usuario, no de la pantalla.)
- El relleno de lo que ya está en la biblioteca gasta unas pocas peticiones a VNDB al arrancar la primera
  vez tras actualizar. ¿Te parece bien que sea automático?
