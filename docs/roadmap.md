# Plan después de la 1.0

Estado a 22/12/2026: la 1.1.0 está publicada y la 1.2.0, preparada. Este documento recoge **todo lo pendiente**, en el orden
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
| 1.1.0 (publicada) | Descargar e instalar desde la app, tamaño de las portadas, orden por sagas y nombres japoneses o localizados, traducción al inglés | 2, 3, 8, 4 |
| 1.2.0 (preparada) | Escanear carpetas de juegos | 9 |
| 1.3.0 | Discord Rich Presence | 5 |
| 1.4.0 | Sincronizar con la lista de VNDB | 6 |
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

## ~~3. Deslizador del tamaño de las portadas (1.1)~~ — hecho (falta mirarlo en Windows)

En la fila de «Ordenar por» de la biblioteca hay una cápsula con borde: lupa «−», pista rosa con su
tirador y lupa «+». También se cambia con **Ctrl + rueda** sobre la biblioteca y **Ctrl + 0** vuelve al
tamaño por defecto. Todas las portadas, los títulos y los chips de estado siguen el tamaño en vivo.

Decisiones del usuario:
- Rango **120–260 px** de ancho (alto = ancho × 1,5), por defecto **176** (el de siempre).
- Dónde va: como en la maqueta que mandó (cápsula con las dos lupas, a la derecha de «Ordenar por»).
- El tamaño es **de este ordenador** (`library.cover_size`): `PendingOperations.keepLocalSettings` lo
  conserva al restaurar o importar, y si aquí no había, vuelve el de por defecto.
- Ctrl + 0 restablece, y Ctrl + rueda cambia el tamaño.

Cómo está hecho:
- `service/CoverSize`: límites, redondeo, saltos de 8 px y la lectura del ajuste (si falta o está fuera del
  rango, 176); `CoverSize.Wheel` acumula lo que manda la rueda (40 por muesca; un panel táctil manda muchos
  valores pequeños). Con tests.
- Cada portada se carga **una sola vez a 260 px** (× escala de pantalla) y el `ImageView` la reduce
  (`CoverView.bindSize`): cambiar el tamaño no vuelve a leer imágenes. Si con muchas novelas fuera a tirones,
  avisar al usuario antes de cambiar de enfoque.
- `ui/CoverSizeControl`: la cápsula. Las lupas son botones (un salto cada clic). El relleno rosa de la pista
  es un degradado puesto a mano, porque JavaFX no pinta esa parte.
- Se guarda 400 ms después del último movimiento. Un valor que no se entienda vuelve al de por defecto.
- Trampa: el radio de las esquinas de `.slider .track` **no puede ser 999** (como en las píldoras): `SliderSkin`
  lo usa para calcular el largo de la pista y la dibuja kilométrica. Se queda en 2.

Probado: tests de la lógica, del ajuste y de que importar un perfil no lo cambia; en Xvfb con 61 novelas, en
los dos temas: lupas, Ctrl + rueda (cada dirección), Ctrl + 0, el mínimo de 120 y que se recuerda al
reabrir. Con dibujo por software no se puede juzgar la fluidez: **queda que el usuario lo mire en
Windows con muchas novelas** (200 o más) y avise si va a tirones o se ven borrosas.

---

## ~~4. Traducción completa al inglés (1.1)~~ — hecho (falta que el usuario revise el inglés)

Toda la app está en español o en inglés, a elegir en Ajustes → Apariencia → Idioma.

Decisiones del usuario:
- **Primera vez:** el idioma del sistema (inglés si el sistema está en inglés; español en cualquier otro caso).
- **Cambiar de idioma reinicia la app** (con confirmación, y avisando si hay un juego abierto).
- El idioma es **de este ordenador** (`language`): no viaja con el perfil y `PendingOperations.keepLocalSettings`
  lo conserva al restaurar o importar.
- Fecha en inglés: `Dec 22, 2026, 6:55 PM`.
- El **registro de errores** (`logs/`) y los «Detalles técnicos» del diálogo de error **se quedan en español**
  (es para el desarrollador); sí se traducen sus títulos, botones y explicaciones.
- **README en inglés: más adelante**, como paso aparte cuando todo esté estable.

Cómo está hecho:
- `util/Messages`: `text(clave)` y `format(clave, args…)` sobre `i18n/messages_es.properties` y `messages_en.properties`
  (UTF-8, unas 665 claves). **El idioma se fija una vez al arrancar** (`Main`, con `LanguageChoice`: lee la clave
  `language` de la base antes de abrirla, o el idioma del sistema) y antes de cargar ninguna pantalla, así que las
  constantes `static final String X = Messages.text("clave")` valen. Por eso `Main` no guarda textos en constantes.
- Los textos son plantillas completas (`%s` para `String.format`, `{0}` para `MessageFormat` con `choice`); `Views.load`
  pasa el bundle al `FXMLLoader` (`%clave` en los `.fxml`). Claves por pantalla (`library.*`, `detail.*`, `settings.*`…).
- `Formats`, `RelativeTime`, `PlayTime` y `VnFacts` siguen el idioma (patrones de fecha, separador decimal y de miles,
  nombres de idiomas y plataformas en las claves `lang.*` y `platform.*`, sin `jdk.localedata`).
- Las frases que se montaban pegando trozos se reescribieron como plantillas completas (`LaunchFlow` tiene frases
  propias para el juego y para la configuración; las relaciones de la búsqueda son `relation.*`).
- Los datos de VNDB (descripciones, etiquetas, personajes) no se traducen.

Tests (`MessagesTest`, `NoHardcodedTextTest`, `LanguageChoiceTest`): los dos idiomas tienen **las mismas claves**; todas las
plantillas se pueden formatear (las de `choice`, con 0, 1 y 2); ningún apóstrofo sin doblar en un `MessageFormat`; cada
`%clave` de los `.fxml` existe; y ninguna cadena con letras españolas en `ui/` ni `model/` sin pasar por `Messages`.

Probado en Xvfb en inglés: biblioteca, búsqueda, ficha, ajustes y diálogos, y el cambio de idioma con reinicio
(vuelve en el idioma nuevo). **Falta:** que el usuario revise el inglés en `messages_en.properties` y mire en Windows
que ningún texto se corta (el inglés suele ser más corto, pero no siempre).

**Para añadir un texto nuevo:** clave en `messages_es.properties` y en `messages_en.properties`, y `Messages.text` /
`Messages.format` (o `%clave` en un `.fxml`). Para otro idioma: un `Language` nuevo y su `messages_xx.properties`.

---

## 5. Discord Rich Presence (1.3)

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

## 6. Sincronizar con la lista de VNDB (1.4)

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

## ~~8. Orden por sagas y nombres japoneses o localizados (1.1)~~ — hecho (falta mirarlo en Windows)

**Petición del usuario (22/12/2026):** que el orden por nombre de la biblioteca tenga en cuenta la saga («Kara
no Shoujo», «… - The Second Episode» y «… - The Last Episode», juntas y en ese orden) y una opción de nombres
japoneses o localizados.

### Decisiones del usuario
- **Sagas:** solo cuentan las secuelas y precuelas **oficiales** (`seq`/`preq` con `relation_official` verdadero).
  Cualquier relación no oficial no cuenta **en absoluto**; tampoco `char`, `fan`, `side`, `ser`... Siempre en
  «Título» (sin interruptor ni orden aparte) y **solo el orden**: no se ve nada nuevo en la interfaz.
- **Nombres:** ajuste «Nombres de las novelas» en Ajustes → Apariencia: *Romanizado* (como hasta ahora),
  *Original* (el idioma original de cada novela; si no tiene otro, el romanizado) y *Localizado* (el título
  oficial **en inglés**; si no tiene, el romanizado). Viaja con el perfil (`display.names`). El «otro nombre»
  que sale en pequeño debajo del título (ficha y búsqueda) es el original, o el romanizado con «Original».
- El orden «Título» **siempre usa el romanizado**, veas el nombre que veas.
- El relleno de lo que ya estaba en la biblioteca es automático al arrancar.

### Cómo está hecho
- Migración `009_vn_titles_relations.sql`: `vn.title_en` (título oficial en inglés), `vn.links_fetched_at` (NULL =
  aún no se han pedido) y la tabla `vn_relation` (**solo** las secuelas/precuelas oficiales; `ON DELETE CASCADE`).
  Como esto era la `009`, la cola de sincronización del punto 6 pasa a ser la `010`.
- `VN_FIELDS` pide también `titles.*` y `relations.*`, así que toda novela que se guarda (buscar, añadir,
  «Actualizar desde VNDB») ya trae sus datos. `VisualNovel` gana `titleEn`, `relations` y `linksFetched` (si es
  `false`, guardar la novela **no pisa** lo ya guardado). Lo que se lee de la base viene sin `relations`: las de la
  biblioteca van juntas en `LibraryService.sagaLinks()`.
- `LinksBackfillService`: al arrancar rellena, en segundo plano, las novelas guardadas con versiones anteriores
  (una petición por cada 50, con el `RateLimiter` compartido). Si VNDB ya no tiene una novela, se marca como leída
  para no pedirla siempre; si falla la red, se reintenta en el próximo arranque. Al terminar, la biblioteca se
  vuelve a ordenar sola (`MainController.libraryDataChanged`).
- `SagaOrder` (lógica pura): sagas = componentes conectados por esas relaciones, contando también el eslabón que
  no está en la biblioteca (A y C secuelas de B quedan juntas aunque B falte); dentro, precuela antes que secuela
  (orden topológico; ramas y empates por fecha y título; con un ciclo no se cuelga); entre sagas, por el título de
  su primera novela. `LibrarySort.sort(...)` lo usa solo para «Título».
- `NameDisplay` (en memoria, como `ContentFilter`, accesible con `ctx.names()`) decide el nombre y «el otro
  nombre» (`title(vn)` / `subtitle(vn)`). Se usa en la biblioteca (portadas y «Continuar»), la búsqueda, la ficha y
  el menú de la portada. El buscador de la biblioteca también encuentra por el título en inglés.

### Datos reales de VNDB (comprobados el 22/12/2026)
«Kara no Shoujo» (v810) → seq «The Second Episode» (v5922) → seq «The Last Episode» (v17012); además «Cartagra»
(v515) es su precuela oficial, así que va primera en esa saga. El título en inglés de v810 es «Kara no Shojo» y el
de v17012, «The Shell Part III: Paradiso»; muchas novelas solo tienen el japonés.

### Probado
Tests de las dos lógicas, del guardado (que no se pisa lo guardado, el relleno y el borrado en cascada), del
relleno con un servidor local, del ajuste y de la búsqueda. En Xvfb, con una base «de la 1.0.1» con las cuatro
novelas reales de la saga: la app migró a la 9, pidió los datos a VNDB (real), reordenó la biblioteca sola y los tres
modos de nombre se ven bien en la biblioteca y la ficha. Queda que el usuario lo mire en Windows con su biblioteca.

### Pendiente (no se hizo, a petición o por alcance)
- Otros sitios que aún enseñan el nombre romanizado: mensajes de error al lanzar, el diálogo de quitar, el de rutas.
- Las relaciones que no son secuela/precuela no se guardan (si algún día hacen falta, habría que volver a pedirlas).

---

## ~~9. Escanear carpetas de juegos~~ — hecho (falta mirarlo en Windows)

**Petición del usuario (22/12/2026):** poder elegir un directorio, escanear sus `.exe` para ver qué tiene instalado la
persona y añadirlo a la biblioteca.

Decisiones del usuario:
- **Lista para revisar:** nada entra en la biblioteca sin confirmarlo. Cada juego sale con la novela de VNDB que se
  propone, una casilla y «Cambiar…».
- **Cada carpeta con un `.exe`, hasta 3 niveles** (`Juegos/CLANNAD/clannad.exe` o `Juegos/Key/CLANNAD/clannad.exe`).
- **Se recuerdan las carpetas** (Ajustes → «Carpetas de juegos», con «Quitar», «Añadir carpeta…» y «Escanear de nuevo»);
  solo se escanea cuando el usuario lo pide, sin vigilar en segundo plano.
- Botón: «Añadir VN» pasa a ser un menú (Buscar en VNDB / Escanear una carpeta… / Escanear de nuevo mis carpetas) y la
  biblioteca vacía ofrece las dos cosas.

Cómo está hecho:
- `GameFolderScanner` (lógica pura): cada carpeta con un ejecutable de juego es un juego y no se mira dentro de ella. Se
  descartan instaladores, desinstaladores, configuración, redistribuibles y utilidades (`unins000`, `vcredist`, `DXSETUP`,
  `config`, `設定`, `LEProc`…). Propone el `.exe` que más se parece al nombre de la carpeta y, si ninguno, el más grande; los
  demás quedan como alternativas. No sigue enlaces simbólicos, ignora carpetas del sistema y tiene topes (20 000 carpetas,
  1 000 juegos). Los juegos cuyo ejecutable ya está en la biblioteca no se proponen.
- `GameNames`: limpia el nombre de la carpeta para buscar (`[Key] CLANNAD`, `Fate_stay_night v1.02`, `(RJ01234567)` →
  texto limpio) y puntúa el parecido (Levenshtein + contención) contra el título romanizado, el original y el inglés.
- `FolderScanService`: busca cada juego en VNDB (**una petición por juego**, con el límite compartido; con muchos tarda),
  ordena por parecido y marca la confianza (segura ≥ 0,85, probable ≥ 0,6, dudosa, sin coincidencia). Se marcan de
  entrada las seguras y probables. Una novela que ya está sin ejecutable solo recibe el de la carpeta; una que ya lo tiene
  no se toca. Si VNDB falla a medias se muestra lo conseguido y el motivo.
- Interfaz: `ScanFoldersDialog` (progreso, lista y «Añadir N novelas»), `PickNovelDialog` («Cambiar…», con las candidatas y
  un buscador), `ScanFlow` (elegir carpeta, añadir, resumen y recordar carpetas).
- La clave `library.scan_folders` es de este ordenador (rutas): `PendingOperations.keepLocalSettings` la conserva.

Tests: `GameFolderScannerTest`, `GameNamesTest`, `FolderScanServiceTest` (con un VNDB falso local) y los de ajustes. En Xvfb,
con una carpeta de juegos falsos y la API real de VNDB: encontró 7 juegos de 8 carpetas (descartó la de solo utilidades),
acertó CLANNAD, Fate/stay night, Little Busters!, Ever17 y Muv-Luv, marcó «sin coincidencia» el inventado, ofreció poner
ejecutable a Steins;Gate (que ya estaba sin él), y «Cambiar…» buscó y sustituyó la novela.

**Falta:** mirarlo en Windows con una carpeta de juegos de verdad (el selector de carpetas es el del sistema, que en Xvfb no
se pudo abrir; allí se probó con la carpeta ya guardada) y ver cuántos aciertos da con nombres reales.

**Ideas para más adelante (no hechas):** buscar por código de DLsite (`RJ…`) o de Steam cuando la carpeta lo lleva, leer el
título del `.exe` (propiedades del archivo) y mirar las instalaciones del registro de Windows.

