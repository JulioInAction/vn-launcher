## Sacar una versión

Para crear el instalador usamos `mvn clean package -P instalador`, que lo deja en `target/instalador`. Hace falta
WiX Toolset 3. Si no lo tienes, puedes sacar la versión portable:

```bash
mvn clean package -P instalador -Djpackage.options=src/packaging/windows/portable.txt
```

Para publicarla:

1. Subimos `<version>` en el `pom.xml`. Tiene que ser mayor que la anterior, si no Windows no la reemplaza.
2. Apuntamos los cambios en el `CHANGELOG.md`.
3. Subimos la etiqueta `vX.Y.Z` y GitHub deja la release en borrador con el instalador. Falta revisarla y publicarla.

Los tests se pasan solos con cada push.

## Tiempo de juego

No basta con mirar cuándo se cierra el programa que lanzamos, porque muchos juegos
abren otro proceso y se cierran. Locale Emulator hace lo mismo. Por eso miramos cada 5 segundos si hay algo abierto
desde la carpeta del juego.

Damos 30 segundos de margen al arrancar y 15 si el juego desaparece un momento. También se guarda la hora cada 30
segundos, para no perder la sesión si el launcher se cierra de golpe.

Si cierras el launcher y sigues jugando ese tiempo se pierde.

## VNDB

VNDB deja hacer 200 peticiones cada 5 minutos y la aplicación para en 190. 
Casi todo se guarda en la base de datos: los personajes, las etiquetas y las capturas de una novela solo se piden la primera vez.
Si quieres volver a pedirlos está «Actualizar desde VNDB», que no toca tus rutas ni tus horas.

Buscar gasta una petición, y seleccionar un resultado otra. Las imágenes no gastan porque vienen de otro servidor.

Las novelas que miras pero no añades se borran a los 30 días.

## Biblioteca

Los estados Jugando, Pendiente y Completada salen de las rutas y de lo que has jugado. En pausa y Abandonada hay que
ponerlos a mano, y lo que pongas a mano se queda hasta que vuelvas a «Automático».

Al ordenar por título, las sagas salen juntas. Para eso solo usamos las secuelas y precuelas que VNDB marca como
oficiales.

Al escanear una carpeta, cada subcarpeta con un `.exe` cuenta como un juego (hasta 3 niveles). Buscar cada nombre en
VNDB gasta una petición, y no se añade nada hasta que lo confirmas.

Las portadas que pones tú van en `covers/` y no en `images/`, ya que «Vaciar caché» borra lo que hay en `images/`.

## Copias y perfiles

Se hace una copia cada semana, y también antes de actualizar, restaurar o importar. Se guardan las 5 últimas.

No se puede cambiar la base de datos con la app abierta. Por eso al restaurar o importar dejamos lo nuevo en
`pendiente/`, reiniciamos y se cambia al arrancar. Si algo falla, se vuelve a la que había.

El perfil es un `.zip` con la base de datos y tus portadas. Puede venir de otra persona, así que al importarlo solo
aceptamos los archivos que esperamos, hasta 2 GB, y comprobamos la base antes de usarla. El idioma, el tamaño de la
ventana y el de las portadas no se importan, porque son de cada ordenador. Las carpetas escaneadas tampoco.

## Actualizaciones

La app mira si hay una release nueva en GitHub. Antes de abrir el instalador comprueba su SHA-256, y si no coincide lo
borra. Para probarlo sin publicar nada está `tools/fake-release-server/server.py`.

## Textos

Los textos están en `messages_es.properties` y `messages_en.properties`. Si añades uno, tiene que estar en los dos.
El idioma se elige al arrancar, por eso la app se reinicia al cambiarlo.


## Licencias

- Inter y Zen Kaku Gothic New: SIL Open Font License 1.1 (`src/main/resources/fonts/`).
- JavaFX y el Java que lleva el instalador (OpenJDK): GPL v2 con Classpath Exception.
- SQLite JDBC y Jackson: Apache 2.0.
- [Locale Emulator](https://github.com/xupefei/Locale-Emulator) (LGPL-3.0): no va incluido, la app solo lo abre.
- Los datos e imágenes de las novelas son de [VNDB](https://vndb.org).
