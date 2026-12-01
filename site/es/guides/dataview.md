# Dataview

Consulta los metadatos de tus notas desde dentro de una nota. Escribe un bloque cercado ```` ```dataview ```` y la vista previa lo sustituye por el resultado de la consulta.

````markdown
```dataview
TABLE rating AS "Puntuación", file.mtime AS "Actualizado"
FROM #libro AND -"archivo"
WHERE rating >= 4
SORT rating DESC
LIMIT 10
```
````

Los resultados se renderizan tanto en la vista de lectura como en el Live Preview del editor. Los bloques `dataviewjs` no están soportados.

## Tipos de consulta

| Forma | Resultado |
| --- | --- |
| `TABLE expr, expr AS "Nombre"` | Una tabla, con una columna de enlace implícita al principio |
| `LIST [expr]` | Una lista de enlaces, o de la expresión dada |
| `TASK` | Elementos de checklist, agrupados por su nota, con sus subtareas anidadas |
| `CALENDAR fecha` | Un calendario mensual con un punto en la fecha de cada nota |

`WITHOUT ID` elimina la columna de enlace implícita.

## Fuentes de metadatos

| Fuente | Sintaxis |
| --- | --- |
| Frontmatter YAML | `rating: 5`, `tags: [libro, scifi]` |
| Campo inline (línea propia) | `estado:: leído` |
| Campo inline (entre corchetes) | `… [vencimiento:: 2026-03-01]` |
| Etiquetas | `#libro` en el cuerpo, o un campo `tags` del frontmatter |
| Tareas | `- [ ] texto` / `- [x] texto` |

Los nombres de campo coinciden sin distinguir mayúsculas, y `-`, `_` y espacios son equivalentes. Los valores se tipan automáticamente (números, booleanos, fechas, enlaces, listas).

## Campos `file` implícitos

`file.name` · `file.path` · `file.folder` · `file.link` · `file.size` · `file.ctime` · `file.cday` · `file.mtime` · `file.mday` · `file.tags` · `file.etags` · `file.outlinks` · `file.inlinks` · `file.tasks` · `file.starred` · `file.pinned` · `file.ext` · `file.aliases` · `file.day` · `file.frontmatter`

`this` se refiere a la nota que contiene la consulta, p. ej. `this.file.name`.

## FROM

| Fuente | Selecciona |
| --- | --- |
| `#etiqueta` | Páginas con esa etiqueta (jerárquica) |
| `"carpeta"` | Páginas de esa carpeta |
| `[[Nota]]` | Páginas que enlazan **a** `Nota` |
| `outgoing([[Nota]])` | Páginas a las que `Nota` enlaza |
| `csv("datos/libros.csv")` | Las filas de un fichero CSV de la bóveda |

Combina con `AND` / `OR` (o `&` / `|`), niega con `-` o `NOT`, agrupa con paréntesis. `AND` y `OR` pesan lo mismo y se leen de izquierda a derecha.

## Cláusulas

`WHERE` (repetible), `SORT expr [ASC|DESC]`, `GROUP BY expr [AS nombre]`, `FLATTEN lista AS nombre`, `LIMIT n`.

## Expresiones

Funciones como `map`, `filter`, `reduce`, `sort`, `minby` y `maxby` reciben una función escrita `(x) => …`:

````markdown
```dataview
TABLE map(file.tasks, (t) => t.text) AS "Tareas"
WHERE any(file.tasks, (t) => !t.completed)
```
````

Las fechas y las duraciones se pueden escribir sin comillas: `date(2021-01-14)`, `date(som)` (principio de este mes), `dur(1 week)`. Un nombre de campo puede llevar guion, como `time-played`.

La [guía técnica](https://github.com/RGiskard7/jylos/blob/main/docs/es/DATAVIEW.md) recoge todas las funciones.

## Markdown en los resultados

Un valor con una imagen o una nota incrustada (`portada:: ![[portada.jpg]]`), formato o enlaces se dibuja como en la nota. `embed(file.link)` muestra una nota incrustada en el resultado.

## Consultas inline

Escribe `` `= expresión` `` en prosa para mostrar un valor calculado:

```markdown
Esta nota se llama `= this.file.name` y enlaza a `= length(this.file.outlinks)` otras.
```

Se ven en la vista de lectura y en la vista previa en vivo.

## Notas privadas

Las notas privadas se excluyen del índice por diseño: una consulta se renderiza en una vista previa que puede exportarse o compartirse.

## Relacionado

- Detalles técnicos: [DATAVIEW.md](https://github.com/RGiskard7/jylos/blob/main/docs/DATAVIEW.md)
- [Plugins](/es/guides/plugins)
