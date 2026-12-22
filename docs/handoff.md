# Traspaso: VN Launcher después de la 1.0

Estado a 22/12/2026. **La 1.1.0 está publicada** (etiqueta `v1.1.0`, con `VN-Launcher-1.1.0.exe`) y la **1.2.0 está preparada** (versión y
`CHANGELOG` listos; falta etiquetar `v1.2.0`). Lo que se añada después va en `## [Sin publicar]` del `CHANGELOG.md`. `main` compila y pasa sus 383 tests.

Este documento es para empezar una conversación nueva sin contexto. Léelo entero antes de tocar nada.
El trabajo pendiente, con el detalle de cada tarea, está en [`roadmap.md`](roadmap.md). Para arrancar
basta con decir: «Lee `docs/handoff.md` y haz el punto N de `docs/roadmap.md`».

Más documentación:
- [`README.md`](../README.md): qué es la app, instalación y compilación.
- [`development.md`](development.md): cómo funciona por dentro (tiempo de juego, búsqueda, ficha, copias, perfiles).
- [`design.md`](design.md): guía visual (colores, tipografía, medidas, componentes). Maquetas en `docs/design/mockups/`.
- [`CHANGELOG.md`](../CHANGELOG.md): cambios de cada versión.

## 1. Cómo trabajar con el usuario

- **Idioma:** se habla en español. Los textos de la app están en español y en inglés (ver `Messages`), los comentarios
  y la documentación, en español. Los mensajes de commit, en inglés (ver «Commits»).
- **Si hay dudas, preguntar antes de tocar nada.** El usuario lo pide expresamente. Antes de
  preguntar, investigar (leer el código, reproducir el problema): a veces la duda se resuelve sola o
  el usuario solo quiere saber si funciona.
- **Sin diseño para algo nuevo:** proponer opciones concretas y preguntar. El usuario a veces responde
  con una especificación detallada; seguirla al pie de la letra.
- **Probar de verdad:** además de los tests, arrancar la app en Xvfb, manejarla y mirar capturas
  (sección 2). Contar qué se probó y qué no.
- **Windows:** el entorno de trabajo es Linux. Lo que dependa de Windows (instalador, reinicio,
  `explorer.exe`, aspecto real de las ventanas transparentes) lo prueba el usuario; dejarlo apuntado.
- **Al terminar una tarea:** actualizar este documento y `roadmap.md` (marcar lo hecho y anotar las
  decisiones nuevas), y añadir la línea correspondiente a `CHANGELOG.md` bajo `## [Sin publicar]`.

### Ramas, commits y pull requests

- Se trabaja en la rama de desarrollo que indique la sesión (`claude/...`). Si su pull request ya se
  fusionó, la rama se reinicia desde `main`.
- Un commit por tarea, con push. Pull request solo si el usuario lo pide.
- Conventional Commits, en inglés: `tipo: descripción`, con el tipo en minúscula (`feat`, `fix`,
  `docs`, `refactor`, `test`, `chore`), la descripción en minúscula, en imperativo, sin punto final y
  con 72 caracteres como máximo en la primera línea. Si hace falta explicar algo más, va en el cuerpo,
  separado por una línea en blanco.
- Los commits anteriores no se reescriben.
- Terminan con las líneas `Co-Authored-By` y `Claude-Session` que indique la sesión. Sin
  identificadores de modelo en el asunto ni en el cuerpo; las dos líneas de atribución sí llevan el
  nombre del modelo y se dejan como están.

## 2. Entorno de pruebas (Linux en la nube)

El `pom.xml` pide Java 26; el entorno tiene JDK 25 y 21. Maven necesita red (en modo offline faltan plugins).

```bash
# Tests (unos 2 minutos)
JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 mvn -q -B test -Dmaven.compiler.release=25

# Solo compilar
JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 mvn -q -B compile -Dmaven.compiler.release=25

# Recuento de tests tras ejecutarlos
grep -h "tests=" target/surefire-reports/*.xml | sed -E 's/.*tests="([0-9]+)".*/\1/' | paste -sd+ | bc
```

### Probar la interfaz

1. Pantalla virtual: `Xvfb :99 -screen 0 1920x1080x24 &`
2. Arrancar la app con una carpeta de datos propia (nunca la del usuario) y dibujo por software:

   ```bash
   export DISPLAY=:99 JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64
   export JAVA_TOOL_OPTIONS="$JAVA_TOOL_OPTIONS -Dvnlauncher.home=<scratchpad>/home -Dprism.order=sw"
   nohup mvn -q -B javafx:run -Dmaven.compiler.release=25 > <scratchpad>/app.log 2>&1 &
   ```

   Tarda unos 35-40 s en abrir. La API de VNDB real responde desde el entorno.
3. Manejarla con [`tools/ui-driver/Drive.java`](../tools/ui-driver/Drive.java) (clics, teclas,
   capturas). Necesita el JDK 21, porque el 25 del entorno no trae AWT para X11:

   ```bash
   DISPLAY=:99 /usr/lib/jvm/java-21-openjdk-amd64/bin/java tools/ui-driver/Drive.java \
       click:180:214 wait:1000 click:700:212 type:fate key:ENTER wait:7000 shot:<scratchpad>/s.png
   ```

   Coordenadas con la ventana por defecto (1920×1080): barra lateral «Biblioteca» (180, 168),
   «Buscar» (180, 214), «Ajustes» (180, 260); campo de Buscar (700, 212); primer resultado (700, 372);
   pie del panel de Buscar: «Añadir a la biblioteca» (1428, 945), «Ver ficha» (1677, 945). Si no
   cuadran, hacer una captura y medir.
   Además de clics y teclas, `ctrl:0` (Ctrl + tecla), `wheel:N` y `ctrlwheel:N` (rueda del ratón, sola o con
   Ctrl; N positivo = hacia abajo) sobre donde esté el puntero.
4. Mirar las capturas con la herramienta de leer archivos (recortarlas con PIL si hace falta).
5. Al terminar, parar lo que se arrancó: `pkill -f javafx:run; pkill -f com.vnlauncher; pkill Xvfb`.

Limitaciones conocidas de Xvfb (no son fallos): las ventanas transparentes (diálogos) salen con
fondo blanco o esquinas negras, porque no hay compositor. En Windows se ven bien (comprobado).

### Opciones `-D` útiles

| Opción | Para qué |
|---|---|
| `-Dvnlauncher.home=<carpeta>` | Carpeta de datos (por defecto `%LOCALAPPDATA%\VNLauncher` o `~/.vnlauncher`) |
| `-Dvnlauncher.vndb.maxRequests=3` | Bajar el límite de VNDB para ver el aviso de límite |
| `-Dvnlauncher.updates.url=http://127.0.0.1:8765/latest` | Apuntar la comprobación de versiones (y las descargas de instaladores) a un servidor local. Sirve `tools/fake-release-server/server.py`: anuncia la 9.9.9 con un instalador de mentira (`BAD=1` para una huella incorrecta) |
| `-Dvnlauncher.debug.fallo=arranque\|fx\|tarea\|hilo` | Provocar un error para ver el diálogo «Algo ha fallado» |
| `-Dvnlauncher.log.level=FINE` | Más detalle en el registro |

### Publicar una versión

1. Subir `<version>` en el `pom.xml` (solo números: `1.0.1`, `1.1.0`). Windows solo sustituye una
   instalación por otra de versión mayor.
2. En `CHANGELOG.md`, pasar `## [Sin publicar]` a `## [x.y.z] - fecha` y añadir el enlace del final.
3. Fusionar en `main` y crear la etiqueta `vx.y.z` **desde la terminal** (`git tag vx.y.z && git push origin
   vx.y.z`), nunca creando la release a mano en la web: la Action fallaría con «Ya existe una release». La GitHub Action
   (`.github/workflows/release.yml`) pasa los tests, construye el instalador y deja una release **en
   borrador** con `VN-Launcher-x.y.z.exe`, `VN-Launcher-x.y.z.exe.sha256` y, de notas, la sección
   `## [x.y.z]` del `CHANGELOG.md`. El usuario la revisa en GitHub y la publica: hasta entonces la
   app no avisa a nadie (`/releases/latest` no devuelve borradores). Si la versión de la etiqueta no
   coincide con la del `pom.xml`, o el `CHANGELOG.md` no tiene esa sección, la Action falla con un mensaje.
   - Para probar sin publicar nada: en GitHub, Actions → Release → «Run workflow». No crea release;
     deja el instalador como artefacto de la ejecución.
   - Estado de una ejecución desde aquí: `gh api repos/JulioInAction/vn-launcher/actions/runs`.
   - Si algo sale mal antes de publicar: borrar el borrador y la etiqueta, corregir y etiquetar de nuevo.
   - Sin la Action (plan B): `mvn clean package -P instalador` en Windows deja
     `target/instalador/VN Launcher-x.y.z.exe`; se sube renombrado a `VN-Launcher-x.y.z.exe`, con su
     `.sha256` en el formato de `sha256sum`.
4. Probar el instalador encima de la versión anterior: debe sustituirla y conservar los datos.

## 3. Mapa del código

Java 26 + JavaFX 26, módulo `com.vnlauncher`, SQLite (`sqlite-jdbc`), Jackson, Maven. Instalador con
`jlink` + `jpackage` + WiX 3 (perfil `instalador` del `pom.xml`, opciones en
`src/packaging/windows/installer.txt`).

`src/main/java/com/vnlauncher/`:
- **app/** arranque y servicios compartidos: `Main` (orden de arranque), `AppContext` (crea y conecta
  todo; inyección manual), `SingleInstance`, `Relauncher`, `LogSetup`, `SystemInfo`, `AppInfo`
  (versión), `ExternalOpener` (navegador o explorador de archivos).
- **api/** cliente de VNDB (`VndbClient`, `RateLimiter`: 190 de 200 peticiones cada 5 min) y DTOs.
- **db/** `Database` (migraciones en la lista `MIGRATIONS`, copias con `VACUUM INTO`) y `repo/*`.
- **service/** lógica sin interfaz y con tests: `LibraryService`, `LibraryQuery` (filtros),
  `LibrarySort`, `CatalogService` (búsqueda), `VnDetailsService`, `CharacterService`, `RouteService`,
  `LaunchService`, `PlaytimeTracker`, `CoverService`, `ScreenshotService`, `ImageCacheService`,
  `SettingsService`, `ContentFilter`, `ShelfService`, `BackupService`, `RestoreService`,
  `ProfileService`, `PendingOperations`, `PreviewService`, `CacheCleanupService`, `UpdateService`.
- **model/** records y enums (`VisualNovel`, `LibraryEntry`, `LibraryItem`, `PlayStatus`, `Shelf`...).
- **ui/** controladores y componentes JavaFX. Pantallas: `MainController` (implementa `Navigator`),
  `SidebarController`, `LibraryController`, `SearchController`, `VnDetailController` (con
  `DetailLayout`), `SettingsController`. Componentes: `ModalDialog` (base de todos los diálogos),
  `Notice`, `EmptyState`, `CoverView`, `ScreenshotGallery`/`ScreenshotViewer`, `TagChips`,
  `StatusPicker`, `ShelfChips`, `Icons` (iconos SVG), `RichText`, `Switch`, `Segmented`,
  `BackgroundTasks` (trabajo en segundo plano), `ErrorReporter`.
- **util/** `AppPaths`, `Formats` (fechas y tamaños), `VnFacts`, `RelativeTime`, `PlayTime`,
  `ErrorDetails`, `DisplayPaths`, `VndbMarkup`.

Recursos: `src/main/resources/com/vnlauncher/ui/` (`styles.css` y un `.fxml` por pantalla),
`.../db/migration/001`–`009` y `src/main/resources/fonts/`.

Tablas: `vn`, `developer`, `vn_developer`, `vn_relation`, `character`, `vn_character`, `vn_tag`, `vn_screenshot`
(caché de VNDB); `library_entry`, `route`, `play_session`, `shelf`, `shelf_entry`, `setting` (del
usuario). Claves de `setting`: `theme`, `content.blur`, `content.show_spoilers`,
`locale_emulator.path`, `window`, `backup.weekly`, `library.sort`, `library.cover_size`, `library.scan_folders`, `display.names`, `language`, `updates.on_start`,
`updates.notified`.

Datos en disco (`AppPaths`): `library.db`, `images/` (caché), `covers/` (portadas propias),
`backups/`, `logs/`, `vn-launcher.lock`, y `pendiente/` + `operacion-pendiente.properties` mientras
hay una restauración o importación pendiente.

## 4. Decisiones cerradas (no romper)

**Datos**
- Las migraciones publicadas no se tocan: solo se añaden. Antes de migrar se hace la copia «Antes de actualizar».
- Copias con `VACUUM INTO`, escritas en `.part` y renombradas con `ATOMIC_MOVE`. El nombre lo dice todo; se guardan 5.
- Restaurar e importar **nunca en caliente**: se prepara en `pendiente/` + `operacion-pendiente.properties`, se
  reinicia (`--esperar-pid`) y `PendingOperations.applyPending` cambia la base **antes** de abrirla.
  Un solo intento, con vuelta atrás, y el `-wal` viejo se aparta.
- La copia elegida se aparta **antes** de hacer la copia «Antes de restaurar» (la retención podría borrarla).
- El bloqueo de instancia única se coge antes de preparar el registro.
- Ajustes de este ordenador al restaurar/importar: la ventana, siempre la local; LEProc.exe del perfil
  solo si existe aquí; el resto viene del perfil.
- Un zip importado no es de fiar: solo nombres conocidos y nada fuera de `pendiente/`; como mucho
  2 GB, contando los bytes reales; `integrity_check` + `foreign_key_check`; esquema y formato no más
  nuevos que la app; los campos desconocidos del manifest se ignoran.
- La portada propia solo se borra si está de verdad dentro de `covers/` (`CoverService.customCoverFile`).
- Ruta vacía ≠ ejecutable perdido. Las comprobaciones de disco van fuera del hilo de la interfaz.
- La caché de VNDB (`vn` y lo que cuelga de ella) solo guarda lo visto: «Ver ficha» y «Añadir». Las
  VNs fuera de la biblioteca se borran a los 30 días sin verse (`vn.last_viewed_at`,
  `CacheCleanupService`, al arrancar). Nunca se borra un personaje con ruta. Quitar una VN de la
  biblioteca cuenta como «verla».

**Estados, estanterías y filtros**
- Estados: los automáticos son Jugando, Pendiente y Completada. En pausa y Abandonada son solo manuales.
- Lo fijado a mano manda hasta elegir «Automático».
- Listas de VNDB (para la futura sincronización): Playing 1, Finished 2, Stalled 3, Dropped 4; Pendiente, ninguna.
- Estanterías: el color se guarda como una de 8 claves (`rosa`…) y se pinta con `-vn-shelf-*`;
  nombre de 1 a 40 caracteres, único sin distinguir mayúsculas ni tildes.
- Filtros (`LibraryQuery`, sin interfaz): estado **o** estantería; la etiqueta y el texto se combinan
  con cualquiera. «Biblioteca» y pulsar una etiqueta vacían el texto; un estado o una estantería lo conservan.
- Buscador de la biblioteca: título, título original y desarrollador; sin mayúsculas, tildes ni ancho
  completo (`LibraryQuery.normalize`); el dakuten japonés sí cuenta. Ctrl+F lo enfoca, Esc lo vacía.
- «Ordenar por» se guarda (`library.sort`) y viaja con el perfil; si no se reconoce, «Último jugado».
- **Idiomas (español / inglés):** ningún texto de pantalla va escrito en el código ni en los `.fxml`: siempre
  `Messages.text("clave")` / `Messages.format(...)` (o `%clave` en un `.fxml`), con la clave en **los dos**
  `messages_es.properties` y `messages_en.properties` (un test comprueba que son las mismas, que las plantillas se
  pueden formatear y que no quedan literales en español en `ui/` ni `model/`). Plantillas completas, nunca frases partidas.
  En un `MessageFormat` los apóstrofos del inglés se doblan (`''`). El idioma se fija al arrancar (cambiarlo reinicia),
  es de este ordenador (`language`) y el registro (`LOG`) y los «Detalles técnicos» se quedan en español. Un
  `Main` sin constantes de texto: es lo único que se carga antes de elegir idioma.
- Orden por «Título» = orden por sagas (`SagaOrder`): solo secuelas/precuelas **oficiales** (`vn_relation`); las
  demás relaciones, y todas las no oficiales, no cuentan. Siempre por el título **romanizado**, aunque se vea otro
  nombre. Los datos (`vn.title_en`, `vn_relation`) se piden con `VN_FIELDS` y se rellenan en segundo plano para lo
  anterior a la 1.1 (`LinksBackfillService`). Guardar una VN con `linksFetched = false` no pisa lo guardado.
- Nombres de las novelas (`display.names`: romanizado, original, localizado = título oficial en inglés), viaja con
  el perfil. Siempre con `ctx.names().title(vn)` / `subtitle(vn)` al dibujar un nombre, nunca `vn.title()` directo.
- Escanear carpetas: nada entra en la biblioteca sin que el usuario lo vea en la lista (`ScanFoldersDialog`). Cada juego
  cuesta una petición a VNDB. Las carpetas escaneadas (`library.scan_folders`) son rutas de este ordenador: no viajan con
  el perfil. Una novela que ya tiene ejecutable no se toca.
- Tamaño de las portadas (`library.cover_size`, 120–260, por defecto 176): **de este ordenador**, no viaja con
  el perfil (`PendingOperations.keepLocalSettings`). Cada portada se carga una vez a 260 px y se reduce
  (`CoverView.bindSize`). En el CSS del `Slider`, el radio de `.track` no puede ser 999 (ver `roadmap.md`).
- Sin ejecutable, el botón principal es «Elegir ejecutable».

**Ficha y búsqueda**
- `VnDetailController` tiene dos modos (`DetailLayout.Mode`): `PREVIEW` (resultado de Buscar que no
  está en la biblioteca) y `LIBRARY`. Qué se ve en cada uno lo decide `DetailLayout`, con tests.
  «Añadir a la biblioteca» pasa la misma ficha a `LIBRARY` sin cambiar de pantalla; quitarla desde
  una ficha que empezó como vista previa la devuelve a `PREVIEW`.
- La vista previa no tiene estado, estanterías, engranaje, rutas, «Cambiar portada» ni «Actualizar
  desde VNDB»; el «⋯» solo tiene «Ver en VNDB». Lleva tarjetas de Duración, Valoración e Idiomas
  (solo las que tienen dato) en el sitio de la línea de datos.
- La búsqueda se descarta al cambiar de pestaña, pero no al abrir una ficha desde ella: «‹ Buscar»
  vuelve a ella intacta y `SearchController.libraryChanged()` refresca «✓ En tu biblioteca».
- Las tarjetas de resultado no tienen botón «Añadir»: se añade desde el panel de la derecha.
- Etiquetas y capturas de la búsqueda se guardan enteras desde memoria (`CatalogService.cachedDetails`)
  al «Ver ficha» o al añadir (`PreviewService.remember`), sin otra petición a VNDB.

**Contenido sensible**
- Lo decide el ajuste «Difuminar imágenes» (`ContentFilter`); el ojo de la biblioteca solo destapa,
  durante la sesión, lo que el ajuste difumina. Con «No difuminar» no hay nada que destapar.

**Interfaz y código**
- Colores solo con tokens `-vn-*` definidos en `.root` y `.root.tema-claro`. Iconos dibujados con
  `SVGPath` (`Icons`), nunca caracteres de texto (los botones con icono y texto se crean con
  `new Button(texto, Icons.xxx())`). Los iconos de trazo siguen el color de su botón con `-vn-icon`
  (ver `design.md`): al ponerle color de texto a un botón o etiqueta nuevos, ponerle también
  `-vn-icon`. Excepción: el fondo al 1 % de `ModalDialog` (no es un color, es «sin fondo» que recoge clics).
- Diálogos (`ModalDialog`): se cierran con Esc, la ✕ o un clic fuera de la tarjeta (pulsar y soltar
  fuera). Su ventana cubre la de la app. El visor de capturas también se cierra con un clic fuera de la
  imagen, los botones y las miniaturas.
- Carpetas y enlaces externos, siempre con `ExternalOpener` (en Windows, `showDocument` abre las
  carpetas en el navegador).
- «Descargar e instalar» (`UpdateInstaller`): **nunca se ejecuta un archivo sin comprobar**. Se baja primero
  la huella (`.sha256`), después el instalador a `.part` calculando el SHA-256 al vuelo; hash, tamaño o
  huella que no valen, o cancelar → se borra todo. Solo se aceptan archivos `VN-Launcher-<versión>.exe`
  (y `.exe.sha256`) de las releases del repositorio. Solo en Windows. Sin «Ver novedades» al lado cuando
  hay instalador; el asistente se abre normal (no silencioso). Si se sale de Ajustes, la descarga se cancela.
- Actualizaciones (`UpdateService`): última release de GitHub, comparación numérica por partes
  (1.0.10 > 1.0.9), ignora la «v» y los sufijos; sin red o error → «No se ha podido comprobar», sin
  color de error; un 404 cuenta como «al día»; solo se abre un enlace de nuestro repositorio. El punto
  junto a «Ajustes» sale si hay versión nueva no avisada (`updates.notified`) y se va al entrar en Ajustes.
- i18n: frases completas con `String.format`/`MessageFormat` (plurales con `choice`), sin concatenar
  trozos. Las negritas, con plantillas `<b>…</b>` (`RichText`).
- Fechas `dd/MM/yyyy, HH:mm` (`Formats`), sin `jdk.localedata` (el instalador no lo lleva).
- Errores: los inesperados, con `ErrorReporter`; los esperados (sin red, VNDB, al lanzar), con aviso
  en pantalla; `BackgroundTasks.runAndHandle` cuando quien llama informa, para no registrar dos veces;
  los diálogos se abren con `Platform.runLater`.
- Nada lento en el hilo de la interfaz: red, disco y base de datos van con `BackgroundTasks`.

## 5. Historia

| Versión / fase | Qué |
|---|---|
| 0.1.0 | Búsqueda en VNDB, biblioteca, personajes, rutas, lanzamiento (con Locale Emulator), tiempo de juego, temas, instalador |
| 1.0 · fases 1-4 | Registro de errores, copias automáticas, restaurar una copia reiniciando, exportar/importar perfil, instancia única |
| 1.0 · fases 5-9 | Estado manual (migración 006), estanterías (007), ejecutables perdidos, borrar la portada propia al quitar, menú de clic derecho |
| 1.0 · fases 10-12 | Vista previa de la ficha (008), buscador de la biblioteca, botón del ojo, orden recordado, aviso de actualizaciones |
| 1.0 · fase 13 | Versión 1.0.0, licencia MIT, `CHANGELOG.md`, pantalla de licencia en el instalador; publicada el 22/11/2026 |
| Después | Renombrado de archivos y carpetas a minúsculas, sin tildes y en inglés (`docs/design`, `installer.txt`...) |
| 1.0.1 | Roadmap puntos 0 y 1: iconos vectoriales y GitHub Action de la release. Publicada el 22/12/2026 |
| 1.1.0 (publicada) | Punto 2: «Descargar e instalar» desde la app (falta probarlo en Windows con una release real). Punto 3: tamaño de las portadas. Punto 8: orden por sagas y nombres. Punto 4: traducción al inglés (falta revisar el inglés) |
| 1.2.0 (preparada) | Punto 9: escanear carpetas de juegos y añadirlos a la biblioteca (falta probarlo en Windows) |
