# Jylos móvil: especificación de estilo

Este documento es el encargo de estilo para la app móvil de Jylos (iOS y Android). Es autocontenido:
con él basta para que la app se vea y se sienta como Jylos de escritorio. La fuente de verdad es
[BRAND.md](BRAND.md); si algo de aquí la contradice, manda BRAND.md.

## 1. Carácter

Jylos es una app de notas en Markdown con grafo de enlaces. El logo es una **J dibujada como una
constelación** (nodos con brillo unidos por aristas) sobre azul noche. El producto, en cambio, es
**tranquilo**: superficies neutras, texto con buen contraste y **un único color de acento, índigo**,
para lo que se puede tocar. El color de marca (el degradado menta → índigo) se reserva para momentos
de marca: icono, pantalla de arranque, bienvenida y estados vacíos.

Tres reglas sostienen todo lo demás:

1. **El índigo es el acento.** Enlaces, selección, botones principales, foco, interruptores y
   iconos activos lo usan. Nada más de la interfaz lleva color, salvo los colores semánticos
   (éxito, aviso, peligro).
2. **El oscuro es grafito**: casi neutro, con un tinte frío muy leve. No es azul noche: el azul
   noche es solo de la marca (icono, arranque).
3. **El degradado menta → cian → azul → índigo es de la marca.** Nunca en botones, barras, bordes ni
   texto de la interfaz.

**Prohibido:** violeta, morado o magenta en la interfaz. Excepciones de contenido: colores de
sintaxis dentro de bloques de código, el color de cada tipo de callout y los colores que elija la
persona (carpetas, grupos del grafo, tarjetas de lienzo).

## 2. Colores

### 2.1 Tokens del producto

Usa estos nombres como tokens del sistema de diseño. El tema sigue al sistema (claro/oscuro) salvo
que la persona elija uno.

| Token | Claro | Oscuro | Uso |
|-------|-------|--------|-----|
| `base-bg` | `#fafafa` | `#18191d` | Fondo de la nota (editor y lectura), fondo principal |
| `sidebar-bg` | `#eef0f2` | `#1d1e23` | Listas, paneles laterales, hojas (sheets) |
| `header-bg` | `#e8eaed` | `#222329` | Barras superiores e inferiores, barras de herramientas, código en línea |
| `hover-bg` | `#e2e5e9` | `#2c2e35` | Estado pulsado (pressed) de filas y botones planos |
| `input-bg` | `#fafafa` | `#1f2025` | Fondo de campos de texto y búsqueda |
| `border` | `#c6c9ce` | `#33353d` | Bordes y separadores (1 px físico o hairline) |
| `text-main` | `#1f2024` | `#e3e4e8` | Texto principal |
| `text-muted` | `#4a4d52` | `#a4a7b0` | Texto secundario, iconos en reposo |
| `text-faint` | `#6b6e74` | `#868a94` | Marcadores de posición, metadatos, deshabilitado |
| `accent` | `#5563d6` | `#8ea0ff` | Enlaces, iconos activos, foco, interruptores, acento como texto |
| `accent-pressed` | `#3946ad` | `#7889f0` | Acento pulsado |
| `accent-soft` | `rgba(85,99,214,0.18)` | `rgba(142,160,255,0.22)` | Anillo de foco, fondo suave de chips y selección de texto |
| `selected-bg` | `#5563d6` | `#5563d6` | Fila seleccionada, botón principal (relleno) |
| `selected-text` | `#ffffff` | `#ffffff` | Texto e iconos sobre `selected-bg` |
| `accent-contrast` | `#ffffff` | `#18191d` | Texto sobre un relleno de `accent` |
| `cyan` | `#0e7490` | `#27dffc` | Segundo color de marca: etiquetas en el grafo, detalles puntuales |
| `success` | `#10b981` | `#34d399` | Éxito |
| `warning` | `#f59e0b` | `#fbbf24` | Aviso |
| `danger` | `#ef4444` | `#f87171` | Errores, acciones destructivas, enlace a nota inexistente |

Notas:

- **En oscuro, el acento como texto es `#8ea0ff`**; `#5563d6` sobre grafito no llega a AA. Como
  relleno con texto blanco (botón principal, fila seleccionada) se usa `#5563d6` en ambos temas.
- **Contraste (WCAG AA 4,5:1):** en oscuro, todo texto lo cumple sobre `base-bg`, `sidebar-bg` y
  `header-bg`. En claro, `text-main` y `text-muted` lo cumplen en todas partes; `text-faint`,
  `accent` y `cyan` solo sobre `base-bg`: sobre `sidebar-bg`/`header-bg` úsalos para iconos o texto
  grande, no para texto de cuerpo.
- Los colores semánticos en claro son para iconos, rellenos y bordes; como texto de cuerpo no llegan
  a 4,5:1.
- El grafito tiene tono 228–230° y saturación 9 %: no lo sustituyas por un gris neutro puro ni por
  un azul.

### 2.2 Colores de marca (solo momentos de marca)

| Nombre | Hex | Uso |
|--------|-----|-----|
| Noche | `#0b0c2e` | Fondo de marca (icono, arranque, bienvenida) |
| Noche profunda | `#050d2f` | Punto más oscuro del fondo de marca |
| Menta | `#5eead4` | Inicio del degradado |
| Cian | `#27dffc` | Segundo color de marca |
| Azul | `#3b82f6` | Mitad del degradado |
| Índigo | `#5563d6` | Acento del producto |
| Índigo claro | `#8a96ff` | Final del degradado |

**Degradado:** `#5eead4` → `#27dffc` (30 %) → `#3b82f6` (65 %) → `#8a96ff` (100 %), en diagonal de
abajo-izquierda a arriba-derecha. Solo en: icono, pantalla de arranque, bienvenida/onboarding,
estados vacíos y material de marketing.

### 2.3 Tokens en JSON

```json
{
  "light": {
    "baseBg": "#fafafa", "sidebarBg": "#eef0f2", "headerBg": "#e8eaed", "hoverBg": "#e2e5e9",
    "inputBg": "#fafafa", "border": "#c6c9ce",
    "textMain": "#1f2024", "textMuted": "#4a4d52", "textFaint": "#6b6e74",
    "accent": "#5563d6", "accentPressed": "#3946ad", "accentSoft": "rgba(85,99,214,0.18)",
    "selectedBg": "#5563d6", "selectedText": "#ffffff", "accentContrast": "#ffffff",
    "cyan": "#0e7490", "success": "#10b981", "warning": "#f59e0b", "danger": "#ef4444",
    "highlightBg": "#fff3b0", "highlightText": "#1f2024"
  },
  "dark": {
    "baseBg": "#18191d", "sidebarBg": "#1d1e23", "headerBg": "#222329", "hoverBg": "#2c2e35",
    "inputBg": "#1f2025", "border": "#33353d",
    "textMain": "#e3e4e8", "textMuted": "#a4a7b0", "textFaint": "#868a94",
    "accent": "#8ea0ff", "accentPressed": "#7889f0", "accentSoft": "rgba(142,160,255,0.22)",
    "selectedBg": "#5563d6", "selectedText": "#ffffff", "accentContrast": "#18191d",
    "cyan": "#27dffc", "success": "#34d399", "warning": "#fbbf24", "danger": "#f87171",
    "highlightBg": "#4a3f0a", "highlightText": "#ffe08a"
  },
  "brand": {
    "night": "#0b0c2e", "deepNight": "#050d2f",
    "gradient": ["#5eead4", "#27dffc", "#3b82f6", "#8a96ff"], "gradientStops": [0, 0.3, 0.65, 1]
  }
}
```

## 3. Tipografía

- **Interfaz y notas:** fuente del sistema. iOS: SF Pro (Text/Display según tamaño). Android:
  Roboto. Así la app se siente nativa en cada plataforma.
- **Código:** JetBrains Mono (incluida en la app); si no, SF Mono en iOS y Roboto Mono en Android.
- **Inter** solo en marketing (web, capturas de tienda). No en la app.

| Uso | Tamaño | Peso | Interlineado |
|-----|--------|------|--------------|
| Título de la nota | 22 pt | Semibold (600) | 1,25 |
| Cuerpo de la nota | 17 pt (ajustable por la persona, 14–24) | Regular | 1,6 |
| H1 en la nota | 1,5 em del cuerpo | 600 | 1,3 |
| H2 en la nota | 1,3 em | 600 | 1,3 |
| H3 en la nota | 1,15 em | 600 | 1,3 |
| Interfaz (filas, botones, menús) | 15 pt | Regular; botones 500 | 1,3 |
| Títulos de pantalla | 17 pt (barra) / 28 pt (título grande iOS) | 600 | — |
| Pies, metadatos, contadores | 13 pt | Regular | 1,3 |
| Código en línea | 0,9 em del texto que lo rodea | Regular | — |
| Bloques de código | 15 pt | Regular | 1,5 |

- Respeta Dynamic Type (iOS) y el tamaño de fuente del sistema (Android).
- Ancho de lectura cómodo en tableta: máximo 700 pt de columna de texto, centrada.

## 4. Espaciado, forma y profundidad

- **Rejilla de 4 pt:** 4, 8, 12, 16, 24, 32. Márgenes laterales de pantalla: 16 pt (20 en tableta).
- **Radios:**

| Radio | Uso |
|-------|-----|
| 4 | Controles pequeños, código en línea |
| 6 | Botones, campos, bloques de código, imágenes |
| 8 | Tarjetas, menús, popovers |
| 12 | Hojas inferiores (bottom sheets), diálogos, paneles |
| 999 (píldora) | Etiquetas (#tags) |

- **Sombras:** ninguna en superficies planas. Solo en lo que flota (menús, hojas, diálogos, botón
  flotante): sombra suave y difusa. En oscuro, separa con borde `border` en vez de sombra fuerte.
- **Bordes y separadores:** 1 px físico (hairline) en `border`. Los separadores de lista arrancan
  alineados con el texto, no con el borde de la pantalla.
- **Áreas táctiles:** mínimo 44 × 44 pt en iOS y 48 × 48 dp en Android, aunque el icono sea de 20.

## 5. Iconos

- **Juego:** Feather (iconos de línea, trazo 2, extremos redondeados), en SVG. Si falta un glifo,
  usa uno de Lucide con el mismo trazo.
- **Tamaño:** 22 pt en barras y pestañas; 20 pt en filas y botones; 16 pt en filas densas.
- **Color:** `text-muted` en reposo; `accent` cuando está activo (fijado, favorito, filtro
  encendido, pestaña actual); `selected-text` sobre una fila seleccionada; `danger` en acciones
  destructivas.
- **Iconos por tipo de fichero** (opción «iconos de color por tipo», como en escritorio). La nota
  queda en `text-muted`; el resto:

| Tipo | Claro | Oscuro |
|------|-------|--------|
| Carpeta | `#b08800` | `#d4a72c` |
| PDF | `#cf222e` | `#e5534b` |
| Imagen | `#1a7f37` | `#57ab5a` |
| Lienzo | `#0e7490` | `#27dffc` |
| Tablero Kanban | `#0969da` | `#539bf5` |

  Sobre una fila seleccionada, el icono toma `selected-text`.

## 6. Componentes

| Componente | Estilo |
|------------|--------|
| Barra superior | Fondo `header-bg`, borde inferior `border`, título 17 pt 600, iconos 22 pt `text-muted` |
| Barra de pestañas inferior | Fondo `header-bg`, borde superior `border`; pestaña activa: icono y texto en `accent`; inactivas en `text-muted` |
| Fila de lista | Alto mínimo 44/48; título 15–17 pt `text-main`; segunda línea 13 pt `text-faint`; pulsada `hover-bg` |
| Fila seleccionada (tableta, panel lateral) | Fondo `selected-bg`, texto e iconos `selected-text`, radio 6 |
| Botón principal | Relleno `selected-bg`, texto `selected-text` 15 pt 500, radio 6, alto 44 |
| Botón secundario | Fondo `header-bg`, borde `border`, texto `text-main`, radio 6 |
| Botón de texto | Sin fondo, texto `accent` |
| Botón destructivo | Texto `danger`; si es relleno, fondo `danger` y texto blanco |
| Campo de texto / búsqueda | Fondo `input-bg`, borde `border`, radio 6; foco: borde `accent` y anillo `accent-soft` de 3 pt; placeholder `text-faint` |
| Interruptor (toggle) | Encendido `accent` (en oscuro, la pista `#5563d6` y el pomo blanco); apagado `border` |
| Casilla (tarea) | Borde `text-faint` radio 4; marcada: relleno `accent` y check `accent-contrast` |
| Etiqueta (#tag) | Píldora, padding 2 × 8, 0,9 em; claro: texto `#4755c2` sobre `rgba(85,99,214,0.10)`; oscuro: texto `#a3b3ff` sobre `rgba(142,160,255,0.15)` |
| Hoja inferior / diálogo | Fondo `sidebar-bg` (claro) o `header-bg` (oscuro), radio 12 arriba, tirador gris `border`, sombra suave |
| Menú contextual | Fondo `base-bg`, borde `border`, radio 8, filas de 44 |
| Aviso (toast/snackbar) | Fondo `text-main` con texto `base-bg` (contraste invertido), radio 8; acción en `accent` del tema opuesto |
| Insignia (contador) | Píldora `accent-soft` con texto `accent`, 12 pt 600 |
| Botón flotante (nueva nota) | Círculo `selected-bg` 56 dp, icono blanco, sombra suave |
| Selección de texto | `accent-soft` |
| Barra de formato sobre el teclado | Fondo `header-bg`, iconos `text-muted` 20 pt, activo en `accent` |

## 7. Contenido Markdown

El editor y la vista de lectura usan los mismos tokens que la interfaz; no tienen paleta propia.

| Elemento | Regla |
|----------|-------|
| Encabezados | `text-main`, peso 600 (nunca en acento). H1 y H2 con línea inferior `border` en la vista de lectura |
| Enlace interno `[[nota]]` | `accent`, subrayado discontinuo |
| Enlace externo | `accent`, subrayado al pulsar |
| Enlace a nota que no existe | `danger` |
| Negrita | `text-main`, 600 |
| Código en línea | Monoespaciada 0,9 em, `text-main` sobre `header-bg`, radio 4, padding 1 × 4 |
| Bloque de código | Fondo `header-bg`, borde `border`, radio 6, padding 12, desplazamiento horizontal |
| Cita | Borde izquierdo 4 pt `accent`, fondo `sidebar-bg`, texto `text-muted` |
| Resaltado `==texto==` | Claro: fondo `#fff3b0`. Oscuro: fondo `#4a3f0a`, texto `#ffe08a` |
| Tablas | Cabecera `sidebar-bg`, bordes `border`, desplazamiento horizontal en móvil |
| Viñetas y números de lista | `text-muted` |
| Imágenes | Radio 6, ancho máximo el de la columna |
| Línea horizontal | 1 px `border` |
| Etiquetas | Como el componente etiqueta (§6) |
| Callouts `> [!tipo]` | Borde izquierdo 3 pt del color del tipo, fondo de ese color al 8 % (claro) o 12 % (oscuro), título en ese color con su icono. Colores (RGB): azul `8,109,221` (note, info, todo), cian `0,191,188` (tip, abstract), verde `8,185,78` (success), naranja `236,117,0` (warning, question), rojo `233,49,71` (danger, failure, bug), violeta `120,82,238` (example), gris `158,158,158` (quote) |

Los colores de sintaxis de los bloques de código son los únicos otros colores del contenido.

## 8. Grafo

- Fondo `base-bg`.
- Notas: círculos en `text-muted`; notas que aún no existen: solo contorno en `text-faint`.
- Enlaces: líneas finas en `text-main` muy transparente (~20 % en oscuro, ~25 % en claro).
- Nota tocada o seleccionada y sus enlaces: `accent`; el resto se atenúa a ~30 %.
- Etiquetas (si se muestran): `cyan`.
- Rótulos: 12 pt `text-main`, solo con zoom suficiente.
- Grupos de color elegidos por la persona: son la única excepción a esta paleta.

## 9. Marca: icono, arranque y estados vacíos

- **Icono de la app:** la J en constelación sobre un cuadrado azul noche (aristas como tubos de
  neón suaves en el degradado, nodos sólidos con brillo y borde fino claro, caras sombreadas y
  reflejos índigo con un toque violeta en el lado derecho). Fuente vectorial:
  `jylos/src/main/resources/icons/app-icon.svg` (1024 × 1024).
  - **iOS:** el sistema redondea las esquinas. Entrega un PNG 1024 × 1024 **a sangre, sin
    transparencia y sin esquinas redondeadas**: fondo del degradado noche (`#0b0c2e` → `#050d2f`)
    ocupando todo el cuadrado y la J escalada para ocupar ~70 % del lado.
  - **Android (icono adaptativo):** capa de fondo = degradado noche a sangre; capa frontal = solo la
    J (el SVG sin sus tres `<rect>` de fondo y borde), dentro de la zona segura de 66 dp de 108 dp.
    Icono monocromo (Android 13+): la silueta de la J en un solo color.
  - Nunca se recolorea, se contornea ni se pone sin su fondo noche. Margen libre: ¼ del ancho.
- **Pantalla de arranque:** fondo `#0b0c2e` con el icono centrado (sin el cuadrado: la J sola),
  sin texto o con «Jylos» debajo en el degradado. Misma en claro y oscuro.
- **Bienvenida / onboarding y estados vacíos** («no hay notas», «sin resultados»): aquí sí caben el
  degradado y el motivo de constelación (unos pocos nodos y aristas finos), sobre `base-bg` en la
  app o sobre noche en la bienvenida. Texto en `text-muted`, acción principal con el botón principal.
- **Logotipo horizontal** (para tienda y web): la J en un círculo y «Jylos» en Inter Bold, ambos en
  el degradado, sobre noche.

## 10. Movimiento

- Transiciones cortas y sobrias: 150–250 ms, curva ease-out estándar de cada plataforma.
- Nada de rebotes ni efectos llamativos en la interfaz. El brillo y el degradado se reservan para
  la marca (arranque, bienvenida).
- Respeta «reducir movimiento» del sistema.

## 11. Comprobaciones antes de dar algo por bueno

- Solo hay un color de acento (índigo) en la interfaz; ningún violeta, morado o magenta fuera de
  las excepciones de contenido.
- En oscuro, el fondo es grafito (`#18191d`), no azul noche ni negro puro; el acento como texto es
  `#8ea0ff`.
- Los encabezados de las notas van en `text-main`, no en acento.
- El degradado no aparece en botones, barras, bordes ni texto de la interfaz.
- Todo texto de cuerpo cumple 4,5:1 sobre su fondo; los objetivos táctiles miden 44 pt / 48 dp.
- Claro y oscuro siguen al sistema por defecto.
