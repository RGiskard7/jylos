# Wiki-links

Los wiki-links conectan tus notas en una red, y son lo que alimenta el grafo y el panel de backlinks.

## Crea un enlace

Escribe `[[` en el editor y Jylos te sugiere notas mientras escribes:

- Las tildes y las mayúsculas dan igual (`reunion` encuentra "Reunión"). Salen primero las notas cuyo nombre empieza por lo escrito, luego las que tienen una palabra que empieza así, luego las que lo contienen y por último las que tienen sus letras en orden (`pj` encuentra "Proyecto Jylos").
- Cada nota aparece con su carpeta, también dos con el mismo nombre. Jylos escribe el enlace más corto que nombra la que eliges: su nombre, o su ruta si otra nota se llama igual. Con una `/` se busca por ruta (`personal/reu`).
- También salen los `aliases` de las notas, y se escriben como `[[Nota|alias]]`.
- Tras `#` salen los encabezados de esa nota (`[[Nota#`) o de la nota abierta (`[[#`). Tras `|` no se sugiere nada: el texto que muestra el enlace es tuyo.

Jylos también admite enlaces Markdown internos:

```markdown
[[Mi Nota]]
[etiqueta](mi-nota.md)
```

Haz clic en un enlace en la vista de lectura para abrir la nota de destino.

## Backlinks

El panel derecho lista los enlaces entrantes: cada nota que enlaza a la nota actual, ya sea mediante `[[wiki-links]]` o enlaces Markdown. También los lienzos: un lienzo con una tarjeta de la nota, o con una tarjeta de texto que la enlaza, aparece en la lista con una línea por tarjeta.

## Renombrar y mover

Cuando renombras o mueves una nota, un archivo o una carpeta desde Jylos, Jylos busca los archivos que enlazaban a él y pregunta si actualizarlos: «¿Actualizar los enlaces que llevan a él en 2 archivos?». Si aceptas, cambia:

- los `[[enlaces]]`, las incrustaciones `![[…]]` y los enlaces Markdown de todas las notas, también los de sus propiedades;
- en los lienzos, las tarjetas de archivo, el fondo de los grupos y los enlaces de las tarjetas de texto.

Cada enlace se escribe como estaba: un nombre sigue siendo un nombre si basta para llegar a la nota (si otra nota tiene el mismo nombre, lleva la carpeta), una ruta sigue siendo una ruta, uno relativo (`../Nota.md`) sigue siendo relativo, y `.md` solo aparece si estaba escrito. Se conservan la sección (`#Encabezado`), el texto (`|alias`) y el `!` de las incrustaciones. Solo cambian los enlaces que dejarían de llegar a su archivo; los que están dentro de código no se tocan.

Marca **Recordar la respuesta** para no volver a ver la pregunta. Puedes cambiarlo en **Preferencias › Bóveda › Al renombrar o mover un archivo**: *Preguntar cada vez*, *Siempre* o *Nunca*.

Solo en bóvedas de carpeta. Los cambios hechos fuera de Jylos (en el Finder, con Git o desde otra app) y los de las herramientas `rename_note` y `move_note` del servidor MCP no actualizan los enlaces.

## Resolución

La resolución de wiki-links se comparte entre la vista previa, el grafo y el panel de backlinks a través de un único resolutor (`WikiLinkResolver`), de modo que los tres siempre coinciden en a qué apunta un enlace.

## Transclusión

Incrusta el contenido renderizado de otra nota con `![[Nota]]`, o una sección con `![[Nota#Encabezado]]`. La transclusión está acotada con detección de ciclos para que los embebidos recursivos no puedan quedarse en bucle.

## Enlaces en Kanban y Canvas

- Una tarjeta Kanban puede enlazar a una nota con `[[Título]]` o convertirse en nota.
- Los nodos de Canvas pueden enlazar a notas y conectarse entre sí con aristas.

Consulta [Grafo de conocimiento](/es/guides/knowledge-graph) para visualizar la red que forman estos enlaces.
