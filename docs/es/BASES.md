# Bases

English: [../BASES.md](../BASES.md)

El plugin Bases (`plugins-source/com/example/jylos/plugin/builtin/bases/`) dibuja vistas de los
archivos de la bóveda, definidas en YAML en un bloque ```` ```base ```` o en un archivo de base
(`.base`, ver [Archivos de base](#archivos-de-base)), como tablas y listas. El
formato es el de las bases de Obsidian: un bloque escrito para una muestra los mismos archivos en
la otra. Se dibuja en la vista de lectura y en la vista previa en vivo; con el cursor dentro del
bloque, la vista previa en vivo muestra su texto.

````markdown
```base
filters:
  and:
    - file.hasTag("libro")
    - 'estado != "abandonado"'
formulas:
  por_estrella: "(paginas / nota).round(1)"
properties:
  formula.por_estrella:
    displayName: Páginas por estrella
views:
  - type: table
    name: Libros
    order: [file.name, autor, paginas, formula.por_estrella]
    sort:
      - property: paginas
        direction: DESC
    summaries:
      paginas: Sum
  - type: list
    name: Por autor
    order: [file.name, autor]
```
````

## El YAML

| Clave | Qué guarda |
| --- | --- |
| `filters` | Una condición (una fórmula verdadera o falsa), o `and`, `or` o `not` sobre una lista de condiciones y otros filtros. `not` deja los archivos para los que no se cumple ninguna. Sin filtros, una base toma todos los archivos de la bóveda |
| `formulas` | Fórmulas con nombre, que se usan como `formula.nombre` |
| `properties` | Ajustes de cada propiedad; `displayName` es la cabecera de su columna |
| `summaries` | Resúmenes con nombre, fórmulas sobre `values`, los valores de la columna: `values.mean().round(3)` |
| `views` | Las vistas, cada una con `type` (`table` o `list`), `name`, `filters` (se suman a los de la base con `and`), `order` (las propiedades que muestra), `sort` (una lista de `property` y `direction`, `ASC` o `DESC`), `groupBy` (`property` y `direction`), `groupOrder` (los grupos que muestra, en orden; `null` es el grupo sin valor), `limit` y `summaries` (propiedad y nombre del resumen) |

Una base sin `views` muestra una tabla con el nombre de cada archivo, y una vista sin `order`
también. Las filas se ordenan por nombre salvo que la vista diga otra cosa; los valores vacíos
van al final en los dos sentidos. `limit` se aplica después de ordenar y antes de agrupar. Con
varias vistas, el bloque muestra pestañas para pasar de una a otra; funcionan sin scripts, así
que también en la vista de lectura.

### Tarjetas

`type: cards` dibuja una cuadrícula de tarjetas, una por archivo, con las propiedades de `order`
bajo su nombre. Ajustes de la vista:

| Clave | Qué hace |
| --- | --- |
| `image` | La propiedad de la portada (`note.portada`): un enlace a una imagen de la bóveda (`"[[foto.png]]"`), una dirección `https://` o un color (`#336699`). Sin ella, la tarjeta no tiene portada |
| `imageFit` | `contain` muestra la imagen entera; vacío o cualquier otro valor la recorta para llenar la portada |
| `imageAspectRatio` | Alto de la portada respecto a su ancho (`1.5` = una vez y media); 1 por defecto |
| `cardSize` | Ancho de una tarjeta en píxeles; 200 por defecto |

Los tipos `kanban` y `map` se dibujan como tabla, con un aviso.

## Fórmulas

El lenguaje sigue las expresiones de JavaScript:
- operadores `+ - * / %`, `== != < > <= >=`, `! && ||` y paréntesis;
- textos entre comillas simples o dobles, números, `true`, `false`, `null`, listas `[1, 2]` y
  expresiones regulares `/a+/gi`;
- miembros `a.b` y `a["b"]`, índices `lista[0]`, llamadas `f(x)` y métodos `valor.f(x)`.

| Nombre | Es |
| --- | --- |
| `file` | El archivo de la fila |
| `note` | Sus propiedades: `note.precio`, `note["precio unidad"]` |
| `formula` | Las fórmulas de la base: `formula.por_estrella` |
| `this` | La nota que muestra la base: `this.file.name`, `this.estado` |
| cualquier otro nombre | Una propiedad de la fila: `precio` es `note.precio` |

Dentro de `filter`, `map` y `reduce`, `value` es el elemento, `index` su posición y `acc` lo
acumulado; en un resumen, `values` es la lista de valores de la columna.

### Valores

Las propiedades llegan con su tipo: números, booleanos, listas, fechas (`2024-03-01`, con o sin
hora) y enlaces (`"[[Nota]]"`). Una fecha con zona horaria, como las de los archivos, se muestra
en la hora local.

A una fecha se le suman duraciones: `date + "1M"`, `today() + "7d"`, `now() - "2h"`, con las
unidades `y`, `M`, `w`, `d`, `h`, `m`, `s` (o `year(s)`, `month(s)`…). Dos fechas restadas dan
una duración, que se compara con otra: `(file.mtime - file.ctime) > duration("1w")`. Al
multiplicar una duración por un número, la duración va primero.

### Funciones

| De | Funciones |
| --- | --- |
| Globales | `if`, `date`, `duration`, `now`, `today`, `number`, `list`, `link`, `file`, `image`, `icon`, `html`, `escapeHTML`, `max`, `min`, `random` |
| Cualquier valor | `isTruthy()`, `isType(tipo)`, `toString()`, `isEmpty()` |
| Texto | `length`, `contains`, `containsAll`, `containsAny`, `startsWith`, `endsWith`, `lower`, `title`, `trim`, `replace` (texto o expresión regular, con `$1`), `repeat`, `reverse`, `slice`, `split(separador, n)` |
| Número | `abs`, `ceil`, `floor`, `round(decimales)`, `toFixed(decimales)` |
| Fecha | `year`, `month`, `day`, `hour`, `minute`, `second`, `millisecond`, `date()`, `time()`, `format(patrón)`, `relative()` |
| Lista | `length`, `contains`, `containsAll`, `containsAny`, `filter`, `map`, `reduce`, `flat`, `join`, `reverse`, `slice`, `sort`, `unique`; además `sum`, `mean`, `median`, `min`, `max` |
| Archivo | `name`, `basename`, `path`, `folder`, `ext`, `size`, `properties`, `tags`, `links`, `backlinks`, `ctime`, `mtime`; `asLink(texto)`, `hasLink(archivo o ruta)`, `hasProperty(nombre)`, `hasTag(etiquetas…)` (cuenta las anidadas), `inFolder(carpeta)` (cuenta las subcarpetas) |
| Enlace | `asFile()`, `linksTo(archivo)` |
| Objeto | `keys()`, `values()`, `isEmpty()` |
| Expresión regular | `matches(texto)` |

`format` usa los patrones de Moment.js (`YYYY-MM-DD`, `D MMMM YYYY`, `HH:mm`), con los nombres de
meses y días en el idioma del sistema. `relative()` escribe `hace 3 días` o `3 days ago`.

### Resúmenes

`Average`, `Min`, `Max`, `Sum`, `Range`, `Median`, `Stddev`, `Earliest`, `Latest`, `Checked`,
`Unchecked`, `Empty`, `Filled` y `Unique`, o el nombre de una fórmula de `summaries`. La tabla
los muestra bajo su columna, o arriba de cada grupo si agrupa. Los números de un resumen salen
con dos decimales como mucho.

## Archivos de base

Un archivo `.base` guarda una base sola, con el mismo YAML que un bloque (sin las líneas
```` ``` ````). La bóveda lo lista con el icono de base y se abre en su pestaña:

- **Vista:** todas sus vistas, con pestañas. La pestaña elegida se recuerda mientras la app sigue
  abierta. `this` es el propio archivo de base.
- **Texto:** el botón de la cabecera («Ver como texto» / «Ver como base») muestra el YAML en el
  editor, en modo fuente, sin propiedades ni barra de formato. Se guarda como cualquier nota, tal
  cual, sin frontmatter. Al volver a la vista, el texto se guarda antes de dibujarse.
- Una base abierta se vuelve a dibujar cuando cambia la bóveda o el propio archivo, también desde
  fuera de la app.

Una nota la incrusta con `![[Libros.base]]` (todas las vistas) o `![[Libros.base#Por leer]]` (solo
esa vista, por su nombre, sin distinguir mayúsculas). Se dibuja en la vista de lectura y en la vista
previa en vivo. Aquí `this` es la nota que la incrusta. Una vista que no
existe muestra un recuadro con el motivo.

### Editar desde la pestaña

En la pestaña de un archivo `.base`, cada vista tiene una barra:

- **Ordenar:** la propiedad por la que se ordena primero y su sentido; los demás órdenes siguen detrás.
- **Filtrar:** el filtro propio de la vista, una condición por línea, que se cumplen todas. Un filtro
  con `or` o `not` se edita como texto.
- **Propiedades:** las que muestra la vista, entre las suyas, las de los archivos de la base, sus
  fórmulas y los campos de archivo.
- **Nueva vista:** con nombre y tipo (tabla, lista o tarjetas).

Lo elegido se escribe en el archivo, en la vista y la clave que cambian. El resto del texto queda
como estaba, con sus comentarios. Un valor nuevo se escribe en una línea (`[a, b]`). Si se acepta
un diálogo sin cambiar nada, el archivo no se toca.

Una propiedad de una nota se edita desde su celda o su tarjeta con el lápiz (✎). Se escribe como
desde el panel de propiedades, con su mismo formato: un número, sí/no o una lista (`[a, b]`) se
guardan como tales. Solo se escribe esa propiedad: las demás propiedades de la nota quedan como
estaban escritas, con sus comentarios. No se editan los nombres, las fórmulas, los campos de
archivo, las etiquetas ni las notas privadas.

Comandos (paleta de comandos y menú Bases):

| Comando | Qué hace |
| --- | --- |
| Bases: Create base | Crea `Base sin título.base` en la carpeta de la nota abierta, con una vista para empezar, y la abre |
| Bases: Insert base | Escribe un bloque `base` en el cursor; sin nota abierta, lo muestra para copiarlo |
| Bases: Embed base | Elige una de las bases de la bóveda y escribe `![[ruta.base]]` en el cursor |
| Bases: Copy table | Copia la vista elegida de la base abierta como texto con tabuladores, para pegarla en una hoja de cálculo |
| Bases: Change view | Elige la vista que muestra la base abierta, y la que copia *Copy table* |

La pestaña vacía (una pestaña nueva, o sin nota abierta) tiene la ficha **Nueva base**, que hace
lo mismo que *Bases: Create base*.

Una bóveda SQLite no guarda archivos aparte de las notas, así que no tiene archivos `.base`: ahí
una base se escribe en un bloque `base`.

## Errores

Un YAML que no se puede leer, un filtro que no se puede calcular o una función que no existe
muestran un recuadro con el motivo en lugar de la vista. Un error en una fórmula sale solo en
sus celdas.

## Datos

El índice (`BasesIndex`) lee cada nota de lo que la app ya tiene: sus propiedades con
`NoteService.properties(nota)`, sus etiquetas y enlaces de la nota, y las etiquetas y enlaces
escritos en el texto de un resumen que el almacenamiento guarda con la nota
(`NoteService.derived`), así que una base no lee todos los archivos cada vez que se dibuja. Una
nota se vuelve a leer cuando cambia. Si la bóveda tiene algún archivo `.base`, el índice se lee en
segundo plano al arrancar, para que la primera base que se abre no espere a leer la bóveda; una
base que se abre mientras se lee espera a esa lectura en lugar de empezar otra. Las notas privadas quedan fuera. Los adjuntos también son
archivos de la base, sin propiedades.

## Agentes (MCP)

Con el plugin del servidor MCP activo, los agentes tienen dos herramientas de Bases (ver
[MCP.md](MCP.md)): `query_base` ejecuta una base (un archivo `.base` por su ruta, o el YAML de
una base) y devuelve las filas de una de sus vistas, cada una con su archivo y los valores de
las columnas de la vista, como datos y como texto (100 filas como mucho salvo que la llamada
pida más, hasta 1000; el total se da siempre); `create_base` escribe un archivo `.base` nuevo
a partir de su YAML cuando se lee como una base, nunca encima de un archivo que ya existe, y
solo en una bóveda de carpetas. Remiten a la guía del formato,
`jylos://guides/bases`, un recurso MCP que Bases ofrece con `registerMcpResource`. Se atienden con `PluginContext.registerMcpTool`, así que el
plugin MCP no necesita el código de Bases.

## Pendiente

- Las vistas kanban y mapa.
- `file.embeds` es una lista vacía; `icon()` muestra el nombre del icono.

## Tests

- `BasesAcceptanceTest`: los ejemplos de la ayuda publicada de Bases, cada expresión con el
  resultado que da la ayuda (solo entradas y resultados), con el número exacto de casos fijado.
- `BasesPluginTest`: YAML, filtros, orden, grupos, límite, fórmulas, resúmenes, `this` y el
  HTML, sobre una bóveda en memoria.
- `BasesIndexTest`: el índice sobre una bóveda en disco.
- `BasesCardsTest`: la vista de tarjetas y sus portadas.
- `BaseYamlEditTest` y `BasesEditsTest`: lo que escribe la barra en el YAML, con el resto del texto
  intacto, y qué se puede editar.
- `BasesFileViewTest`: los archivos de base: la vista nombrada en una incrustación, la vista
  elegida en su pestaña, `this` y la tabla como texto.

Se ejecutan con `scripts/test-plugins.sh`.
