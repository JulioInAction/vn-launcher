## Colores

Hay tema oscuro y tema claro. Los colores son variables de `styles.css`: los del oscuro están en `.root` y los del
claro en `.root.tema-claro`. Si necesitas un color usa una variable, porque si lo escribes a mano no cambia con el tema.

Estas son las que más se usan:

| Variable | Uso | Oscuro | Claro |
|---|---|---|---|
| `-vn-bg` | Fondo | `#121318` | `#ECE6DF` |
| `-vn-side` | Barra lateral | `#16171D` | `#F2EDE7` |
| `-vn-surface` | Tarjetas | `#1F2129` | `#F6F2ED` |
| `-vn-border` | Bordes | `#2A2D37` | `#DCD3CA` |
| `-vn-text` | Texto | `#ECEDF2` | `#1D1B22` |
| `-vn-muted` | Texto apagado | `#A4A8B6` | `#5E5B68` |
| `-vn-accent` | Botón principal | `#F2A0B5` | `#F2A0B5` |
| `-vn-accent-ink` | Enlaces | `#F2A0B5` | `#B0365E` |
| `-vn-blue` | Completada | `#8CC8FF` | `#1E66AD` |
| `-vn-orange` | Jugando | `#F3B76B` | `#9A5600` |
| `-vn-grey` | Pendiente | `#B4B8C5` | `#5E5B68` |
| `-vn-danger` | Errores, eliminar y Abandonada | `#FF8F85` | `#B3261E` |

Hay dos rosas porque el del botón no se lee bien como texto en el tema claro. En pausa usa un aro sin relleno, para
poder distinguirlo sin fijarse en el color.

## Letra

Los títulos, los nombres y el menú van en Zen Kaku Gothic New, que también tiene japonés. El resto va en Inter.

Los títulos de pantalla son de 32 px (40 en la ficha), los de sección de 24, el texto de 14 y los datos de 12 o 13.

## Medidas

- Las esquinas son de 12 a 14 px en las tarjetas, de 8 a 10 en los botones, 10 en las portadas y 16 en los diálogos.
- Todo lo que se pulsa mide unos 44 px de alto, para que sea fácil acertar.
- Las pantallas dejan 32 px arriba y 40 a los lados.
- Las portadas van en 2:3.

## Barra lateral

Arriba el logo y el menú, luego los estados y las estanterías, y abajo del todo las peticiones a VNDB. La sección en la
que estás lleva un marcapáginas rosa. Lo que se ve de fondo es «ビジュアルノベル», novela visual en japonés.

## Ajustes, diálogos y estados

- Los ajustes se guardan al cambiarlos, no hay botón de guardar.
- En los diálogos el botón principal va abajo a la derecha, en rosa. El de eliminar va a la izquierda, en rojo.
- Si falla la conexión, el aviso sale en la misma pantalla: naranja si algo ha ido mal y azul si solo toca esperar.
  Los diálogos son para lo que no te deja seguir.
- Una pantalla vacía tiene que decir por qué lo está y qué puedes hacer.
- Los iconos son dibujos de la clase `Icons`, no letras, y cogen el color de su botón con `-vn-icon`.

## Logo

Está en [`design/logo`](design/logo).
