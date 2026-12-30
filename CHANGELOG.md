# Cambios

Todos los cambios importantes de VN Launcher. El formato sigue
[Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/) y las versiones, [SemVer](https://semver.org/lang/es/).

## [1.2.2] - 2026-12-30

### Arreglos

- Scroll suavizado y todos los menus se desplazan con más fluidez.
- La descarga de actualizaciones ya no se corta a los 30 segundos en conexiones más lentas.
- El tiempo que el PC pasa suspendido ya no cuenta como tiempo de juego.
- Un perfil importado ya no puede hacer que se borren o sobreescriban archivos fuera de las carpetas de imágenes.

## [1.2.1] - 2026-12-28

### Arreglos
- **Desinstalar ya no borra tus archivos.** Si al instalar elegías una carpeta con otras cosas, desinstalar o
  actualizar VN Launcher la borraba entera. Ahora solo se borra lo que puso el instalador, y actualizar desde una
  versión anterior tampoco toca lo demás.
- La aplicación se instala siempre en `%LOCALAPPDATA%\VN Launcher`; ya no se elige la carpeta. Si la tenías en otra,
  al actualizar se quedan allí `VN Launcher.exe`, `app` y `runtime`: ya no se usan y puedes borrarlos a mano.

## [1.2.0] - 2026-12-22

### Novedades
- **Escanear una carpeta de juegos:** «Añadir VN → Escanear una carpeta…» busca los juegos instalados (cada carpeta
  con un `.exe`, hasta tres niveles), propone qué novela de VNDB es cada uno y te deja revisar la lista antes de
  añadirlos a la biblioteca con su ejecutable. Las carpetas se recuerdan en Ajustes para volver a escanearlas.

## [1.1.0] - 2026-12-22

### Novedades
- **VN Launcher en inglés:** toda la aplicación está traducida. En Ajustes → Apariencia → Idioma eliges entre
  español e inglés (la primera vez usa el idioma de tu sistema) y la aplicación se reinicia para cambiarlo. Los datos
  que vienen de VNDB (descripciones, etiquetas, personajes) no se traducen.
- **Orden por sagas:** «Ordenar por → Título» ya no es solo alfabético: las novelas que son secuela o precuela
  oficial una de otra salen juntas y en orden de lectura (por ejemplo, «Kara no Shoujo», «The Second Episode» y
  «The Last Episode»). Al actualizar, VN Launcher pide a VNDB los datos que faltan de tu biblioteca, en segundo plano.
- **Nombres de las novelas:** en Ajustes → Apariencia puedes elegir ver el nombre romanizado (como hasta ahora),
  el original (en japonés, por ejemplo) o el título oficial en inglés. Si una novela no lo tiene, se ve el
  romanizado. El buscador de la biblioteca también encuentra por el título en inglés.
- **Tamaño de las portadas:** un deslizador junto a «Ordenar por» (de 120 a 260 px) y Ctrl + rueda del ratón
  cambian el tamaño de la biblioteca al momento; Ctrl + 0 vuelve al de siempre. Se recuerda en cada ordenador.
- **Descargar e instalar desde la app:** cuando hay una versión nueva, Ajustes → Acerca de la descarga con
  su barra de progreso, comprueba que está intacta (SHA-256) y, tras confirmarlo, abre el instalador y cierra
  VN Launcher. Se puede cancelar, y si la descarga no coincide con su huella se borra sin instalar nada.

## [1.0.1] - 2026-12-21

### Cambios
- Los iconos «+», «✕», «✓», «‹», «▶» y las flechas de «Subir» y «Bajar» ya no son letras, sino dibujos
  vectoriales: quedan centrados y se ven nítidos a cualquier tamaño y en los dos temas.
- El instalador de Windows ya no se hace a mano: GitHub lo construye al crear una etiqueta de versión y
  publica junto a él su huella SHA-256, para poder comprobar que la descarga está intacta.

## [1.0.0] - 2026-11-22

Primera versión estable.

### Novedades
- **Vista previa de la ficha:** «Ver ficha» (o doble clic) en Buscar abre la ficha de un resultado que aún
  no está en la biblioteca, con su duración, valoración e idiomas. «Añadir a la biblioteca» la convierte en
  la ficha normal sin salir de la pantalla, y «‹ Buscar» vuelve a la búsqueda tal como estaba.
- **Buscador en la biblioteca** (título, título original y desarrollador; sin distinguir mayúsculas, tildes
  ni ancho completo; Ctrl+F y Esc) y botón del ojo para ver las imágenes sensibles durante la sesión.
- **«Ordenar por» recordado**, también al exportar e importar el perfil.
- **Estado manual** (Jugando, Pendiente, Completada, En pausa, Abandonada) y **estanterías** propias con
  color, para organizar la biblioteca.
- **Menú de clic derecho** en las portadas: Jugar, abrir el programa de configuración, abrir la carpeta,
  estantería, estado y quitar.
- **Ejecutables perdidos:** la portada lo indica, la ficha avisa y deja buscar el `.exe` de nuevo.
- **Copias de seguridad automáticas** (antes de actualizar, semanales y antes de restaurar o importar; se
  guardan las 5 últimas) y **restaurar una copia** reiniciando la aplicación.
- **Exportar e importar el perfil** en un único `.zip` (biblioteca, rutas, tiempo de juego, estanterías,
  ajustes y portadas propias).
- **Registro de errores** y diálogo «Algo ha fallado» con los detalles técnicos para adjuntar al informar.
- **Aviso de actualizaciones** en Ajustes → Acerca de (con un punto junto a «Ajustes» cuando hay una versión
  nueva), que se puede desactivar.
- Una sola ventana de VN Launcher a la vez.
- Los diálogos y el visor de capturas se cierran también con un clic fuera.

### Cambios
- Quitar una novela de la biblioteca borra también su portada propia.
- Las novelas que solo se miraron en la búsqueda se limpian de la caché a los 30 días.
- «Abrir carpeta» abre el Explorador de archivos (antes abría el navegador en Windows).

### Desde la 0.1.0
La 0.1.0 ya incluía la búsqueda en VNDB, la biblioteca, los personajes, las rutas, el lanzamiento (con Locale
Emulator opcional), el tiempo de juego, los temas claro y oscuro y el instalador para Windows. La
instalación de la 1.0.0 sustituye a la de la 0.1.0 y conserva tus datos.

[1.2.2]: https://github.com/JulioInAction/vn-launcher/releases/tag/v1.2.2
[1.2.1]: https://github.com/JulioInAction/vn-launcher/releases/tag/v1.2.1
[1.2.0]: https://github.com/JulioInAction/vn-launcher/releases/tag/v1.2.0
[1.1.0]: https://github.com/JulioInAction/vn-launcher/releases/tag/v1.1.0
[1.0.1]: https://github.com/JulioInAction/vn-launcher/releases/tag/v1.0.1
[1.0.0]: https://github.com/JulioInAction/vn-launcher/releases/tag/v1.0.0
