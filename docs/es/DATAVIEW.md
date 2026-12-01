# Plugin Dataview

English: [../DATAVIEW.md](../DATAVIEW.md)

Consulta los metadatos de tus notas desde dentro de una nota. Escribe un bloque
<code>```dataview</code> y la **vista previa** lo sustituye por el resultado.

````markdown
```dataview
TABLE rating AS "Puntuación", file.mtime AS "Actualizada"
FROM #libro AND -"archivo"
WHERE rating >= 4
SORT rating DESC
LIMIT 10
```
````

El plugin vive en `plugins-source/com/example/jylos/plugin/builtin/dataview/` y `scripts/build-plugins.sh`
lo compila a `jylos/plugins/DataviewPlugin.jar`.

## Dónde aparecen los resultados

Los resultados se renderizan **tanto** en la vista previa (modo lectura) **como** en el
Live Preview del editor. Mientras el cursor está dentro de un bloque, este vuelve a
mostrar su código fuente para poder editar la consulta — la misma regla de
revelar-al-editar que Live Preview aplica a tablas e imágenes.

Ambas superficies usan el mismo parser, motor y renderizador (`DataviewRunner`), así que
una consulta no puede dar una tabla distinta según se esté leyendo o editando la nota.

Los bloques `dataviewjs` **no** están soportados: requerirían una superficie de scripting
que la aplicación no expone, y supondría ejecutar código procedente del contenido de las
notas. Un bloque así muestra un aviso explicativo en vez de fallar en silencio.

## Fuentes de metadatos

| Fuente | Sintaxis |
|--------|----------|
| Frontmatter YAML | `rating: 5`, `tags: [libro, scifi]`, listas por bloque |
| Campo inline (línea propia) | `estado:: leído` |
| Campo inline (entre corchetes) | `… [vence:: 2026-03-01]` o `(vence:: 2026-03-01)` |
| Etiquetas | `#libro` en el cuerpo, o campo `tags`/`tag` del frontmatter |
| Tareas | `- [ ] texto` / `- [x] texto` |

Los nombres de campo se comparan sin distinguir mayúsculas, y `-`, `_` y espacios son
equivalentes: `fecha-limite`, `Fecha Limite` y `fecha_limite` son el mismo campo. El resto
de la puntuación se quita, y un nombre puede llevar cualquier alfabeto o emojis
(`[This is a Test.:: 1]` es `this-is-a-test`). Un campo entre corchetes puede llevar
corchetes (`[clave:: [valor]]`), y `\]` escapa uno.

Los valores se tipan solos: números, `true`/`false`, `"texto entre comillas"`, fechas,
duraciones (`2 hours`), `[[enlaces]]` y `#etiquetas`. Varios de ellos separados por comas son
una lista (`1, 2, "tres"`, o `[[a]],` con coma al final); cualquier otra cosa se queda como el
texto escrito, comas incluidas (`ciudad:: Madrid, España`). En las propiedades, `tag: a b` y
`tag: a, b` son dos etiquetas cada una.

Los bloques de código se omiten al escanear, así que un `#comentario` o un `::` dentro de
un ejemplo de código no se confunde con metadatos.

### Campos implícitos `file`

`file.name` · `file.path` · `file.folder` · `file.link` · `file.size` · `file.ctime` ·
`file.cday` · `file.mtime` · `file.mday` · `file.tags` · `file.etags` · `file.outlinks` ·
`file.inlinks` · `file.tasks` · `file.starred` · `file.pinned` · `file.ext` · `file.aliases` ·
`file.day` · `file.frontmatter`

`file.day` es la propiedad `date` de la nota o, si no la tiene, una fecha en su nombre
(`2024-03-17 Domingo`, `20240317`). `file.frontmatter` tiene solo las propiedades, con su
nombre tal como se escribió.

`this` es la nota que contiene la consulta, por ejemplo `this.file.name`.

## Tipos de consulta

| Forma | Resultado |
|-------|-----------|
| `TABLE expr, expr AS "Nombre"` | Tabla, con una columna de enlace implícita al principio |
| `LIST [expr]` | Lista de enlaces, o de la expresión indicada |
| `TASK` | Tareas, agrupadas por su nota |

`CALENDAR file.cday FROM #diario` dibuja un calendario mensual con un punto en el día de
cada nota, enlazado a ella. Se abre en el mes actual, y las flechas llevan a los otros meses
que tienen notas (se saltan los que no tienen). La semana empieza en lunes, como en el
plugin Calendario, y al pasar por un punto se ve el nombre de la nota.

`WITHOUT ID` elimina la columna de enlace implícita: `TABLE WITHOUT ID rating`.

En una consulta `TASK` los campos de la propia tarea se resuelven primero: `text`,
`completed`, `checked`, `fullyCompleted` (ella y todas sus subtareas hechas), `status`,
`line`, `section` (un enlace al encabezado bajo el que está), `tags`, `outlinks`, `children`,
`parent` (la línea del elemento del que cuelga), `blockId`, `annotated`, más sus campos en
línea y los emojis de fecha: 📅 `due`, ✅ `completion`, ➕ `created`, 🛫 `start`, ⏳ `scheduled`.

Una tarea que cumple la consulta sale con sus subtareas y notas anidadas debajo, y una
subtarea que también la cumple no se repite. Su casilla marca o desmarca la tarea en su
nota, en la vista de lectura y en la vista previa en vivo: solo cambia el carácter de entre
los corchetes, y solo si la línea sigue siendo esa tarea. Una nota abierta con cambios sin
guardar se conserva con un aviso en lugar de pisarse. `file.lists` tiene todos los elementos de
lista de una nota, tareas incluidas, con los mismos campos.

## FROM

| Fuente | Selecciona |
|--------|------------|
| `#tag` | Páginas con esa etiqueta — jerárquico: `#proyecto` también capta `#proyecto/activo` |
| `"carpeta"` | Páginas de esa carpeta (incluidas rutas anidadas) |
| `[[Nota]]` | Páginas que enlazan **a** `Nota` |
| `outgoing([[Nota]])` | Páginas a las que `Nota` enlaza |
| `incoming([[Nota]])` | Igual que `[[Nota]]` |
| `csv("datos/libros.csv")` | Las filas de un fichero CSV de la carpeta de la bóveda: la primera línea nombra las columnas. Solo, sin combinarse, y no en una bóveda guardada en base de datos |

Combina con `AND` / `OR` (también `&` / `|`), niega con `-`, `!` o `NOT`, agrupa con
paréntesis. `AND` y `OR` pesan lo mismo y se leen de izquierda a derecha, así que
`#a OR #b AND #c` es `(#a OR #b) AND #c`; para otra cosa, usa paréntesis:

```
FROM (#libro OR #articulo) AND -"archivo"
```

`FROM [[]]` significa «esta nota».

## Cláusulas

| Cláusula | Notas |
|----------|-------|
| `WHERE expr` | Puede repetirse; deben cumplirse todas |
| `SORT expr [ASC\|DESC]` | Varias claves separadas por comas |
| `GROUP BY expr [AS nombre]` | Renderiza una sección por grupo |
| `FLATTEN lista AS nombre` | Una fila por elemento; se aplica **antes** de `WHERE` |
| `LIMIT n` | Limita filas, o grupos si hay agrupación |

Las cláusulas pueden ir en cualquier orden tras la proyección.

## Expresiones

Operadores: `+ - * / %`, `= != > >= < <=`, `AND OR NOT` (`& | !`, `&& ||`). `AND` y `OR`
pesan lo mismo y se leen de izquierda a derecha: `a OR b AND c` es `(a OR b) AND c`. Un
texto por un número se repite (`"ab" * 2` es `"abab"`), y `"texto"[0]` es su primer carácter.

`AND` y `OR` cortocircuitan, así que `campo AND length(campo) > 0` es seguro en páginas que
no tienen el campo. Las comparaciones son totales: comparar un texto con una fecha, o un
campo ausente con un número, da un resultado definido en vez de descartar la fila con error.

Literales: números, `"textos"`, `true`/`false`/`null`, `[[enlaces]]`, `#etiquetas`, listas
(`[1, 2]`) y objetos (`{a: 1}`). `today`, `now`, `tomorrow` y `yesterday` están integrados.

Un nombre puede llevar letras de cualquier alfabeto, cifras, `_`, `-` y emojis: `time-played`
es un solo campo, y `time - played`, con espacios, es una resta.

En un texto, la barra invertida escapa una comilla (`"di \"hola\""`) o a sí misma (`"\\"`);
delante de cualquier otro carácter se queda, así que `"\d+"` es la expresión regular `\d+`.

### Funciones como valores

`(x) => expresión` es una función, para las funciones que piden una: `map(lista, f)`,
`filter(lista, f)`, `reduce(lista, f)` (también `reduce(lista, "+")`), `sort(lista, clave)`,
`minby(lista, clave)`, `maxby(lista, clave)`, y `any`, `all` y `none` como
`any(lista, prueba)`. Ve los campos de la nota, y puede tener varios argumentos o ninguno:
`(a, b) => a + b`, `() => 1`.

```
TABLE map(file.tasks, (t) => t.text) AS "Tareas"
WHERE any(file.tasks, (t) => !t.completed)
```

### Fechas y duraciones

Dentro de `date(…)` una fecha se puede escribir sin comillas: `date(2021-01-14)`,
`date(2021-01-14T09:30)` o `date(2021-01)`, el día 1 de ese mes. Una zona horaria después de
los segundos (`Z`, `+02:00`, `[Europe/Madrid]`) conserva la hora escrita. `date(…)` también
acepta `today`, `now`, `yesterday`, `tomorrow`, y el principio o el final de esta semana, este
mes o este año: `sow`/`eow`, `som`/`eom`, `soy`/`eoy` (o `start-of-week`, `end-of-month`…). Las
partes de una fecha son `.year`, `.month`, `.day`, `.hour`, `.minute`, `.second`,
`.millisecond`, `.weekday` (1 es el lunes), `.week` y `.weekyear`.

Una duración también se puede escribir sin comillas: `dur(1 week)`, `dur(4h15m)`.

Una duración conserva las unidades con las que se escribió, y se suma a una fecha por el
calendario: `date(2026-01-31) + dur(1 month)` es el 28 de febrero. Restar dos fechas da la
duración entre ellas, con sus partes: `(date(today) - file.cday).years`. Una duración se lee
en palabras (`2 days, 6 minutes`); `durationformat(dur, "d 'días', h 'h'")` la escribe de otra
forma.

Un número suelto junto a una fecha, o comparado con una duración, cuenta días, con el mes de
30 días y el año de 365: `date(today) - 7` es hace una semana, y las dos consultas funcionan:

```
WHERE file.mtime >= date(today) - dur("30 days")
WHERE date(today) - file.mday <= 7
```

### Funciones

`length` `contains` `icontains` `econtains` `containsword` `typeof` `meta` `display` `hash`
`lower` `upper` `replace` `split` `join` `truncate` `startswith` `endswith` `substring`
`padleft` `padright` `regextest` `regexmatch` `regexreplace`
`number` `string` `round` `floor` `ceil` `abs` `min` `max` `sum` `product` `average`
`currencyformat` `date` `dateformat` `localtime` `striptime` `dur` `durationformat`
`default` `ldefault` `ifnull` `choice` `nonnull` `firstvalue` `extract`
`link` `elink` `embed`
`sort` `reverse` `unique` `flat` `slice` `first` `last` `any` `all` `none`
`list` `array` `object` `map` `filter` `reduce` `minby` `maxby`

Funcionan como en Dataview. En particular: `contains` distingue mayúsculas en un texto
(`icontains` no) y mira dentro de los elementos de una lista; `regextest(patrón, texto)` busca
el patrón en cualquier sitio y `regexmatch(patrón, texto)` exige que cubra el texto entero;
`split` recibe una expresión regular; `meta(enlace)` da del enlace `path`, `subpath`, `type`
(`file`, `header` o `block`), `display` y `embed`; `date(texto, "MM/dd/yyyy")` lee una fecha
en ese formato. Las funciones de texto aceptan también una lista y dan una lista de
resultados.

Una diferencia: `display(fecha)` escribe la fecha como `2024-11-18`, como Jylos muestra las
fechas en todas partes.

## Consultas inline

Escribe `` `= expresión` `` en el texto para mostrar un valor calculado:

```markdown
Esta nota se llama `= this.file.name` y enlaza a `= length(this.file.outlinks)` más.
```

Se ve en la vista de lectura y en la vista previa en vivo del editor, donde vuelve a salir el
código mientras el cursor está dentro. Lo que no sea una expresión válida se deja tal cual,
así que un `` `= 1 +` `` usado como texto normal nunca se altera.

## Markdown en los resultados

Un valor que lleva Markdown se dibuja como en una nota: una imagen o una nota incrustada
(`portada:: ![[portada.jpg]]`), el formato, los enlaces y las etiquetas, con el mismo aspecto
que la vista de lectura. Las imágenes se buscan desde la nota de la consulta. El HTML escrito
en un valor sigue siendo texto. `embed(enlace)` dibuja una nota incrustada, y
`embed(enlace, false)`, como enlace normal; `![[Nota]]` en una expresión es un enlace
incrustado.

```
TABLE portada, embed(file.link) AS "Resumen"
FROM #libro
```

## Índice y rendimiento

Las consultas necesitan el cuerpo **completo** de cada nota: un campo inline o una tarea
pueden estar en cualquier parte del fichero, mientras que la lista de notas solo guarda una
cabecera truncada. Por eso el plugin mantiene un índice caliente: cada nota se lee y parsea
una vez, se cachea contra su fecha de modificación y solo se relee cuando cambia. La
primera consulta tras arrancar paga la lectura completa; las siguientes son búsquedas en
memoria. Los eventos de nota invalidan solo la nota afectada.

**Las notas privadas se excluyen** deliberadamente del índice: una consulta se renderiza en
una vista previa que puede exportarse o compartirse, así que mostrar el contenido de una
nota marcada como privada lo filtraría. Los adjuntos y ficheros canvas también se excluyen
porque no llevan metadatos Markdown.

## Errores

Una consulta que no se puede parsear o evaluar muestra un recuadro de error en su lugar,
con el problema y la consulta. El resto de la nota se sigue renderizando.

## Pruebas

```bash
./scripts/test-plugins.sh
```

Compila `plugins-source/` junto a `plugins-test/` y ejecuta las comprobaciones de
`plugins-test/com/example/jylos/plugin/builtin/dataview/DataviewPluginTest.java` (extracción
de metadatos, todas las cláusulas, funciones, escapado HTML, la transformación end-to-end de
la vista previa y que las superficies de editor y vista previa coincidan en la misma consulta).

`DataviewAcceptanceTest.java`, en la misma carpeta, pasa las entradas y los resultados
esperados de los tests oficiales de Dataview (MIT; ver `THIRD-PARTY-NOTICES.md`). Los casos
que aún no pasan están listados por nombre con el trabajo que los arreglará; el banco falla si
falla otro caso o si uno de la lista empieza a pasar.

Los hooks del lado de la aplicación los cubren `PreviewEnhancerTransformTest` y
`EditorBlockRenderSupportTest` en la suite de Maven, y el lado del editor
`editor-web/src/__tests__/block-render.test.js`.
