# Identidad visual

English: [../BRAND.md](../BRAND.md)

Las reglas de cómo se ve Jylos: marca, color, tipografía, iconos y forma. Se aplican a los temas
claro y oscuro que vienen con la app de escritorio, a la web y a una futura app móvil. Los temas
externos (`themes/`) son libres de hacer otra cosa.

![Banner de Jylos](../assets/banner.png)

## Idea

El logo es una **J dibujada como una constelación**: nodos con brillo unidos por aristas, el grafo
de notas convertido en letra, sobre un fondo azul noche. El producto es sereno: superficies
neutras, un único acento índigo para todo lo que se puede pulsar, y el color de la marca reservado
a los momentos de marca.

Tres reglas sostienen el resto:

1. **El índigo es el acento.** Lo usan los enlaces, la selección, los botones, el foco y los
   iconos activos. Nada más de la interfaz lleva color, salvo los colores semánticos.
2. **El oscuro es grafito:** casi neutro, con un tinte frío leve. El azul noche es de la marca
   (icono, pantalla de arranque, web).
3. **El degradado de menta a índigo es de la marca:** icono, pantalla de arranque, bienvenida,
   estados vacíos y marketing. Nunca en botones, barras, bordes ni texto de la interfaz.

## Colores de marca

| Nombre | Hex | Uso |
|--------|-----|-----|
| Noche | `#0b0c2e` | Fondo de la marca (icono, banner, arranque) |
| Noche profunda | `#050d2f` | Punto más oscuro del fondo de la marca |
| Menta | `#5eead4` | Inicio del degradado |
| Cian | `#27dffc` | Segundo color de la marca |
| Azul | `#3b82f6` | Mitad del degradado |
| Índigo | `#5563d6` | Acento del producto; caras del icono |
| Índigo luminoso | `#8a96ff` | Final del degradado: índigo que brilla sobre azul noche |

- **Degradado:** menta `#5eead4` → cian `#27dffc` → azul `#3b82f6` → índigo luminoso `#8a96ff`,
  de la curva de la J a su parte de arriba. Lo usan los nodos y aristas del icono, su borde y el
  logotipo.
- **Nada de violeta, morado ni magenta** en la marca ni en la interfaz. Las excepciones son del
  contenido: los colores de sintaxis dentro de los bloques de código y el color de cada tipo de
  llamada (callout). Los reflejos del icono tiran un poco a violeta, como un matiz del índigo;
  nada más de la marca lo hace.

## Colores del producto

Los nombres coinciden con las variables de `modern-theme.css` y `dark-theme.css` (sin `-fx-`).

- **Contraste (WCAG AA, 4.5:1):** en oscuro, todos los colores de texto lo cumplen sobre
  `base-bg`, `sidebar-bg` y `header-bg`. En claro, `text-main` y `text-muted` lo cumplen en todas
  partes; `text-faint`, `accent` y `cyan` lo cumplen sobre `base-bg` (4.9, 4.9 y 5.1), pero bajan a
  4.2–4.7 sobre `sidebar-bg` y `header-bg`: suficiente para iconos y texto grande (3:1), corto para
  texto corrido.

| Variable | Claro | Oscuro |
|----------|-------|--------|
| `base-bg` (editor, vista de lectura) | `#fafafa` | `#18191d` |
| `sidebar-bg` | `#eef0f2` | `#1d1e23` |
| `header-bg` (cabeceras, barras de herramientas, barra de estado) | `#e8eaed` | `#222329` |
| `hover-bg` | `#e2e5e9` | `#2c2e35` |
| `fn-border-color` | `#c6c9ce` | `#33353d` |
| `text-main` | `#1f2024` | `#e3e4e8` |
| `text-muted` | `#4a4d52` | `#a4a7b0` |
| `text-faint` | `#6b6e74` | `#868a94` |
| `accent` (enlaces, iconos, foco) | `#5563d6` | `#8ea0ff` |
| `accent-hover` | `#4755c2` | `#a3b3ff` |
| `accent-pressed` | `#3946ad` | `#7889f0` |
| `selected-bg` (fila seleccionada, botón principal) | `#5563d6` | `#5563d6` |
| `selected-text` | `#ffffff` | `#ffffff` |
| `accent-contrast` (texto sobre un relleno `accent`) | `#ffffff` | `#18191d` |
| `accent-soft` (anillo de foco, resaltado suave) | `rgba(85, 99, 214, 0.18)` | `rgba(142, 160, 255, 0.22)` |
| `cyan` (segundo color de la marca en el producto) | `#0e7490` | `#27dffc` |
| `success` | `#10b981` | `#34d399` |
| `warning` | `#f59e0b` | `#fbbf24` |
| `danger` | `#ef4444` | `#f87171` |

- En oscuro, el acento como texto es `#8ea0ff`: `#5563d6` sobre `#18191d` no llega a AA. Como
  relleno con texto blanco (fila seleccionada, botón principal) se queda `#5563d6`.
- Los colores semánticos del claro son para iconos, rellenos y bordes; sobre fondo claro no llegan
  a 4.5:1 como texto corrido.
- Las superficies grafito tienen un tono de 228–230° y un 9 % de saturación: tan serenas como un
  gris neutro, con el tinte frío justo para que el índigo y el cian encajen.

## Contenido Markdown

El editor y la vista de lectura usan las mismas variables que la interfaz. No llevan una paleta
propia.

| Elemento | Regla |
|----------|-------|
| Encabezados | `text-main`, peso 700. Vista de lectura: H1 2em, H2 1.5em, H3 1.25em; H1 y H2 con borde inferior en `fn-border-color`. Editor (vista previa en vivo): H1 1.35em, H2 1.22em |
| Enlace interno (`[[nota]]`) | `accent`, subrayado discontinuo; continuo al pasar el puntero |
| Enlace externo | `accent`, subrayado al pasar el puntero |
| Enlace a una nota que no existe | `danger` |
| Negrita | `text-main`, peso 700. No 600: la fuente del sistema en la vista de lectura y en el editor no tiene ese grosor y lo dibuja normal |
| Código en línea | JetBrains Mono a 0.9em, `text-main` sobre `header-bg`, radio 4 |
| Bloque de código | Fondo `header-bg`, borde `fn-border-color`, radio 6 |
| Cita | Borde izquierdo de 4 px en `accent`, fondo `sidebar-bg`, texto en `text-muted` |
| Resaltado (`==texto==`) | Claro: fondo `#fff3b0`. Oscuro: fondo `#4a3f0a`, texto `#ffe08a` |
| Tablas | Cabecera en `sidebar-bg`, bordes en `fn-border-color` |
| Imágenes | Radio 6 |

Los colores de sintaxis dentro de los bloques de código son los únicos otros colores del contenido.

## Grafo

Notas en `text-muted`, enlaces entre ellas en un `text-main` tenue, la nota bajo el puntero o
seleccionada y sus enlaces en `accent`, etiquetas en `cyan`. Los grupos de color que elija la
persona son la excepción.

## Tipografía

| Uso | Fuente | Tamaño |
|-----|--------|--------|
| Interfaz | La del sistema: Segoe UI (Windows), SF Pro (macOS), Helvetica Neue, sans-serif | 13 px |
| Contenido de las notas | La del sistema | 14 px (preferencia), interlineado 1.6 |
| Título de la nota | La del sistema, peso 600 | tamaño del contenido + 2 px |
| Código | JetBrains Mono, Fira Code, Consolas, monospace | 0.9em en línea; 13 px en bloques |
| Web y marketing | Inter | — |

- **Longitud de línea legible:** 700 px cuando la opción está activa.
- La interfaz sigue la fuente del sistema para que Jylos se sienta nativa en cada plataforma.
  Inter queda para la web y el marketing.

## Iconos

- **Juego:** Feather (iconos de línea), mediante Ikonli. Bootstrap Icons solo donde Feather no
  tiene el icono.
- **Tamaño:** 16 px por defecto; 12 y 14 px en filas densas.
- **Color:** `text-muted`; `accent` cuando está activo (fijado, encendido); `selected-text` en una
  fila seleccionada; `danger` en acciones destructivas.

## Forma y espaciado

| Radio | Uso |
|-------|-----|
| 4 | Controles pequeños, código en línea, chips |
| 6 | Botones, campos, bloques de código, imágenes |
| 8 | Tarjetas, ventanas emergentes, menús |
| 12 | Diálogos, paneles, hojas del móvil |

- Espaciado en una retícula de 4 px: 4, 8, 12, 16, 24.
- Sin sombras en superficies planas; una sombra suave solo en lo que flota (menús, ventanas
  emergentes, diálogos).

## Logo

![Icono de Jylos](../assets/app-icon.png)

- **Icono:** la J en constelación sobre un cuadrado redondeado azul noche con un borde fino en
  degradado: aristas en el degradado de menta a índigo y caras sombreadas en el color de su vértice
  más brillante, que se apagan hacia el lado opuesto y le dan profundidad. Las aristas son tubos de
  neón suaves (un núcleo claro y fino en su color) y los nodos son sólidos, con brillo y un borde
  claro y fino: destacan sobre las aristas sin llamar la atención. A lo largo del lado derecho de
  la J, unos reflejos largos y estrechos en un índigo que tira a violeta, cada uno con su propio
  borde fino, la hacen parecer una tira doblada con luz desde la derecha. Nunca se cambia de color, se
  contornea ni se pone sin su propio fondo.
- **Logo horizontal:** la J dentro de un círculo y el logotipo «Jylos» en Inter Bold, con el
  mismo degradado, sobre azul noche.
- **Fuente:** `jylos/src/main/resources/icons/app-icon.svg`. Los iconos de la ventana y de los
  instaladores (`app-icon.png`, `icon.png`, `icon.ico`, `icon.icns`) y el `logo.png` de la web se
  exportan desde ahí.
- **Espacio libre:** al menos una cuarta parte del ancho del icono por cada lado.
- **Tamaño mínimo:** 16 px (favicon, barra de título de la ventana).
- El nombre, el logo y los iconos no están cubiertos por la licencia MIT: ver
  [TRADEMARKS.es.md](../../TRADEMARKS.es.md).

## Móvil

El encargo completo para la app móvil (tokens en JSON, componentes, Markdown, grafo, icono por
plataforma) está en [ESTILO_MOVIL.md](ESTILO_MOVIL.md). En resumen:

Las mismas variables y reglas, con los tamaños de cada plataforma:

- **Fuente:** la del sistema (SF Pro en iOS, Roboto en Android). Texto y contenido de las notas a
  16–17 pt, interfaz a 15 pt, pies y etiquetas a 13 pt.
- **Zonas táctiles:** 44 pt en iOS, 48 dp en Android.
- **Claro u oscuro:** sigue al sistema salvo que el usuario elija.
- **Arranque y bienvenida:** azul noche `#0b0c2e` con el icono; el degradado y el motivo de la
  constelación van aquí y en los estados vacíos.
- **Iconos:** Feather en SVG, a 20–24 pt.
