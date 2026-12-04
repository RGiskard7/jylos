# Bases

Vistas de tus notas como tablas y listas, con filtros, fórmulas, grupos y resúmenes. Escribe la
base en YAML en un bloque ```` ```base ```` o en un archivo `.base`; la vista de lectura y la vista
previa en vivo la dibujan. El formato es el de las bases de Obsidian.

````markdown
```base
filters:
  and:
    - file.hasTag("libro")
formulas:
  por_estrella: "(paginas / nota).round(1)"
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
    name: Lista
    order: [file.name, autor]
```
````

Con varias vistas, unas pestañas pasan de una a otra.

## Filtros

Un filtro es una fórmula que se cumple o no para cada archivo, como `file.hasTag("libro")`,
`file.inFolder("Lecturas")`, `estado != "hecho"` o `file.hasLink(this.file)`. Se combinan bajo
`and`, `or` y `not`. Los `filters` de arriba valen para todas las vistas; los de una vista se
suman a ellos.

## Fórmulas

`formulas` pone nombre a cálculos, que se muestran como `formula.nombre`. Un nombre suelto es una
propiedad de la nota (`precio` es `note.precio`), `file` es el archivo (`file.name`,
`file.mtime`, `file.tags`) y `this` es la nota que muestra la base.

```yaml
formulas:
  total: "precio * cantidad"
  vence_pronto: 'vence < today() + "7d"'
  etiqueta: 'if(hecho, "✔ " + file.name, file.name)'
```

Los textos, números, fechas y listas tienen sus propias funciones: `"hola".title()`,
`(2.567).toFixed(2)`, `fecha.format("D MMMM YYYY")`, `tags.contains("x")`,
`[1, 2, 3].filter(value > 1)`.

## Vistas

| Clave | Hace |
| --- | --- |
| `type` | `table`, `list` o `cards` (tarjetas, con portada: `image`, `imageFit`, `imageAspectRatio`, `cardSize`) |
| `order` | Las propiedades que se muestran, en orden |
| `sort` | `property` y `direction` (`ASC` o `DESC`); manda el primero |
| `groupBy` | Agrupa las filas por una propiedad |
| `limit` | Cuántas filas como mucho |
| `summaries` | Un resumen bajo una columna: `Sum`, `Average`, `Min`, `Max`, `Median`, `Earliest`, `Latest`, `Filled`, `Unique`… |

`properties` pone la cabecera de una columna con `displayName`.

## Archivos de base

Un archivo `.base` guarda una base sola, con el mismo YAML (sin las líneas ```` ``` ````). Se abre
en su pestaña como tablas y listas; el botón «Ver como texto» de la cabecera muestra su YAML para
editarlo. Una nota lo incrusta con `![[Libros.base]]`, o solo una de sus vistas con
`![[Libros.base#Por leer]]`.

Comandos: **Bases: Create base** (crea una base en la carpeta de la nota abierta), **Insert base**
(escribe un bloque en el cursor), **Embed base** (incrusta una de tus bases en el cursor), **Copy
table** (copia la vista como tabla para una hoja de cálculo) y **Change view**. La pestaña vacía
tiene también la ficha **Nueva base**. Con el servidor MCP activo, los agentes pueden ejecutar
una base (`query_base`) y crear una (`create_base`).

Las bóvedas SQLite no tienen archivos `.base`: usa un bloque `base`.

## Editar desde la pestaña

En la pestaña de un archivo `.base`, cada vista tiene una barra para **ordenar**, **filtrar**,
elegir las **propiedades** que muestra y crear una **nueva vista**. Los cambios se escriben en el
archivo y el resto de lo que escribiste queda igual. El lápiz (✎) de una celda o una tarjeta
edita esa propiedad de la nota, como el panel de propiedades.

## Todavía no

Las vistas kanban y mapa (se muestran como tabla).

## Relacionado

- Detalles técnicos: [BASES.md](https://github.com/RGiskard7/jylos/blob/main/docs/es/BASES.md)
- [Dataview](/es/guides/dataview)
- [Plugins](/es/guides/plugins)
