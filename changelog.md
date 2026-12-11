# Changelog

## [Unreleased]

- **Lienzos:** el menú de una tarjeta tiene **Traer al frente** y **Enviar al fondo**, para ponerla encima o debajo de las que se le superponen; en un grupo, encima o debajo de los otros grupos, que se dibujan siempre debajo de las tarjetas. Se puede deshacer, y se guarda en el archivo en el orden de las tarjetas, como dice el formato JSON Canvas. Cada opción está desactivada si la tarjeta ya está en ese extremo.
- **Lienzos:** Mayús+1 encaja todas las tarjetas del lienzo en la vista, como el botón **Ajustar al contenido** de la barra, que ahora lo indica. Mientras se escribe en una tarjeta, Mayús+1 escribe «!» como siempre.
- **Renombrar y mover actualiza los enlaces:** al renombrar o mover una nota, un archivo o una carpeta desde Jylos, un aviso dice en cuántos archivos hay enlaces que llevaban a él y ofrece **Actualizar** o **No actualizar**, con **Recordar la respuesta**. Al actualizar cambian:
  - los `[[enlaces]]`, las incrustaciones `![[…]]` y los enlaces Markdown de todas las notas, también los de las propiedades;
  - en los lienzos, las tarjetas de archivo, el fondo de los grupos y los enlaces de las tarjetas de texto.

  Cada enlace conserva su forma: nombre, ruta o ruta relativa, con `.md` solo si lo llevaba, y con su sección, su texto y su `!`. Solo cambian los enlaces que dejarían de llegar a su archivo; los de dentro de código no se tocan. El ajuste está en **Preferencias › Bóveda › Al renombrar o mover un archivo** (*Preguntar cada vez*, *Siempre* o *Nunca*). Solo en bóvedas de carpeta; los cambios hechos fuera de Jylos y los de `rename_note` y `move_note` del servidor MCP no actualizan los enlaces.
- **Lienzos en los enlaces entrantes y el grafo:** un lienzo con una tarjeta de una nota, o con una tarjeta de texto que la enlaza, aparece en sus enlaces entrantes, con una línea por tarjeta, y en el grafo unido a ella. Antes los lienzos no contaban como origen de ningún enlace.
- **Lienzos:** un lienzo se abre donde se dejó, con el mismo zoom: al volver a él después de abrir otro lienzo y también al volver a abrir la app. Antes volvía a encajar todas sus tarjetas en la vista. Se guarda en los datos de Jylos de este ordenador, no en el archivo `.canvas`, y sigue al lienzo si se renombra o se mueve, él o su carpeta, desde Jylos.
- **Corregido:** al abrir un lienzo con tarjetas o grupos a la izquierda o por encima del origen (como suelen tener los lienzos hechos en otras apps), el encaje inicial, Mayús+1 y el botón **Ajustar al contenido** los dejaban en parte fuera de la vista, y la etiqueta de un grupo salía cortada. Ahora entran todas las tarjetas, centradas.
- **Corregido:** en la vista previa en vivo, las imágenes de una nota incrustada (`![[Otra nota]]`) no se veían; ahora se ven, ajustadas al ancho, como en la vista de lectura.
- **Corregido:** después de renombrar una carpeta, la lista de todas las notas de la bóveda seguía con su nombre anterior, y sus notas faltaban hasta volver a cargarla. Mover una carpeta ya lo hacía bien.

- **Lienzos:** tres acciones nuevas:
  - **Convertir en nota**, en el menú de una tarjeta de texto: crea una nota con su texto junto al lienzo, con el nombre que se elija (se propone su primera línea), y la tarjeta pasa a mostrar esa nota sin moverse ni perder sus conexiones ni su color. Si el nombre ya existe, la nota nueva lleva un número;
  - **Exportar como imagen**, en el botón **Más** (⋯) de la barra: guarda el lienzo como PNG. Antes pregunta si se exporta todo el lienzo o lo que se ve, el tamaño (de 1× a 4×; para lo que se ve, 1× es como se ve en pantalla) y si se oculta el texto (cada línea se convierte en una barra de su largo, y las páginas web y las de PDF no salen). Dice cuántos píxeles tendrá la imagen, y si pasaría de 16384 por lado o de 32 megapíxeles la hace más pequeña y lo avisa. Los botones **Cargar página** y los puntos de conexión no salen en la imagen;
  - **Saltar a un grupo**, en el mismo botón: lleva el lienzo hasta el grupo elegido y lo encaja en la vista.
- **Lienzos en notas:** `![[Tablero.canvas]]` muestra un dibujo del lienzo (sus grupos, con su imagen de fondo, tarjetas, conexiones, flechas y colores) a todo el ancho de la nota, en la vista de lectura y en la vista previa en vivo. Las tarjetas son opacas, como en el lienzo, para que su texto se lea sobre el fondo de un grupo. Antes la vista previa en vivo mostraba el JSON del archivo. Un lienzo vacío, que no existe o privado muestra un aviso, y nada de lo que contiene un lienzo privado.
- **Lienzos:** las tarjetas de otros archivos muestran lo que contienen, no solo su nombre:
  - una tarjeta de otro lienzo muestra un dibujo de él, encajado en la tarjeta, con sus grupos, tarjetas, conexiones y colores;
  - una tarjeta de PDF muestra su primera página y cuántas páginas tiene;
  - una tarjeta de enlace tiene el botón **Cargar página**, que muestra la página web dentro de la tarjeta. Abrir un lienzo no conecta con ninguna web: la página se carga solo cuando se pide, y sigue cargada mientras se edita el lienzo.
- **Lienzos:** un lienzo muestra ahora todo lo que dice su archivo (formato JSON Canvas 1.0):
  - cada conexión lleva las flechas que dice: sin flechas, con una al final (como hasta ahora) o con una en cada punta. Antes todas tenían una al final. El menú de una conexión tiene **Dirección**: sin flechas, en un sentido o en los dos sentidos;
  - una tarjeta de nota que apunta a una sección (`#Encabezado`) o a un bloque (`#^id`) muestra solo esa parte, con el nombre de la sección junto al de la nota. Antes mostraba la nota entera;
  - un grupo con imagen de fondo la muestra como dice el archivo: llenando el grupo (`cover`), entera (`ratio`) o en mosaico (`repeat`).

  Con el servidor MCP, `add_to_canvas` y `create_canvas` aceptan la sección de una tarjeta de nota (`subpath`), el fondo de un grupo (`background`, `backgroundStyle`) y las flechas de una conexión (`fromEnd`, `toEnd`); `read_canvas` los devuelve, y la guía de lienzos los explica.
- **Actualizar desde la app:** el diálogo antes de descargar ya no muestra todas las novedades de la versión, que ocupaban toda la pantalla; enlaza con la página de la versión en GitHub. Su texto se ajusta al ancho del diálogo en lugar de salirse.
- **Bases:** plugin nuevo, activado de serie. Un bloque ```` ```base ```` con una base en YAML se dibuja en la vista de lectura y en la vista previa en vivo como tablas y listas de las notas de la bóveda. El formato es el de las bases de Obsidian:
  - filtros con `and`, `or` y `not`, para toda la base o para una vista, como `file.hasTag("libro")`, `file.inFolder("Lecturas")`, `estado != "hecho"` o `file.hasLink(this.file)`;
  - fórmulas con nombre (`formula.total`), con operadores, fechas y duraciones (`today() + "7d"`) y las funciones de textos, números, fechas, listas, enlaces y archivos (`"hola".title()`, `(2.5).round()`, `fecha.format("D MMMM YYYY")`, `[1, 2, 3].filter(value > 1)`);
  - vistas de tabla y de lista, con orden, agrupación, límite y resúmenes (`Sum`, `Average`, `Median`, `Earliest`… o los de la propia base) bajo cada columna. Con varias vistas, unas pestañas pasan de una a otra;
  - `this` es la nota que muestra la base, y un error se muestra en un recuadro con el motivo en lugar de la vista.

  - **Archivos `.base`:** la bóveda los lista con su icono y se abren en su pestaña con sus vistas; la pestaña elegida se recuerda mientras la app sigue abierta. El botón «Ver como texto» muestra el YAML para editarlo en modo fuente, y se guarda tal cual, sin frontmatter. Una nota incrusta una base con `![[Libros.base]]`, o una sola vista con `![[Libros.base#Por leer]]`, en la vista de lectura y en la vista previa en vivo. Las bóvedas SQLite no tienen archivos `.base`: ahí se usa el bloque.
  - Comandos: *Bases: Create base*, *Insert base* (escribe un bloque en el cursor), *Embed base*, *Copy table* (copia la vista como texto con tabuladores, para una hoja de cálculo) y *Change view*.

  - **Vista de tarjetas** (`type: cards`): una cuadrícula con una tarjeta por archivo y una portada tomada de una propiedad (una imagen de la bóveda, una dirección web o un color), con el ancho, la forma y el encaje que dice la base (`cardSize`, `imageAspectRatio`, `imageFit`).
  - **Editar desde la pestaña de la base:** cada vista tiene una barra para ordenar, filtrar, elegir las propiedades que muestra y crear una vista nueva. Lo elegido se escribe en el `.base` y el resto del texto queda como estaba, con sus comentarios. El lápiz de una celda o una tarjeta edita esa propiedad de la nota, como el panel de propiedades.

  - Si la bóveda tiene algún archivo `.base`, Bases lee la bóveda en segundo plano al arrancar: la primera base que se abre ya no espera a leerla (con 3000 notas eran de 2 a 4 segundos la primera vez). Además, leer las propiedades de las notas cuesta menos: ya no se escriben como YAML para volver a leerlas (con 3000 notas, el índice pasa de unos 580 a unos 350 ms tras reiniciar).
  - **Nueva base** en la pestaña vacía (una pestaña nueva, o sin nota abierta), junto a nueva nota, nuevo lienzo, ir a archivo, grafo y Kanban.

  Ver `docs/BASES.md`.
- **Corregido:** al cambiar una propiedad de una nota (desde el panel de propiedades, una base o un plugin), Jylos volvía a escribir el bloque de propiedades entero: se perdían los comentarios y las comillas, `tags: [a, b]` pasaba a escribirse una etiqueta por línea y las listas cambiaban de sangría. Ahora solo se escribe la propiedad que cambia; las demás quedan como estaban, con sus comentarios y sus saltos de línea. Una lista escrita en una línea sigue en una línea, una propiedad nueva va al final y una que se quita se va con sus líneas.
- Para plugins: `getNoteService().properties(nota)` da todas las propiedades de una nota, por clave y en su orden, sin leer el archivo.
- **Guías de formatos para agentes (MCP):** el servidor MCP ofrece como recursos una guía de la sintaxis de las notas (`jylos://guides/notes`: propiedades, enlaces, incrustaciones, etiquetas, callouts…), otra del formato de los lienzos (`jylos://guides/canvas`) y, con Bases activo, otra del de las bases (`jylos://guides/bases`), para que un agente escriba notas, lienzos y bases que se lean bien. Las herramientas que escriben esos formatos y las instrucciones del servidor remiten a ellas.
- **Lienzos para agentes (MCP):** con el servidor MCP activo, un agente puede leer un lienzo (`read_canvas`), crear uno (`create_canvas`), añadirle tarjetas y conexiones (`add_to_canvas`, colocando debajo de lo que hay las tarjetas sin posición), cambiar una tarjeta (`update_canvas_node`) y quitar tarjetas y conexiones (`remove_from_canvas`). El resto del archivo queda como estaba, también lo que Jylos no conoce; una llamada con un error no escribe nada; un lienzo privado no se lee ni se cambia, y el lienzo abierto en la app muestra el cambio al momento.
- **Bases para agentes (MCP):** con el servidor MCP activo, un agente puede ejecutar una base y leer las filas de una vista como datos (`query_base`, por el archivo `.base` o por su YAML, sin notas privadas) y crear una base a partir de su YAML (`create_base`, que comprueba el YAML antes de escribir, nunca escribe encima de un archivo y solo en una carpeta que existe).
- Para plugins: `registerMcpResource(dirección, nombre, descripción, tipo, contenido)` ofrece a los agentes un recurso (una guía, por ejemplo) que el servidor MCP sirve junto a los suyos; se añade, se sustituye o se quita mientras el servidor funciona, y se quita al desactivar el plugin.
- Para plugins: `registerMcpTool(nombre, descripción, esquema, pistas, handler)` ofrece a los agentes una herramienta que el servidor MCP atiende junto a las suyas, sin que un plugin vea el código del otro; se añade, se sustituye o se quita mientras el servidor funciona, y se quita al desactivar el plugin. Las pistas (`McpToolHints`) le dicen al cliente si la herramienta solo lee, si quita o sobrescribe contenido y si repetirla no cambia nada más; `docs/PLUGINS.md` explica lo que tiene que cuidar la herramienta de un plugin (notas privadas, la bóveda, avisar a la app de lo que cambió y el hilo del servidor).
- Para plugins: `registerNewTabAction(id, etiqueta, icono, acción)` pone una ficha en la pestaña vacía, después de las de la app; se quita al desactivar el plugin. Las fichas de la pestaña vacía van en filas parejas: con cinco, cinco en fila, tres y dos, dos por fila o una.
- Para plugins: `registerFileView(extensión, renderer)` dibuja un tipo de archivo de la bóveda que no es una nota en su pestaña y donde una nota lo incrusta; `getOpenNote()` da la nota abierta en el editor e `insertText(texto)` escribe en su cursor. Ver `docs/PLUGINS.md`.

## [2.8.0] - 2026-12-01

- **Identidad visual propia:** una guía, en `docs/BRAND.md`, fija los colores de la marca y de la app, la tipografía, los iconos, la forma, el uso del logo y cómo llevarlo a una app móvil. La app la sigue:
  - el tema oscuro es grafito, un gris casi neutro con un tinte frío, con el índigo claro como acento (enlaces, iconos, botones) y todos los textos con el contraste que pide WCAG AA;
  - el editor, la vista de lectura y el grafo toman los colores del tema claro u oscuro, como ya hacían con un tema externo: un solo juego de colores en toda la ventana. Los enlaces y las etiquetas van en el acento; los encabezados y el código en línea, en el color del texto; el resaltado es igual en el editor, la lectura y la barra de formato. El cuadro que aparece al arrancar también toma los colores del tema;
  - las etiquetas del grafo son cian, y nada de la interfaz es violeta: la carpeta *Todas las notas*, el icono de los lienzos (con iconos de colores) y el acento que propone Preferencias pasan al índigo o al cian.
  - **Corregido:** con un acento elegido en Preferencias, el texto de los botones y de las filas seleccionadas sale en blanco o en oscuro, lo que se lea mejor sobre ese acento; antes era siempre blanco, y sobre un acento claro casi no se veía.
  - **Corregido:** la cabecera de la Vista de Grafo era más alta que las de los paneles laterales y de otro tono; ahora es como la del editor, a la misma altura y con el mismo fondo, y su línea inferior sigue la de los paneles. La barra de las imágenes y la de los PDF, bajo la cabecera, miden lo mismo. Con el texto de las notas a 16 o más, la cabecera del editor (notas, tableros, lienzos, imágenes y PDF) quedaba un píxel más alta que la de los paneles laterales; ahora mide siempre lo mismo, y el título crece con el texto hasta un máximo de 20 px.
  - **Corregido:** en el tema claro, el texto más tenue salía en un gris neutro que no llegaba al contraste AA; ahora es el de la guía. El código en línea de las tarjetas de los lienzos iba en magenta y ahora va en el color del texto. Al elegir el color de una columna de Kanban, el selector propone el índigo en lugar de un violeta. La web que genera Publish toma los colores de Jylos: fondo grafito en oscuro, acento índigo, y en su grafo notas en gris, etiquetas en cian y el índigo al pasar por encima, en lugar de gris neutro, naranja y violeta.
  - En la vista previa en vivo, las viñetas de las listas van en gris (el texto secundario) en lugar del acento. Las tablas de Dataview toman los colores del tema: bordes, cabecera y texto secundario.
  - Para plugins: el editor y la vista de lectura dan los colores del tema como variables CSS (`--jylos-accent`, `--jylos-muted`, `--jylos-border`, `--jylos-panel`); ver `docs/PLUGINS.md`.
  - **Corregido:** el icono del cuadro de arranque y de Acerca de se veía borroso en pantallas Retina: se cargaba a 72 píxeles y la pantalla lo estiraba; ahora tiene los píxeles que pide la pantalla.
  - Icono nuevo: la J en constelación con un degradado de menta a índigo sobre azul noche, con caras sombreadas, reflejos en un índigo que tira a violeta y nodos con brillo y un borde claro y fino, en la app, los instaladores, la web y el banner. Su fuente es `icons/app-icon.svg`.
  - Para temas: con un tema externo, el código en línea de la vista de lectura va en el color del texto en lugar del acento. La plantilla de temas (`themes/_template`) usa el acento de Jylos.
- **Corregido:** en la vista de lectura, la **negrita**, los encabezados, las cabeceras de las tablas y los títulos de las notas incrustadas salían con el grosor normal, porque la fuente del sistema no tiene el grosor que se pedía (600) y lo dibujaba normal; ahora salen en negrita, como en el editor.
- **Dataview: funciones y más sintaxis.**
  - `(x) => …` es una función, para `map`, `filter`, `reduce`, `sort`, `minby`, `maxby` y para `any`, `all` y `none` (por ejemplo, `any(file.tasks, (t) => !t.completed)`).
  - Nuevas `list`, `array` y `object`. `any`, `all` y `none` aceptan también varios valores sueltos.
  - Las fechas y las duraciones se pueden escribir sin comillas: `date(2021-01-14)`, `date(2021-01-14T09:30)`, `date(2021-01)` o `dur(1 week)`. `date(…)` acepta además `som`, `eom`, `sow`, `eow`, `soy` y `eoy` (principio y final de este mes, esta semana y este año). Una fecha da sus partes: `.year`, `.month`, `.day`, `.hour` y las demás.
  - `&` y `|` sirven como `and` y `or`, también en `FROM`, que admite etiquetas con emojis.
  - Un nombre de campo puede llevar guion o emojis: `time-played` es un solo campo y `time - played`, con espacios, una resta. **Cambia:** una resta sin espacios entre dos nombres, como `precio-descuento`, pasa a leerse como un campo; con espacios sigue restando.
  - Un texto por un número se repite, y `"texto"[0]` da su primer carácter.
  - La cabecera de una columna calculada es lo que se escribió (`length(file.tasks)`) en lugar de «value».
  - **Corregido:** en un texto, la barra invertida delante de una letra desaparecía, así que `"\d+"` buscaba `d+` y no cifras. Ahora se queda, y solo escapa una comilla o a sí misma; por eso `"\n"` ya no es un salto de línea.
  - **Cambia:** `and` y `or` pesan lo mismo y se leen de izquierda a derecha, como define Dataview: `a or b and c` es `(a or b) and c`. Antes `and` iba primero. Para otra cosa hay que usar paréntesis.
- **Dataview: imágenes, notas incrustadas y formato en los resultados.** Un valor con una imagen o una nota incrustada (`portada:: ![[portada.jpg]]`), negrita, enlaces o etiquetas se dibuja como en la nota, con el aspecto de la vista de lectura; antes salía su texto tal cual. `embed(enlace)` muestra una nota incrustada, y `![[Nota]]` en una consulta es un enlace incrustado. El HTML escrito en un valor sigue saliendo como texto.
- **Dataview: las consultas en línea `` `= expresión` `` se ven también en la vista previa en vivo,** y vuelve a salir el código al poner el cursor encima. Antes solo se veían en la vista de lectura.
- **Corregido en Dataview:** `regextest(patrón, texto)` y `regexmatch(patrón, texto)` tomaban los argumentos al revés y daban el resultado contrario a lo que dice la documentación de Dataview; ahora van en ese orden y `regexmatch` exige que coincida todo el texto salvo que el patrón lleve `^` o `$`. `startswith` y `endswith` distinguen mayúsculas. `truncate` añade `...` (o el sufijo indicado) solo cuando corta el texto. `sum` de una lista vacía es nulo y suma textos uniéndolos. Estas funciones aceptan también listas y dan una lista de resultados.
- **Dataview: el resto de funciones, duraciones y CSV.**
  - Funciones nuevas: `display`, `meta`, `hash` (da el mismo número que Dataview), `containsword`, `substring`, `padleft`, `padright`, `slice`, `firstvalue`, `extract`, `ldefault`, `product`, `currencyformat`, `localtime` y `durationformat`. `date(texto, "MM/dd/yyyy")` lee una fecha en ese formato (`"x"` y `"X"`, milisegundos y segundos). `split` recibe una expresión regular y un límite, y `flat` una profundidad. `number("17 años")` da 17.
  - Campos `file.ext`, `file.aliases`, `file.day` (la propiedad `date`, o una fecha en el nombre) y `file.frontmatter`.
  - Una duración conserva sus unidades y se suma por calendario: el 31 de enero más un mes es el 28 de febrero. Restar dos fechas da una duración con sus partes (`.years`, `.days`…), que se lee en palabras («2 days, 6 minutes»). Un número junto a una fecha, o comparado con una duración, sigue contando días.
  - Los enlaces a un encabezado o a un bloque (`[[Nota#Encabezado]]`, `[[Nota#^bloque]]`) lo conservan, abren ahí y no son iguales al enlace a la nota entera; `\|` es una barra dentro del nombre.
  - `FROM csv("datos/libros.csv")` consulta las filas de un CSV de la bóveda.
  - **Cambia:** `contains` distingue mayúsculas en un texto, como en Dataview (`icontains` no), y mira dentro de los elementos de una lista. `lower`, `upper`, `replace`, `default` y `number` aplicados a una lista dan una lista.
- **Dataview: listas y tareas con su jerarquía.**
  - `TASK` muestra las subtareas y notas anidadas bajo su tarea, y una subtarea que también cumple la consulta no se repite.
  - Cada tarea tiene `children`, `parent`, `fullyCompleted` (ella y todas sus subtareas hechas), `checked`, `section` (el encabezado bajo el que está), `tags`, `outlinks`, `blockId` y `annotated`.
  - Los emojis de fecha son campos: 📅 `due`, ✅ `completion`, ➕ `created`, 🛫 `start` y ⏳ `scheduled`.
  - `file.lists` tiene todos los elementos de lista de una nota, tareas incluidas.
  - Un campo entre corchetes puede llevar corchetes (`[clave:: [valor]]`). Los nombres de campo admiten cualquier alfabeto y emojis, y se les quita la puntuación (`Fecha límite.` es `fecha-límite`).
  - En las propiedades, `tag: a b` son dos etiquetas.
  - **Cambia:** un valor con comas solo es una lista si cada parte es un valor (número, texto entre comillas, fecha, enlace…), como en Dataview: `ciudad:: Madrid, España` es un texto y `números:: 1, 2, 3` una lista. Un campo vacío es nulo.
- **Dataview: las tareas de una consulta `TASK` se pueden marcar.** Su casilla marca o desmarca la tarea en su nota, en la vista de lectura y en la vista previa en vivo. Solo cambia el carácter entre los corchetes, y solo si esa línea sigue siendo la tarea; si la nota ha cambiado, no se toca y se avisa. Una nota abierta con cambios sin guardar se conserva con un aviso.
- **Dataview: consulta `CALENDAR`.** `CALENDAR fecha FROM …` dibuja un calendario mensual con un punto en el día de cada nota, enlazado a ella, en la vista de lectura y en la vista previa en vivo. Se abre en el mes actual y las flechas pasan a los otros meses con notas; la semana empieza en lunes, como en el plugin Calendario.
- Para plugins: `PluginContext.renderMarkdown(markdown, nota, oscuro)` da el HTML que dibuja la vista de lectura para un trozo de Markdown escrito en una nota (enlaces, incrustaciones e imágenes resueltos desde ella), y `registerEditorInlineRenderer(prefijo, renderer)` dibuja en la vista previa en vivo el código en línea que empieza por ese prefijo. Un `EditorBlockRenderer` puede saber si el editor está en oscuro con `render(nota, código, oscuro)`. Ver `docs/PLUGINS.md`.
- Para plugins: `registerActionHandler(acción, manejador)` y `actionLink(acción, parámetros)` hacen que un elemento de lo que dibuja un plugin (una casilla, un botón) se pueda pulsar en la vista de lectura y en la vista previa en vivo. `NoteEvents.ExternalNoteChangesEvent` dice qué notas cambiaron con `getCreated()`, `getChanged()`, `getDeleted()` y `getRenamed()`. Ver `docs/PLUGINS.md`.
- Para plugins: un bloque con `data-jylos-interactive` gestiona sus propios controles (etiquetas, botones, casillas) en la vista previa en vivo sin que el cursor entre en él.

## [2.7.0] - 2026-11-25

- **Panel derecho con pestañas:** arriba, una fila de pestañas con icono, una por vista, alineada con la cabecera del editor; al pulsar una, el panel muestra solo esa vista, con su propio scroll. Si las pestañas no caben, la fila se desplaza en horizontal con la rueda. Las vistas son *Enlaces entrantes* (menciones con enlace y sin enlace), *Enlaces salientes* y las de los plugins: cada panel de plugin, como *Esquema* o *Calendario*, es una pestaña más en lugar de una sección apilada. La vista elegida se recuerda para la próxima vez, también la de un plugin. Los enlaces solo se calculan mientras una de sus vistas está a la vista.
  - Las fechas de creación y modificación de una nota, que estaban en *Información de nota*, aparecen al dejar el puntero sobre su pestaña, junto con su ruta.
  - El número de nodos y conexiones del grafo está ahora arriba del panel de ajustes del grafo.
  - Las pestañas se reordenan arrastrándolas. Su menú (clic derecho) cierra una vista y lista todas, para volver a abrir una cerrada. El orden y las vistas cerradas se recuerdan.
  - *Enlaces entrantes* tiene botones para colapsar los resultados (solo las notas), mostrar la línea entera de cada enlace, cambiar el orden (por nombre o por fecha de modificación o de creación) y filtrar por nombre o texto. *Enlaces salientes* se ordena y se filtra por nombre.
  - Comandos *Mostrar enlaces entrantes* y *Mostrar enlaces salientes* en la paleta: abren el panel en esa vista.
  - El panel se divide en grupos, uno encima de otro: *Dividir abajo* en el menú de una pestaña pone su vista en un grupo propio debajo, con su fila de pestañas, y así se ven a la vez, por ejemplo, el Esquema y los enlaces entrantes. Al arrastrar una pestaña se marca dónde va a caer, y se mueve al soltarla: en una fila de pestañas, entre dos de ellas; en la parte de arriba o de abajo de un grupo, a un grupo nuevo encima o debajo de él; en su centro, al final de ese grupo. Soltada fuera del panel, no se mueve. El menú de una pestaña tiene también *Mover al grupo de arriba* y *Mover al grupo de abajo* cuando hay un grupo en esa dirección; un grupo que se queda sin vistas desaparece, y una vista que se vuelve a abrir regresa a su grupo. La línea entre grupos se arrastra para cambiar su altura. Los grupos, la vista elegida en cada uno y su altura se recuerdan.
  - *Fijar una copia a «Nota»*, en el menú de la pestaña de *Enlaces entrantes* o *Enlaces salientes*, abre debajo, en un grupo propio, una copia de esa vista que sigue mostrando los enlaces de esa nota aunque se abra otra; la original sigue a la nota abierta. Su pestaña lleva una chincheta y encima de la vista dice a qué nota está fijada (al pulsarlo se abre la nota). Sigue a la nota si se renombra, dice si ya no se encuentra y se recuerda para la próxima vez; al cerrarla desaparece.
- **Esquema más legible:** cada encabezado se ve con su formato, sin las marcas: negrita, cursiva, `código`, ==resaltado==, tachado y los enlaces por su texto (`**algo**` se ve como **algo**, no con los asteriscos). Todos los niveles tienen el mismo tamaño y peso, sin negrita, y cada encabezado va sangrado bajo el anterior de nivel superior, aunque falte un nivel intermedio.
  - **Corregido:** una línea que empieza por `#` dentro de un bloque de código (un comentario de bash, por ejemplo) ya no aparece como encabezado, y los `#` de cierre (`## Título ##`) ya no se muestran.
  - **Corregido:** con la vista de lectura abierta, pulsar el segundo de dos encabezados iguales, o uno con enlaces o formato, ya lleva a ese encabezado.
  - **Corregido:** la sangría por nivel no se aplicaba: el estilo del tema la anulaba.
  - **Corregido:** al cerrar la nota, o con el grafo o una pestaña nueva delante, el Esquema, *Enlaces entrantes*, *Enlaces salientes* y el recuento de palabras y caracteres de la barra de estado seguían mostrando la nota anterior. Ahora quedan vacíos, y al volver a la nota vuelven a ser los suyos.
  - **Corregido:** al abrir Jylos, *Esquema* decía «No se han encontrado encabezados» hasta abrir otra nota. Los plugins que siguen a la nota abierta (Esquema, Tiempo de lectura, Recuento de palabras) se enteran de cuál es al arrancar y al activarlos.
  - Para plugins: `NoteAnchors` (los encabezados de una nota, fuera del código) e `InlineMarkdown` (una línea de Markdown como el texto que muestra, pieza a pieza con su formato) forman parte de la API.
- **Pestañas fijadas:** el menú de una pestaña (clic derecho) la fija. Las fijadas van primero, muestran una chincheta en lugar de la × (un clic la desfija) y conservan lo que muestran: lo que se abre desde una va a una pestaña nueva. *Cerrar las demás*, nueva en ese menú, las respeta. Se guardan con la sesión y con cada espacio de trabajo.
- **Página de inicio:** una nota o un lienzo de la bóveda (Preferencias > Bóveda) que se abre con la casa de la barra superior (Cmd/Ctrl o clic central: en una pestaña nueva), el menú Ver o la paleta de comandos. La casa y su entrada del menú solo aparecen si la bóveda tiene página de inicio; sin ella, todo queda como antes.
- **Qué se abre con la bóveda:** en Preferencias > Bóveda > *Al abrir la bóveda* se elige qué pestañas de la última vez vuelven (todas, como hasta ahora, o solo las fijadas) y qué queda delante: la pestaña que estaba activa, una pestaña nueva, la página de inicio o la nota diaria de hoy.
- **Rutas sugeridas en Preferencias > Bóveda:** al escribir en la página de inicio, la carpeta de plantillas, la carpeta y la plantilla de las notas diarias, la carpeta de notas nuevas o la plantilla de una carpeta, una lista bajo el campo propone las notas, lienzos o carpetas de la bóveda que coinciden, la mejor primero. Las flechas recorren la lista, Enter o Tab elige y Escape la cierra sin cerrar Preferencias; se puede seguir escribiendo una ruta que no esté en la lista.
- **Cabeceras más compactas:** la cabecera del editor (título, ruta y botones), la del panel lateral y la de la lista de notas tienen menos margen arriba y abajo, y siguen igual de altas para que sus líneas inferiores coincidan, en el diseño Explorador y en los clásicos. La fila del filtro bajo la cabecera del panel lateral también es más compacta.
- **Imágenes:**
  - `![[foto.png]]` encuentra la imagen por su nombre aunque esté en otra carpeta: primero la de la carpeta de la nota y, si no, la de ruta más corta de la bóveda. Vale en el editor, la vista de lectura, las miniaturas de Kanban y al exportar a HTML y a PDF, y nunca se lee una imagen de fuera de la bóveda;
  - la vista de lectura dibuja `![[foto.png]]` como imagen; antes lo mostraba como una nota incrustada que no existía;
  - el tamaño tras la barra: `![[foto.png|300]]` a 300 px de ancho, `![[foto.png|300x100]]` con ancho y alto, y `![texto|200](foto.png)` igual en Markdown.
- **Grupos de color del grafo:** una consulta con comillas (`path:"30 Recursos"`, `file:"Mi nota"`) ya colorea sus notas; antes no coloreaba ninguna.
- **Dataview:**
  - `LIST campo` muestra cada nota enlazada y su valor («Dune: Frank Herbert»); `LIST WITHOUT ID campo`, solo el valor.
  - **Corregido:** `file.mtime` y `file.ctime` de una nota sin las propiedades `modified` o `created` salían vacíos; ahora son las fechas del fichero.
- **Propiedades `author`, `status` y `source_url`:** en una bóveda de carpetas son propiedades como cualquier otra. El panel de propiedades las muestra y permite editarlas y quitarlas, y Dataview las lee (`TABLE author, status`, `WHERE status = "leyendo"`); antes Jylos las guardaba aparte y no aparecían en ninguno de los dos.
- **Arranque y grafo más rápidos en bóvedas grandes o en iCloud:** Jylos guarda, fuera de la bóveda, lo que necesita de cada nota (propiedades, vista previa, etiquetas y enlaces) junto con su fecha y tamaño. Al abrir la bóveda solo lee las notas nuevas o cambiadas; una nota sin cambios no se lee, así que iCloud no descarga la bóveda entera. El grafo, Insights, la búsqueda por enlaces y Dataview salen de esa caché en lugar de leer todas las notas otra vez.
- **Etiquetas:** una `#etiqueta` necesita al menos un carácter que no sea número: `#1984` ya no es etiqueta (en la lectura, el editor, el panel de etiquetas ni la búsqueda), y `#y1984` o `#2024-review` sí. Dataview encuentra las etiquetas con la misma regla que la app: `#canción` entera, y ya no toma como etiqueta el `#ancla` de un enlace, el `#frag` de una URL ni una etiqueta dentro de código.
  - **Corregido:** las `#etiquetas` escritas más allá del principio de una nota (los primeros 900 caracteres) no aparecían en el panel de etiquetas, en `tag:`, en el grafo ni en Insights.
  - **Corregido:** en una bóveda de carpetas, una nota creada con su texto ya escrito (desde un cliente MCP, por ejemplo) no tenía las `#etiquetas` de ese texto hasta editarla: no salían en el panel de etiquetas ni al filtrar por ellas. Ahora las tiene desde que se crea.
- **Jylos detecta por sí solo los cambios hechos fuera de la app:** en una bóveda de carpetas, una nota creada, editada, renombrada o borrada con Jylos abierto (desde el móvil con iCloud, desde Obsidian o desde otra app) aparece en la lista, el árbol, las etiquetas, el grafo y Dataview sin pulsar *Actualizar*. Solo se leen los ficheros que cambiaron. La nota abierta se recarga si no tiene cambios sin guardar; si los tiene, se conserva y al guardar se pregunta qué hacer, como hasta ahora. Una nota movida o renombrada fuera conserva su pestaña, que pasa a la ruta nueva, y el editor la sigue con lo que no se haya guardado. El guardado automático ya no vuelve a crear una nota que se borró o movió fuera; el guardado manual sí, para no perder lo escrito. Los guardados de Jylos no cuentan como cambios externos, y una nota guardada en Jylos ya no se vuelve a leer en el siguiente arranque.
- **Corregido:** en macOS, una tecla muerta pulsada varias veces seguidas, como el acento grave ` en un teclado español, dejaba de escribir tras las primeras pulsaciones, en el editor y en cualquier campo de texto (título, búsqueda, filtros, diálogos): no se podía abrir ni cerrar un bloque de código con ```. Ahora cada pulsación escribe su marca, como en cualquier otra app. Lo mismo vale para el acento agudo, el circunflejo, la diéresis y la tilde, y para el apóstrofo y las comillas en distribuciones como «U.S. International».
- **Corregido:** al abrir otra nota en la misma pestaña, el editor (modo fuente o vista previa en vivo) la mostraba a la altura a la que estaba la anterior, por ejemplo abajo del todo. Ahora una nota abierta empieza arriba, con el cursor al principio. Al ir atrás o adelante, o al volver a una pestaña, cada nota aparece donde se dejó, en el editor y en la vista de lectura, con la misma selección. Si se visita la misma nota dos veces, cada paso del historial recuerda su propia posición.
- **Corregido:** en el editor, ir a un encabezado (un enlace `[[Nota#Encabezado]]` o un clic en el Esquema) lo dejaba donde apenas se veía, en el borde de abajo si venía de más arriba. Ahora queda arriba, como en la vista de lectura.
- **Corregido:** en una bóveda de carpetas, una nota sin fechas en sus propiedades no tenía fechas al abrirla; ahora tiene las de su fichero, como al listar la bóveda y en Dataview.
- **Corregido, copia de seguridad (plugin Auto Backup):** en una bóveda de carpetas, las notas se guardaban recortadas a sus primeros 900 caracteres, sin sus propiedades, y dos notas con el mismo título en carpetas distintas se pisaban. Ahora la copia guarda cada fichero tal cual en su misma ruta y con su fecha de modificación (notas enteras, adjuntos, lienzos y notas privadas aún cifradas), con la carpeta `.jylos`, necesaria para descifrar las notas privadas al restaurar. Con almacenamiento SQLite, cada nota se escribe entera con sus propiedades, sin pisar títulos repetidos, y las privadas quedan solo en la copia de la base de datos, cifradas. La copia busca la base de datos donde la guarda Jylos, en lugar de una ruta relativa que en la app instalada no la encontraba, y el resumen de la copia completa dice si la base de datos se incluyó de verdad. La copia se hace en segundo plano.
- **Corregido:** lo que hace un cliente MCP (crear, editar, renombrar, mover, borrar o restaurar notas, crear o borrar carpetas, poner, quitar o renombrar etiquetas) no se veía en la app hasta pulsar *Actualizar*, y en el diseño Explorador no había forma de verlo. Ahora aparece al momento en el explorador, la lista de notas, las etiquetas y el grafo, con una bóveda de carpetas o con la base de datos, y la nota abierta en el editor se recarga, sigue a su nuevo nombre o, si tiene cambios sin guardar, se conserva con un aviso, como con un cambio hecho fuera de la app. Muchos cambios seguidos (un agente guardando decenas de notas) se muestran de una vez, cuando paran, sin reconstruir las listas por cada nota. Para plugins: `NoteEvents.ExternalNoteChangesEvent` dice a la app qué notas se crearon, cambiaron, movieron o borraron sin pasar por sus vistas.
- **Corregido, importar una bóveda:** la opción se llama ahora *Importar bóveda…* (antes, *Importar bóveda de Obsidian…*), porque sirve para cualquier carpeta de notas Markdown, venga de Obsidian, de Jylos o de otra app. Importar la misma bóveda dos veces lo duplicaba todo (cada carpeta y cada nota aparecían dos veces, y los enlaces a esas notas llevaban solo a una de las copias). Ahora se importa solo lo que no está: una carpeta que ya existe en el mismo sitio se usa tal cual, y una nota con el mismo título en la misma carpeta se deja como está, aunque se haya editado en Jylos o en Obsidian. Al terminar, un aviso dice cuántas notas se importaron, cuántas ya estaban y qué falló. Antes de importar, Jylos explica que se hace una copia, que lo que se cambie después en la carpeta o en Jylos no llega al otro lado y que las imágenes y demás adjuntos no se copian, y ofrece *Abrir como bóveda*, que trabaja con esa carpeta tal como está (desde la base de datos, tras reiniciar). Una carpeta que es la bóveda abierta, está dentro de ella o la contiene no se importa, porque sus notas ya están: se dice por qué. Las notas ya duplicadas por importaciones anteriores no se quitan solas.
- **Corregido:** cerrar Jylos justo después de un cambio en la bóveda (hecho en la app o fuera de ella) ya no deja un error en la consola: la barra lateral ya no intenta recargarse cuando ya se ha cerrado.
- **Corregido, licencias del plugin MCP:** el plugin lleva dentro las librerías que usa (Jetty, el SDK de MCP, Jackson, Reactor y otras) y no las declaraba; además, al empaquetarlas, sus ficheros de licencia se pisaban y solo quedaba uno. Ahora cada librería guarda su licencia en su propia carpeta dentro del plugin, y todas aparecen en `THIRD-PARTY-NOTICES.md`.
- **Corregido:** en Windows, un PDF abierto en Jylos ya no impide moverlo, renombrarlo o borrarlo; el visor lo lee entero y no lo deja abierto.
- **Cambio para plugins:** `NoteSelectedEvent` llega también sin nota (`getNote()` es `null`) cuando deja de haber una a la vista: al cerrar la nota, o con el grafo o una pestaña nueva delante. Un plugin que lo escuche tiene que contar con ello.

## [2.6.0] - 2026-11-16

- **Nuevo diseño Explorador:** un solo árbol en la barra lateral con las carpetas y las notas juntas. **Las instalaciones nuevas empiezan en Explorador; si actualizas, sigues en el diseño clásico hasta que lo cambies** con el botón de diseño de la barra superior (Explorador, clásico en columnas o clásico apilado) o en Preferencias. El diseño elegido se recuerda; antes volvía siempre a columnas.
  - Un clic en una carpeta la despliega y uno en una nota la abre. Cada carpeta se lee al desplegarla, así que una bóveda grande no tarda más en abrir. Los menús contextuales y el arrastrar y soltar son los del diseño clásico.
  - En la cabecera: un filtro que busca por nombre y por ruta ("trabajo/acta" encuentra las actas de la carpeta Trabajo), sin distinguir mayúsculas ni acentos; el orden (nombre, edición o creación); "Mostrar automáticamente el archivo actual", que abre las carpetas de la nota abierta y la selecciona; y un botón para expandir o colapsar todo.
  - Se renombra en la propia fila: F2 o "Renombrar", Enter para aplicar y Escape para cancelar. Una nota o carpeta nueva se crea como "Sin título" o "Sin nombre", con el nombre listo para escribir.
  - Marca las notas fijadas, favoritas y privadas con los iconos de la lista de notas, y pone primero las fijadas. Las carpetas que dejas abiertas siguen abiertas la próxima vez, y una carpeta cerrada se abre si mantienes una nota encima al arrastrarla.
  - El panel de notas solo aparece para los resultados de una búsqueda o de una etiqueta, y se cierra con la ✕.
  - Nuevas opciones en el menú de las notas: "Duplicar" (también canvas), "Copiar ruta" y "Abrir en la app por defecto".

- **Pestañas:**
  - **Están en la barra superior**, justo encima del editor, y siguen al editor al mover un divisor u ocultar un panel. En modo concentración se ocultan con la barra.
  - **Un clic abre la nota en la pestaña actual**, en lugar de añadir una pestaña cada vez. Si la nota ya está abierta, se activa su pestaña. Cmd/Ctrl+clic, el clic central o "Abrir en pestaña nueva" la abren en otra, a la derecha. El clic central sobre una pestaña la cierra. Quien prefiera lo anterior puede activar "Abrir siempre las notas en una pestaña nueva" en Preferencias.
  - **El grafo y cada tablero Kanban se abren en su pestaña**, como las notas, y ya no tapan la ventana. Cmd/Ctrl+clic o el clic central en el botón del grafo lo abren en una pestaña nueva. El grafo se encuentra como lo dejaste al volver a su pestaña, y un espacio de trabajo guardado lo vuelve a abrir.
  - **Botón + y Cmd/Ctrl+T abren una pestaña nueva**, con "Nueva nota" destacada y tarjetas para nuevo lienzo, ir a archivo, vista de grafo y tablero Kanban, cada una con su atajo. Las tarjetas se recolocan según el ancho: cuatro por fila, dos o una.
  - **Los enlaces de la vista de lectura se abren en una pestaña nueva** con Cmd/Ctrl+clic o el clic central, como en el árbol o la lista; el clic normal, en la pestaña actual. **En el editor**, donde el clic sirve para escribir y Cmd/Ctrl+clic sigue el enlace en la pestaña actual, Cmd/Ctrl+Mayús+clic o el clic central lo abren en una nueva; vale para los enlaces `[[…]]` y los Markdown, en modo fuente y en Live Preview.
  - **Atrás y adelante recorren lo que mostró cada pestaña**, no todas las notas abiertas.
  - **Con la letra de la interfaz grande, el título se acorta, pero la × de cerrar y el punto de cambios sin guardar se ven siempre**, igual que la × de las etiquetas y de las propiedades.

- **Kanban:** abrir una nota-tablero (desde el árbol, el selector rápido o un enlace) la muestra como tablero, y un botón de la cabecera la muestra como Markdown y vuelta. Los cambios se guardan como cualquier edición. Ctrl/Cmd+K y el menú Ver muestran la lista de tableros para elegir uno o crear otro, y un tablero nuevo también se crea desde el menú Archivo, la paleta o el menú de una carpeta. Los tableros tienen su icono en el árbol, la lista y la pestaña. Al pulsar una tarjeta enlazada, la nota se abre en la pestaña del tablero, y atrás vuelve a él; con Cmd/Ctrl+clic, el clic central o "Abrir en pestaña nueva" en el menú de la tarjeta se abre en una pestaña nueva y el tablero sigue abierto. El clic derecho en una tarjeta enlazada ya no abre la nota, solo su menú.

- **Menús contextuales:** el del editor, el del canvas y los de las tarjetas del Kanban y de la cuadrícula se cierran al pulsar fuera de ellos, también sobre el propio editor, lienzo o tarjeta; antes solo se cerraban con Escape. Otro clic derecho sustituye al menú abierto en lugar de abrir uno encima. La vista de lectura y las notas de versión tienen su propio menú, en el idioma de la app, con Copiar (si hay algo seleccionado) y Seleccionar todo, en lugar del menú en inglés del motor, que ofrecía recargar la página o abrir enlaces en ventanas nuevas.

- **Espacios de trabajo como contextos:** la barra de estado muestra el espacio en uso y, al pulsarlo, permite cambiar a otro, guardarlo, guardarlo como espacio nuevo o gestionarlos. Abrir un espacio sustituye las pestañas abiertas por las suyas, en lugar de añadirlas a las que ya había; antes se preguntan los cambios sin guardar de la nota abierta. Por defecto, el espacio en uso se guarda al cambiar a otro, así que se recupera como se dejó (se puede desactivar en ese mismo menú). Cada pestaña guarda también su atrás y adelante. "Sin espacio" es un contexto más: al abrir un espacio desde él se guardan sus pestañas, y al elegirlo de nuevo vuelven. El menú muestra los ocho espacios usados más recientemente; si hay más, "Todos los espacios…" abre el diálogo de gestión, que reúne abrir (también con doble clic), renombrar y eliminar, con un campo de búsqueda que no distingue mayúsculas ni tildes. "Abrir espacio…" ya no es un diálogo aparte.
- **Jylos reabre la última sesión:** al arrancar vuelven las pestañas que estaban abiertas al cerrar, con su atrás y adelante, y el espacio que estaba en uso. Las notas borradas mientras tanto se omiten.
- **Editor:**
  - **La vista previa en vivo solo enseña el Markdown de lo que estás editando**, por elemento y no por bloque: con el cursor en una `**negrita**`, solo esa negrita muestra sus asteriscos. Sin el foco en el editor, todo se ve renderizado. También dibuja callouts, notas incrustadas e imágenes `![[…]]`, fórmulas con KaTeX, notas al pie, `#etiquetas` (Cmd/Ctrl+clic muestra sus notas), comentarios `%%…%%` y `^id` atenuados, y el lenguaje de cada bloque de código. Nada de esto se aplica dentro de código.
  - **Propiedades con su botón en la cabecera**, como la barra de etiquetas, en edición y en lectura. El botón lleva un punto cuando la nota tiene propiedades, y su descripción dice cuántas. Una propiedad nueva se escribe en el propio panel, con "+ Añadir propiedad". El panel forma parte del documento, sin franja ni cajas en los valores hasta pasar el ratón.
  - **La barra de formato es más baja y se puede plegar:** su flecha la oculta y deja una pequeña muesca en el borde inferior del editor para volver a mostrarla. También responde a F7, al menú Ver, a la paleta y a Preferencias, y se recuerda.
  - **Emojis en color**, en el editor, en la vista de lectura y en el PDF, también los tonos de piel, las banderas y las familias. En macOS se ven los del sistema; donde el sistema no los pinta en color (Windows, Linux) y en las secuencias, se usan las imágenes de Twemoji. Las flechas y símbolos como ↩ o ✔ siguen en monocromo.
  - **Imágenes WebP**, en el editor, en la vista de lectura y en el visor de imágenes. Muchas imágenes de la web se sirven en WebP aunque la dirección acabe en `.png`, como las de los artículos de Medium guardados con el clipper, y antes solo salía su enlace en un recuadro. Ahora Jylos las convierte en segundo plano. Los `.webp` de la bóveda aparecen en el explorador.
  - **Más fluido:** escribir ya no vuelve a dibujar las fórmulas, imágenes y bloques de alrededor (cada tecla cuesta la mitad en una nota de dos mil líneas). El scroll ya no da saltos al entrar en pantalla una imagen, un callout o una fórmula, y cada imagen se lee del disco una sola vez.
  - **Corregido:**
    - la negrita y los títulos no se veían en negrita;
    - un clic bajo una imagen, una fórmula o un bloque renderizado caía en otra línea;
    - el cursor dentro de un elemento no mostraba su Markdown;
    - bajo cada imagen aparecía su nombre de fichero;
    - Cmd/Ctrl+clic en un enlace recién editado abría el destino anterior;
    - en un título subrayado con `---` o `===`, el subrayado no se veía con el cursor en la línea del texto.

- **Bóveda compatible con Obsidian:**
  - **Jylos ya no escribe nada suyo en las notas**, como Obsidian: antes añadía `id`, `title`, `created`, `modified`, `favorite`, `pinned` y `deleted` a cada nota que guardaba, y Obsidian los mostraba como propiedades. El favorito y el fijado se guardan ahora en `.jylos/`, dentro de la bóveda, y siguen a la nota al renombrarla, moverla o pasarla por la papelera; marcar un favorito no toca el fichero de la nota. Una nota guardada por una versión anterior pierde esos campos la próxima vez que se guarda, pero no su favorito, su fijado ni su `created`; los mismos campos escritos por el usuario son suyos y se conservan.
  - **Herramientas → "Limpiar metadatos de Jylos…"** limpia de una vez toda la bóveda de esos campos antiguos, sin esperar a guardar cada nota. Dice antes cuántas notas va a tocar y pide confirmación, copia cada una a `.jylos/backups/` y conserva su favorito y su fijado. Solo toca notas cuyo frontmatter escribió Jylos; si el usuario escribió alguno de esos campos, no se toca.
  - **Guardar una nota respeta su fichero:** las propiedades que no cambian se quedan byte a byte (comentarios, comillas, orden y saltos de línea de Windows), una nota sin propiedades se guarda sin ellas y unas propiedades que no se leen como YAML no se sobrescriben. Las listas que escribe Jylos llevan la sangría de Obsidian (`  - elemento`).
  - **Las `#etiquetas` escritas en el texto ya no se copian a la propiedad `tags:` al guardar la nota**, así que quitarlas del texto las quita de la nota; antes quedaban en `tags:` y la nota la seguía teniendo. Las añadidas desde la barra de etiquetas sí van a `tags:`, y las que ya estaban conservan su orden en lugar de reordenarse en cada guardado.
  - **Herramientas → "Importar marcadores de Obsidian"** convierte en favoritas las notas con marcador en Obsidian, también las de dentro de grupos. Solo lee los marcadores de Obsidian, sin cambiarlos; los de búsquedas, carpetas, encabezados o bloques no tienen equivalente y se saltan, y al terminar dice cuántas notas marcó, cuántas ya lo eran, cuántas no encontró y cuántos marcadores saltó.
  - **Herramientas → "Importar ajustes de Obsidian…"** toma de `.obsidian` los ajustes de la bóveda que Jylos también tiene: la carpeta de plantillas y sus formatos, la nota diaria, dónde se crean las notas nuevas y los de Templater (su carpeta, si escribe las notas al crearlas y sus plantillas por carpeta). Solo los de los plugins que Obsidian tiene activos, con los valores por defecto de Obsidian donde no hay ajuste. Antes de cambiar nada dice qué cambiaría y pide confirmación. Al abrir por primera vez una bóveda con ajustes de Obsidian, Jylos lo ofrece una vez. Los ficheros de Obsidian solo se leen.
  - **Corregido:**
    - una nota sin frontmatter que empezaba por `# Título` perdía esa línea al guardarla: al leerla se tomaba como título y salía del texto, y el título es el nombre del fichero, así que desaparecía del disco. Pasaba con casi cualquier nota de una bóveda de Obsidian. Ahora es un encabezado más y se conserva; las notas que ya la perdieron no la recuperan;
    - las propiedades se leían como YAML 1.1, no como las lee Obsidian (YAML 1.2): al cambiar cualquiera, `no`, `yes`, `on` y `off` se reescribían como `false` o `true`, `10:30` como `630`, `0123` como `83` y `1_000` como `1000`;
    - al cambiar una propiedad, `tags` y `status` pasaban al principio, una propiedad vacía se volvía `''`, un `tags:` vacío desaparecía, un `author:` en lista pasaba a texto, las fechas ganaban comillas y se quitaban las líneas en blanco y la sangría de antes del texto; unas propiedades añadidas a una nota sin ellas dejaban una línea en blanco de más;
    - un `title:` escrito por el usuario se sustituía por el nombre del fichero, y el de una plantilla cambiaba el nombre de la nota.

- **Plantillas y nota diaria, como en Obsidian:**
  - **Insertar plantilla:** Edición → "Insertar plantilla…" (y en la paleta, "Plantillas: Insertar plantilla") busca una plantilla y la escribe donde está el cursor, con sus propiedades añadidas a las de la nota: las nuevas van al final, en el orden de la plantilla, y las listas se juntan sin repetir. Las variables son las de Obsidian: `{{title}}`, `{{date}}` y `{{time}}`, también con formato (`{{date:dddd D [de] MMMM}}`), con los nombres de días y meses en el idioma de la app; Jylos añade `{{datetime}}`. "Insertar fecha actual" e "Insertar hora actual" escriben la fecha o la hora en el cursor. "Nueva desde plantilla" usa las mismas variables y crea la nota con la plantilla tal como está escrita, comentarios incluidos.
  - **Preferencias → Bóveda:** la carpeta de plantillas (también sus subcarpetas) y sus formatos de fecha y hora, con una vista previa de lo que escribe cada formato. Se guardan en `.jylos/settings.json`, dentro de la bóveda, y siguen a las carpetas al renombrarlas o moverlas desde Jylos. Sin carpeta elegida, las plantillas siguen siendo las de una carpeta llamada Templates, como hasta ahora.
  - **Nota diaria**, con su formato, su carpeta y su plantilla en Preferencias → Bóveda. El nombre sigue el formato de fecha (`YYYY-MM-DD`, `dddd D [de] MMMM`…), y un formato con barras (`YYYY/MM/DD`) la guarda en carpetas, que se crean si faltan. Si ya existe en esa ruta, se abre; antes se tomaba cualquier nota con ese título en cualquier carpeta. En su plantilla, `{{title}}` es su nombre y `{{date}}`/`{{time}}` se escriben como en Obsidian (`YYYY-MM-DD`, `HH:mm`). Si la carpeta o la plantilla no están, lo dice y no crea nada.
  - **Dónde crear las notas nuevas**, en Preferencias → Bóveda: en la carpeta que estás viendo (como hasta ahora), en la raíz de la bóveda o en una carpeta concreta. Vale para las notas nuevas, las de un enlace a una nota que no existe y las de "Nueva desde plantilla". Si la carpeta elegida no está, la nota va a la raíz, como en Obsidian.
  - **Plantillas de Templater**, activando "Entender la sintaxis de Templater" en Preferencias → Bóveda: las plantillas escriben `<% tp.date.now("YYYY-MM-DD", 7) %>`, `tp.date.tomorrow`, `yesterday` y `weekday`, `tp.file.title`, `folder`, `path`, `tags`, `content`, `creation_date`, `last_modified_date`, `selection`, `exists` e `include("[[Nota]]")`, `tp.frontmatter.campo` y `tp.system.prompt`, `suggester` y `clipboard`, con sus argumentos (desplazamientos en días o como `P1M`, fechas de referencia con su formato) y el control de espacios de `<%-`, `-%>`, `<%_` y `_%>`, como Templater; `tp.file.cursor()` deja ahí el cursor al insertar. Lo que ejecuta código (`<%* %>`, `tp.user`, `tp.web`, `tp.app` y cualquier otro JavaScript) se deja tal cual y la barra de estado lo dice; lo que haría que Templater detuviera la plantilla (una fecha de referencia que no sigue su formato, una nota incluida que no está) la detiene también, sin escribir nada.
  - **Plantillas por carpeta de Templater:** con "Aplicar al crear una nota", una nota nueva vacía recibe la plantilla de su carpeta, o la de la carpeta más cercana hacia arriba que tenga una. Con esa opción, las etiquetas de Templater de la plantilla de la nota diaria también se escriben, como cuando Templater está instalado en Obsidian; sin ella se quedan como están, como en el plugin de notas diarias de Obsidian.
  - **Cambia:**
    - `{{time}}` escribe la hora como Obsidian, `HH:mm` (09:30); antes incluía los segundos. El formato se cambia en Preferencias → Bóveda;
    - sin carpeta propia, la nota diaria va a la raíz de la bóveda (o a la carpeta de las notas nuevas, si se ha elegido una), no a la carpeta que estás viendo, y sin plantilla se crea vacía, sin el título como encabezado. Sin plantilla elegida, sigue usando la nota "daily" de la carpeta de plantillas.

- **Sintaxis en la vista de lectura**, también en las notas incrustadas y al exportar a HTML:
  - **Callouts** (`> [!tip] Título`), con los tipos y alias de Obsidian, plegables (`[!tipo]-`, `[!tipo]+`) y anidables.
  - **`==resaltado==`**, y **comentarios `%%…%%`**, que no se muestran.
  - **Notas al pie** (`[^1]` y `^[texto]`), numeradas por orden y listadas al final.
  - **Bloques y secciones:** `^id` marca un bloque, `![[Nota#^id]]` lo incrusta, y `[[Nota#Encabezado]]`, `[[Nota#^id]]` o `[[#Encabezado]]` llevan a ese punto, también con Cmd/Ctrl+clic en el editor.
  - **Etiquetas clicables**, que muestran las notas con esa etiqueta.

  En el PDF los comentarios no salen, las notas al pie se listan y los callouts se imprimen con su contenido.

- **Enlaces:**
  - **Sugerencias al escribir `[[`:** las tildes y las mayúsculas dan igual ("reunion" encuentra "Reunión"), y la lista sale ordenada: primero los nombres que empiezan por lo escrito, luego los que tienen una palabra que empieza así, luego los que lo contienen y por último los que tienen sus letras en orden ("pj" encuentra "Proyecto Jylos"). Cada nota sale con su carpeta, también dos que se llaman igual (antes solo salía una y la otra no se podía enlazar), y se escribe el enlace más corto que la nombra: su nombre, o su ruta si otra nota se llama igual. Con una "/" se busca por ruta. Salen también los alias de las notas, que se escriben como `[[Nota|alias]]`. Tras `#` salen los encabezados de esa nota, o de la abierta con `[[#`; tras `|` no se sugiere nada.
  - **Por ruta:** con dos notas "Reunión" en carpetas distintas, `[[Reunión]]` lleva a la de la misma carpeta (o, si no hay, a la de ruta más corta), y `[[Proyectos/Reunión]]` a esa. `[[../Plan]]` y `[[./Sub/Nota]]` son relativos a la carpeta de la nota. No importan las mayúsculas ni los acentos, y los `aliases` cuentan como último recurso (en bóvedas de carpetas; SQLite no guarda propiedades). Antes todo iba a la primera nota con ese nombre.
    - Vale en backlinks, grafo, vista de lectura, incrustaciones, clic en enlaces, exportar a HTML, publicar la bóveda y las tarjetas de Canvas y de Kanban.
  - **Desde las propiedades:** `up: "[[Índice]]"` cuenta como enlace en el grafo y los backlinks. Solo cuentan los enlaces entre comillas, porque sin comillas YAML lo lee como una lista. En la vista de lectura, el panel de propiedades muestra el enlace como la nota: con su alias (`[[Índice|inicio]]` se lee "inicio") o con su encabezado (`[[Índice#Temas]]` se lee "Índice › Temas"), y al pulsarlo abre la nota en ese encabezado. Antes mostraba siempre el nombre de la nota y la abría por el principio. Con Cmd/Ctrl+clic o el clic central, el enlace se abre en una pestaña nueva.
  - **Notas largas:** un enlace escrito más allá de los primeros 16 KB de una nota ya cuenta como backlink. Jylos las lee en segundo plano y guarda el resultado en su caché, nunca en la bóveda.
  - **Se leen bien:**
    - un punto en el nombre (`[[Guía 5.0]]`, `[[Python vs. Java]]`) ya no lo convierte en un fichero;
    - un `+` es un `+`, en enlaces, rutas de imagen y encabezados;
    - se reconocen los enlaces Markdown con `< >` (`[texto](<Mi nota.md>)`), y dejan de contar los que tienen espacios sin `< >` ni `%20` o rutas con `:`, que Obsidian tampoco cuenta;
    - un `[[enlace]]` o un `^id` dentro de código es texto;
    - una línea con `#` dentro de un bloque de código ya no corta la sección que incrusta `![[Nota#Encabezado]]`.
  - **Etiquetas:** `#foo.bar` es la etiqueta `foo`, como la muestran el editor y la lectura (antes se indexaba `foobar`).

- **Panel de enlaces completo:** la sección "Enlaces" del panel derecho tiene ahora tres apartados.
  - **Menciones con enlaces:** las notas que enlazan a la abierta, con la línea de cada enlace.
  - **Menciones sin enlace:** las notas que nombran la abierta (por su título o un alias) sin `[[ ]]`, cada una con un botón **Enlazar** que la convierte en enlace.
  - **Enlaces salientes:** a dónde enlaza la nota; un clic en uno que aún no existe crea la nota.

- **Grafo:**
  - **Mismas fuerzas que Obsidian:** las notas conectadas se reparten por todo el círculo en lugar de apiñarse en el centro. Al cambiar un filtro, las notas que ya estaban no se mueven. Abre con el zoom que dejaste.
  - **Grupos de color:** una consulta (texto, `path:`, `file:` o `tag:`) con un color; cada nota toma el del primero que coincide.
  - **Grafo local:** profundidad de 1 a 5, y enlaces entrantes, salientes y adyacentes.
  - **"Mostrar adjuntos"**, desactivado por defecto: las imágenes y PDF ya no forman un anillo de nodos sueltos.
  - **Los ajustes se guardan:** fuerzas, filtros, grupos y opciones del grafo local.
  - **Una nota con muchos enlaces se ve más grande también de lejos:** el tamaño de las notas en pantalla sigue la raíz cuadrada del zoom, como en Obsidian. Antes, al alejarse, casi todas quedaban en el mismo punto mínimo y una nota con cinco enlaces se veía igual que una sin ninguno.
  - **Al pasar el ratón por una nota se resaltan solo sus enlaces**, en el color de acento; antes se encendían también los que unen a sus vecinas entre sí. El resto se atenúa.
  - **Las líneas son de un gris opaco** entre el fondo y el texto del tema: cien enlaces que se cruzan ya no forman una mancha tan brillante como las notas.
  - **Corregido:**
    - con la base de datos, el filtro de carpeta listaba identificadores en lugar de los nombres; ahora muestra la ruta de cada carpeta;
    - cerrar el grafo antes de que terminara de dibujarse dejaba la aplicación lenta unos segundos;
    - borrar una carpeta o vaciar la papelera no actualizaba el grafo ni la lista de notas.

- **Canvas más cómodo:**
  - **Edición:**
    - aristas curvas;
    - selección múltiple con un recuadro, Mayús+clic o Cmd/Ctrl+A;
    - copiar, cortar y pegar tarjetas, también entre canvas;
    - deshacer y rehacer.
  - **Colocar:**
    - ajuste a la rejilla y a las tarjetas cercanas;
    - conectar arrastrando el punto de un lado, que al soltarlo en el vacío ofrece crear una tarjeta conectada;
    - redimensionar desde cualquier lado o esquina.
  - **Moverse:** la rueda y el trackpad desplazan el lienzo (Shift + rueda, en horizontal), igual que arrastrar con el botón derecho o el central, o con el izquierdo manteniendo Espacio. El zoom es Cmd/Ctrl + rueda o pellizcar.
  - **Corregido:** los menús contextuales se quedaban abiertos y se acumulaban; ahora solo hay uno y se cierra al pulsar en el lienzo.
  - **Un Canvas se puede hacer privado**, como una nota. Las imágenes y los PDF ya no ofrecen "Hacer privada", porque cifrarlos los rompería.

- **Interfaz más ligera:**
  - **Botones y barras:** los botones de icono son planos, con un fondo suave al pasar el ratón y el icono en color de acento cuando están activados. La barra superior es 8 px más baja, y la cabecera del editor mide lo mismo que la del panel lateral.
  - **Fila del título:** las carpetas de la nota aparecen delante del título, en lugar de en una fila aparte; en el diseño Explorador, un clic en ellas muestra la nota en el árbol.
  - **Barra de estado:**
    - muestra si la nota está guardada y el modo del editor, que se cambia con un clic;
    - ya no repite el título de la nota abierta;
    - en una bóveda con Git, tiene una sola entrada con la rama, la sincronización y los cambios.
  - **Árboles:** muestran líneas guía bajo cada carpeta abierta y ordenan los acentos y los números de forma natural, también en el árbol clásico. La papelera usa los iconos de carpeta del Explorador.
  - **Arranque:** una ventana de carga muestra el icono y el nombre mientras se prepara la ventana principal, ya sin destello en tema claro al abrir en oscuro. La ventana responde antes.
  - **Modo concentración:** ya no tiene botón; se activa y se sale con Cmd/Ctrl+Shift+F, el menú Ver o la paleta.
  - **Preferencias rediseñadas:** las secciones a la izquierda (General, Editor, Notas y pestañas y Apariencia) y una fila por ajuste, con una breve explicación bajo el nombre. Los snippets CSS están al final de Apariencia, uno por fila, con recargar y abrir la carpeta junto a su título. Los textos largos saltan de línea en vez de cortarse, y la ventana es más grande, se puede redimensionar y crece con la letra de la interfaz.
  - **Todo crece con la letra de la interfaz:** al subirla en Preferencias o con Cmd/Ctrl+más, los iconos, sus botones, las flechas del árbol, los márgenes y las tarjetas de la pestaña nueva crecen con el texto, en lugar de quedarse pequeños o apretados.
  - **Tamaño de los iconos, aparte del texto:** en Preferencias → Apariencia, iconos pequeños, normales, grandes o muy grandes sin cambiar la letra.
  - **Iconos de colores por tipo (opcional):** en Preferencias → Apariencia, carpetas, PDF, imágenes, lienzos y tableros Kanban con su propio color en el árbol, la lista de notas, la papelera y las pestañas, para distinguirlos de un vistazo. La papelera muestra además el icono de cada tipo, en lugar de todo como nota.
  - **Color propio por carpeta:** clic derecho en una carpeta → Color, con seis colores o ninguno, en el icono de la carpeta en los dos árboles; el nombre conserva su color. Se guarda dentro de la bóveda, así que viaja con ella si la sincronizas, y sigue a la carpeta al renombrarla o moverla desde Jylos. Al mandarla a la papelera pierde el color.
  - **Los temas externos llegan al editor, la vista de lectura y el grafo:** toman el fondo, el texto, el acento y los bordes del tema, en lugar de quedarse en el oscuro o el claro de siempre; Retro Phosphor, por ejemplo, se ve verde también al escribir y al leer. El acento elegido en Preferencias sigue mandando, y con los temas claro y oscuro integrados nada cambia.
  - **Instalar un tema sin buscar carpetas ni reiniciar:** en Preferencias → Apariencia, "Abrir carpeta de temas" abre la carpeta donde van (la crea si no existe) y "Recargar temas" muestra en la lista el que acabas de copiar.
  - **Temas nuevos en la carpeta `themes/` del repositorio:** Gruvbox, Gruvbox Material, Nord, Catppuccin (Mocha y Latte) y Rosé Pine (y Dawn), cada uno en oscuro y en claro, con sus paletas oficiales y licencia MIT, junto a Retro Phosphor, que ya no cambia el color de los bordes al pasar el ratón o al escribir en un campo. Se descargan en la página de temas de la web, y todos los temas del repositorio cumplen el contraste de lectura WCAG AA. Los colores de etiquetas, campos, botones y tooltips del tema oscuro son ahora variables que un tema puede cambiar.
  - **Ver → Idioma lista todos los idiomas que trae la app**, cada uno con su nombre en su propio idioma ("English", "Español"): añadir una traducción es añadir su fichero de textos, sin tocar el menú.
  - **"Restablecer" en cada sección de Preferencias:** devuelve los ajustes de esa sección a los valores de una instalación nueva; se aplica al guardar.
  - **Ventanas y avisos con un mismo estilo:** el título va sobre el fondo de la ventana, sin franja ni el icono genérico de pregunta, y el contenido tiene más aire. Los bordes ya no cambian de color al pasar el ratón ni al escribir en un campo, los cuadros de texto de los diálogos tienen un solo borde, y las cabeceras pequeñas ya no van en una negrita apretada.
  - **Panel de Git más claro:** la lista de cambios ocupa el espacio libre y el registro de actividad tiene una altura fija, con el estado de la operación en su cabecera. Los ficheros nuevos se marcan con "U" y los conflictos con "!", y una bóveda sin repositorio muestra arriba su título y el botón para crearlo.

- **Plugins:** `registerStatusBarItem(id, nodo)` añade un elemento a la barra de estado, como `addStatusBarItem()` en Obsidian.
- **Fuera el plugin de IA (AI Assistant):** era una prueba y no estaba a la altura. Al actualizar, Jylos ya no lo carga, borra sus ajustes (con la API key que guardaba) y quita la copia que versiones anteriores dejaron en la carpeta de plugins; un JAR que pusiera el usuario allí se queda, sin cargarse.
- **Plugins de Jylos y de la comunidad, por separado:** los que vienen con la instalación son de Jylos y se actualizan con ella; los de la carpeta de plugins del usuario son de la comunidad. Jylos ya no copia sus plugins a la carpeta del usuario al primer arranque (esas copias no se actualizaban nunca): las que dejaron versiones anteriores se borran, y una copia de un plugin de Jylos en esa carpeta ya no se carga en lugar del que viene con la app. Un plugin de Jylos no se puede quitar, también en la versión portable. Un plugin de la comunidad con "jylos" en el nombre del fichero ya no se ignora.
- **Gestor de plugins en dos secciones:** "Plugins principales", que vienen con Jylos y solo se encienden o apagan, y "Plugins de la comunidad", que se pueden quitar, con botones para abrir la carpeta de plugins y recargarla sin reiniciar. En una instalación nueva, MCP Server (abre un puerto local), Publish y Auto Backup (escriben ficheros fuera de la bóveda) empiezan apagados; el resto, encendidos. Al actualizar se conserva lo que cada uno tenía encendido o apagado. Como en Obsidian, los principales no muestran autor; los de la comunidad, sí.
- **Modo restringido para los plugins de la comunidad, como en Obsidian:** en una instalación nueva no se carga ninguno hasta que lo permites en el gestor de plugins, que avisa de que son código de otras personas con acceso completo al equipo; mientras tanto el gestor lista los que hay en la carpeta y no deja instalar otros. Si al actualizar ya tenías plugins propios, siguen cargándose. Un plugin puede indicar en su `MANIFEST.MF` la versión mínima de Jylos que necesita (`Plugin-Min-Jylos`): si es posterior a la instalada, no se carga y el gestor dice cuál necesita.
- **Los instaladores siempre llevan los plugins de Jylos:** si no compilan, el empaquetado se detiene en lugar de generar un instalador sin ellos. Cada JAR lleva en su manifiesto su id (`Plugin-Id`) y la versión de Jylos con la que se compiló (`Plugin-Min-Jylos`). Documentación de plugins al día: plugins principales y de la comunidad, modo restringido y la ficha del manifiesto.
- **Paquete para Nix y NixOS** (`x86_64`): un flake en `packaging/nix` instala Jylos a partir del paquete `.deb` de la versión publicada, con sus datos en `~/.local/share/jylos`, entrada en el menú de aplicaciones y, con Wayland, funcionando a través de XWayland. Se ha construido y arrancado en un contenedor de Nix; falta probarlo en un escritorio NixOS real. La sección de descargas de la web lo enlaza junto a los paquetes de Linux.
- **La web tiene páginas de temas y de plugins:** "Temas" lista los de la carpeta `themes/` con su descarga en zip, "Plugins" los principales con lo que hacen y si empiezan encendidos, y "Plugins de la comunidad" los publicados en `community-plugins.json` y cómo añadir uno. Todo se genera al compilar la web a partir del repositorio, igual que el changelog, que ya no se queda atrás. Las dos están en la barra superior de la web.
- **Guías nuevas en la web:** "Compatibilidad con Obsidian" (qué comparten las dos apps en una misma bóveda, qué guarda cada una para sí, qué pasa con las notas guardadas por versiones anteriores y qué ajustes se importan) y "Plantillas y nota diaria" (variables, nota diaria y lo que se admite de Templater). La documentación técnica describe el formato de la bóveda y `.jylos/`.
- **Capturas nuevas en la web y en el README**, con la interfaz actual: diseño Explorador, grafo, Kanban, Canvas, Dataview, plantillas, plugins, temas y diseño clásico. El README describe además las plantillas, la compatibilidad con Obsidian, el panel de enlaces y los temas nuevos. La web enseña el correo de contacto en la barra superior y al final de la portada. Un clic en una captura de la portada la abre en grande; las flechas pasan a las demás de su sección y Escape o un clic fuera la cierran.

- **Exportar a PDF imprime la nota como se lee:** `[[Nota|texto]]` sale como su texto, `![[Nota]]` imprime la nota incrustada y se imprimen las tarjetas de enlace.

- **Corregido:**
  - **El tamaño de letra de la interfaz se conserva al cerrar:** antes la app volvía a abrir con la letra de siempre, aunque Preferencias mostrara la elegida.
  - **Errores visibles:**
    - si el disco o la base de datos rechaza un cambio (mover, renombrar, borrar o restaurar), Jylos lo dice, en lugar de parecer hecho;
    - "Mover a Carpeta..." vuelve al menú contextual de las carpetas;
    - la paleta "Toggle Tags Panel" no hacía nada.
  - **Detalles de la interfaz:**
    - fijar una nota o marcarla como favorita desde la lista lo dice en la barra de estado;
    - una fila ya no se queda resaltada al desplazarse sin mover el ratón;
    - los enlaces de las notas de versión que se muestran antes de actualizar se abren en el navegador;
    - "+ Añadir etiqueta" aparecía siempre en inglés;
    - en la lista de notas, el icono y la fecha de creación de todas las filas acaban en el mismo borde, el de la fila; antes quedaban descuadrados hasta redimensionar el panel, y la fecha acababa donde acababa su texto;
    - la barra lateral y el panel de notas mantienen su ancho al abrir o cerrar el panel derecho; antes se ensanchaban al cerrarlo. Al cambiar el tamaño de la ventana, los paneles laterales (también el derecho) mantienen su ancho y es el editor el que crece o se estrecha.
  - **Temas:**
    - la vista de lectura conserva el tema oscuro al activar o desactivar un plugin;
    - el menú Ver > Tema marca el tema con el que se abre la aplicación.
  - **Carpetas:**
    - crear una subcarpeta con el mismo nombre que otra de la raíz ya no le añade "(1)";
    - en una bóveda de carpetas, renombrar una carpeta y justo después otra de dentro ya no se queda sin efecto;
    - lo mismo al mover, borrar o crear notas y carpetas en una carpeta recién renombrada o movida;
    - guardar la nota abierta después de renombrar o mover su carpeta ya no deja una copia con la ruta anterior;
    - cambiar solo mayúsculas y minúsculas del nombre de una carpeta ("trabajo" a "Trabajo") ahora la renombra;
    - renombrar una carpeta con el nombre de otra que ya existe en el mismo sitio muestra un error, en lugar de no hacer nada;
    - en Windows, renombrar o mover una carpeta se reintenta durante medio segundo si otro programa (el antivirus, el indexador, un cliente de sincronización) tiene abierto un instante algo de dentro, en lugar de fallar.

## [2.5.8] - 2026-11-04

- **Java 21 en todos los scripts.** Jylos requiere Java 21, pero varios scripts seguían en Java 17: `build_all` instalaba Java 17 si no encontraba Java (con lo que luego no compilaba), los lanzadores y empaquetadores pedían "Java 17 o superior", y `build-plugins.ps1` usaba un JDK 17 antes que uno 21 si estaban los dos. Ahora todos piden e instalan Java 21. La web y los README dejan de ofrecer el uber-JAR para Mac con Intel o "cualquier plataforma": solo incluye JavaFX para Linux, así que fuera de Linux x64 la opción es JBang, que añade el JavaFX de cada sistema.

- **Modo SQLite: "Mostrar también las notas de las subcarpetas" en la raíz.** Tras cerrar y volver a abrir Jylos, activarlo en la raíz solo mostraba las notas sueltas de la raíz, no las de sus carpetas: al buscar las subcarpetas de la raíz se buscaban carpetas cuyo padre fuera literalmente "ROOT", en lugar de las que no tienen padre. En la misma sesión en la que se creaban las carpetas parecía funcionar porque seguían en memoria.

- **Novedades al actualizar desde la app.** La ventana "¿Descargar e instalar Jylos X?" muestra ahora las notas de la versión (lo mismo que aparece en la release de GitHub), para que cualquier cambio o aviso importante llegue también a quien actualiza sin pasar por la web.

- **"Acerca de Jylos" renovado.** Una sola línea de copyright (antes se repetía como "Creado por"), enlaces a la licencia MIT, la web, el repositorio y "Informar de un problema", la descripción traducida, y las versiones reales de Java, JavaFX y el sistema operativo en lugar de un texto fijo, con un botón para copiarlas y pegarlas al reportar un fallo.

- **Los datos de Jylos, en la carpeta estándar de cada sistema.** Las versiones instaladas guardaban la base de datos, los espacios de trabajo, el historial, las copias de seguridad, los logs y los plugins y temas añadidos en la carpeta desde la que se lanzaba la app: en Windows, dentro de la carpeta de instalación (`AppData\Local\Jylos`), donde una desinstalación podía borrarlos; en Linux, sueltos en la carpeta personal (`~/data`, `~/logs`…), y en otra carpeta distinta si se abría desde una terminal, con lo que la app aparecía vacía. Ahora siguen el estándar de cada sistema: datos en `%APPDATA%\Jylos`, `~/Library/Application Support/Jylos` o `~/.local/share/jylos`; logs en `%LOCALAPPDATA%\Jylos\logs`, `~/Library/Logs/Jylos` o `~/.local/state/jylos/logs`. En Linux, al primer arranque se mueve automáticamente lo que había en la ubicación antigua: solo ficheros que crea Jylos, y queda constancia en el log. Si la carpeta nueva ya tenía datos de alguna ejecución anterior, se queda la copia usada más recientemente y la otra se conserva renombrada (`… .before-migration-<fecha>`): nunca se borra nada; si había notas de la bóveda por defecto en `~/data`, se siguen abriendo desde allí. El ZIP portable de Windows sigue guardándolo todo junto a `Jylos.exe`. Ver `docs/ARCHITECTURE.md`.

  **Windows, si vienes de la 2.5.5, 2.5.6 o 2.5.7: antes de instalar esta versión, copia las carpetas `data`, `backups`, `themes` y `snippets` de `%LOCALAPPDATA%\Jylos` a `%APPDATA%\Jylos`.** Al actualizar, el instalador ejecuta primero el desinstalador de la versión anterior, que borra la carpeta de instalación entera, y esas versiones guardaban tus datos dentro (en modo SQLite, las notas); ya ha pasado en cada actualización desde la 2.5.5. Desde esta versión los datos están en `%APPDATA%\Jylos`, fuera de la carpeta de instalación, y las actualizaciones no los tocan.

- **Paquete para Arch Linux.** Cada release incluye `jylos-linux-amd64.pkg.tar.zst`, instalable con `sudo pacman -U jylos-linux-amd64.pkg.tar.zst`. Instala la app en `/opt/jylos` con su propio Java, el comando `jylos` y la entrada en el menú de aplicaciones, igual que los paquetes `.deb` y `.rpm`. Se genera con `scripts/package-linux-arch.sh` y la web lo enlaza en las descargas de Linux.

## [2.5.7] - 2026-10-31

- **La vista previa mostraba la nota anterior.** Al abrir otra nota (por ejemplo, desde un enlace) en modo vista previa, a veces se veía el contenido de la nota anterior, aunque el editor mostraba la nueva. Pasaba sobre todo al arrancar con la bóveda en una carpeta en la nube (iCloud, OneDrive): si un render se quedaba esperando a un fichero que aún no estaba descargado (una imagen o una nota incrustada), los siguientes esperaban detrás. Ahora un render lento no retrasa al de la nota nueva, y si la nota nueva tarda en pintarse, la vista previa se queda en blanco en lugar de mostrar otra nota.

- **Autocompletado de enlaces wiki.** Al escribir `[[` no aparecía nunca la lista de notas, en ningún sistema operativo: el editor comparaba los títulos con el texto escrito incluyendo los propios `[[`, así que ninguno coincidía. Ahora la lista aparece al escribir `[[`, se va filtrando según escribes, y al elegir una nota el enlace queda como `[[Nota]]` sin `]]` duplicados. Fixes #63.

- **macOS: símbolos que no se podían escribir en el editor.** Con teclados como el español, `[` (Option + la tecla a la derecha de la P) no se escribía, y tampoco otros símbolos que se escriben con Option: el editor confundía esas combinaciones con atajos propios (por ejemplo, abrir el autocompletado) porque el navegador interno de JavaFX no le dice qué carácter produce cada tecla. En macOS el editor ya no usa atajos de Option + letra o símbolo; el autocompletado se puede abrir a mano con Ctrl+Espacio.

- **Versión coherente en todos los builds.** Al sacar una versión, solo los paquetes del release llevaban el número correcto: el `pom.xml` seguía en `2.4.5` (así que cualquier build local, del IDE o del CI se identificaba como 2.4.5 en "Acerca de") y el badge del README seguía en `2.4.11`. Ahora `scripts/prepare-release.sh X.Y.Z` actualiza la versión del `pom.xml` y crea la sección del changelog en un paso, el workflow de release se niega a publicar si el tag no coincide con el `pom.xml` o falta la sección del changelog (falla en segundos, antes de empaquetar), y el badge del README muestra el último release de GitHub sin tener que editarlo. Además, los JAR llevan `Implementation-Version` en el manifest. Ver `docs/CICD.md`.

- **CI más completo.** Los pull requests ejecutan también los tests de los plugins (Dataview, MCP, Publish, IA…) y los del editor CodeMirror, que antes solo se ejecutaban a mano.

- **Modo SQLite: campos que se perdían al guardar.** Al actualizar una nota solo se guardaban título, contenido, favorito, fijado, estado y privado: autor, URL de origen, fuente, aplicación de origen, coordenadas y las fechas de las tareas se ignoraban (en modo bóveda sí se guardaban). Ahora se guardan todos.

- **Modo SQLite: notas que saltaban a la raíz.** Guardar una nota a partir de un objeto que no llevaba su carpeta (por ejemplo, desde un plugin) la sacaba de su carpeta y la movía a la raíz. Guardar ya no cambia la carpeta; solo la mueven las operaciones de mover.

- **Modo SQLite: base de datos que no se puede preparar.** Si al arrancar no se podía completar el esquema de la base de datos, Jylos arrancaba igualmente y todo fallaba en silencio (la app aparecía vacía). Ahora muestra un error explicando el motivo y dónde están las copias de seguridad automáticas, y se cierra sin escribir nada.

- **Modo SQLite: errores al renombrar o borrar etiquetas.** Un renombrado que la base de datos rechazaba (por ejemplo, a un nombre que ya existe) parecía haberse aplicado. Ahora se informa del error.

- **Notas privadas en otro equipo.** El salt y el verificador de la contraseña maestra se guardaban en las preferencias del sistema, no con las notas: una bóveda sincronizada o copiada a otro equipo (o tras reinstalar) no se podía desbloquear ni con la contraseña correcta. Ahora se guardan con las notas: `.jylos/encryption.json` en modo bóveda, una tabla en la base de datos en modo SQLite. Si una bóveda o base de datos ya tiene notas privadas, su material se migra automáticamente desde las preferencias la primera vez; las preferencias no se modifican. **Aviso:** si sincronizas la bóveda (Git, nube), quien tenga una copia puede intentar adivinar la contraseña maestra sin conexión; usa una contraseña larga y única.

- **Notas privadas tras bloquear.** Una nota privada guardada durante la sesión seguía mostrando su texto en la lista de notas (vista previa) después de bloquear las notas privadas, y la búsqueda podía seguir encontrándola por su contenido. Ahora bloquear oculta ambas cosas.

- **Los tests ya no tocan tu contraseña maestra.** Ejecutar la suite de tests (`mvn test`) sobrescribía el salt y el verificador de la contraseña maestra guardados en las preferencias del usuario de esa máquina; si ese usuario tenía notas privadas en Jylos, dejaban de poder desbloquearse. Afectaba a quien desarrolla, no a la app instalada.

- `Note.toString()` ya no incluye el cuerpo de la nota, para que ningún log o mensaje de error pueda mostrar el texto en claro de una nota privada.

- **Cambios externos ya no se pierden al guardar.** Si una nota abierta se modificaba fuera de Jylos (desde otra app como Obsidian, por un servicio de sincronización o con `git pull`), el siguiente guardado —incluido el autoguardado— sobrescribía esos cambios sin avisar. Ahora Jylos lo detecta comparando el contenido del fichero con el que tenía al abrir o guardar la nota (un fichero que solo cambia de fecha no cuenta). Un guardado manual pregunta qué hacer: sobrescribir con tu versión, descartarla y recargar la del disco, o guardar la tuya como copia aparte ("… - copia en conflicto"). El autoguardado nunca sobrescribe: se pausa y lo indica en la barra de estado. No aplica a ficheros canvas ni al modo SQLite.

- **Bóveda no encontrada al arrancar.** Si la carpeta de la bóveda configurada no estaba disponible (disco desconectado, carpeta en la nube sin montar, carpeta movida o renombrada), Jylos abría en silencio la carpeta de datos por defecto: parecía que las notas habían desaparecido y las nuevas acababan en otro sitio. Ahora aparece un diálogo para reintentar, elegir otra carpeta, usar la carpeta por defecto solo en esa sesión o salir.

- **Metadatos de adjuntos.** Marcar un PDF o una imagen como favorito o fijado podía perderse tras mover, enviar a la papelera o borrar definitivamente una carpeta con otros adjuntos: cada parte de la app guardaba su propia copia en memoria de `.jylos/document-metadata.json` y una podía sobrescribir lo que acababa de escribir la otra. Ahora cada escritura parte del fichero en disco.

- **Seguridad — ids fuera de la bóveda.** En modo bóveda (filesystem), un id de nota o carpeta como `../fichero.md` resolvía fuera de la bóveda: se podía leer, sobrescribir, mover o borrar cualquier fichero accesible para el usuario. El servidor MCP pasaba esos ids de clientes externos directamente al almacenamiento, de modo que un agente de IA (por ejemplo, víctima de prompt injection) podía alcanzar ficheros como `~/.ssh/config`. Ahora el almacenamiento rechaza cualquier id que salga de la bóveda (las lecturas lo tratan como "no encontrado" y las modificaciones fallan sin tocar el disco), y las herramientas MCP lo rechazan antes con un mensaje explícito. Un `..` que se queda dentro de la bóveda sigue funcionando.

- **Seguridad — imágenes y scripts en la vista previa.** Una imagen relativa en una nota (`![](../../.ssh/id_rsa)`) podía leer cualquier fichero del disco e incrustarlo en la vista previa y en la exportación HTML; ahora solo se incrustan imágenes que estén dentro de la bóveda. Además, la vista de lectura y la exportación HTML usan una Content-Security-Policy con un nonce nuevo en cada render: el HTML crudo de las notas se sigue mostrando, pero un `<script>` o un `onerror=` escrito en una nota ya no se ejecuta, y la página no puede abrir conexiones de red. Los scripts propios (resaltado de código, KaTeX, enlaces) y los de plugins (Mermaid, Dataview) siguen funcionando. Afecta a autores de plugins: los manejadores de eventos inline en el HTML inyectado dejan de ejecutarse; usar `addEventListener` (ver `docs/PLUGINS.md`).

- **Bóveda dentro de una carpeta oculta.** Una bóveda situada bajo cualquier carpeta cuyo nombre empieza por punto (por ejemplo `~/.config/Jylos/data`, la ubicación por defecto de la app instalada en Linux, o `~/.notas/`) aparecía completamente vacía: sin notas ni carpetas. Ahora solo se ignoran las entradas ocultas *dentro* de la bóveda (`.trash`, `.git`, `.obsidian`…).

- **Nombres de carpeta con acentos.** Crear o renombrar una carpeta desde Jylos sustituía por `_` cualquier carácter fuera del alfabeto inglés ("Diseño" acababa como "Dise_o"; "日本" como "__"). Ahora las carpetas aceptan letras de cualquier idioma, igual que las notas. Además, notas y carpetas conservan los acentos escritos como carácter combinante (forma NFD, la que generan macOS y algunas fuentes al pegar), que antes también se convertían en `_`. Las carpetas ya existentes no cambian de nombre.

- **Búsqueda del servicio en notas largas.** La búsqueda que usan el servidor MCP (`search_notes`) y los plugins no encontraba texto más allá de los primeros ~900 caracteres de cada nota en modo bóveda. La búsqueda de la interfaz no estaba afectada.

- **Rich links.** Al pegar una URL, la página se descargaba entera en memoria antes de quedarse con los primeros 512 KB; una respuesta enorme o infinita podía bloquear la tarjeta o agotar la memoria. Ahora se deja de leer al llegar al límite.

- **Plugin de IA.** Ya no envía notas privadas a proveedores externos, aunque estén desbloqueadas. Además, resumir, traducir y mejorar ahora envían la nota completa: en modo bóveda solo se enviaban los primeros ~900 caracteres (la vista previa de la lista de notas).

## [2.5.6] - 2026-09-07

- Nuevo plugin **Publish**: exporta toda la bóveda a un sitio web estático (HTML/CSS/JS) autocontenido, con un diseño inspirado en Obsidian Publish/Quartz en vez de una lista plana de páginas — una página por nota, wiki-links convertidos en enlaces relativos reales (reutilizando el mismo resolutor de wiki-links que usa la vista previa, no una reimplementación aparte), listo para subir tal cual a GitHub Pages, Vercel o cualquier hosting estático. `Tools → Publish Vault as Static Site...` o desde la paleta de comandos.
  - **Navegación persistente**: barra lateral con el árbol de carpetas/notas completo (colapsable, estado recordado por visitante) y buscador de títulos, presente en todas las páginas — compartida por un único fichero (`assets/nav-data.js`) que cada página carga vía `<script src>`, no `fetch()`, para que funcione igual abriendo el sitio directamente como fichero que publicado en un servidor.
  - **Esquema de la página de nota**: migas de pan con la ruta de carpetas, título visible como encabezado real (antes solo aparecía en la pestaña del navegador), índice "On this page" generado de los propios encabezados de la nota, y sección "Linked mentions" al final listando qué otras notas exportadas enlazan a esta.
  - **Grafo**: zoom con la rueda (centrado en el cursor) y paneo arrastrando el fondo — antes no había forma de alejar/acercar ni mover la vista. Las etiquetas de nodo solo se dibujan al hacer zoom o al pasar el cursor por encima (antes se pintaban las miles de notas a la vez, ilegible). El cálculo de repulsión pasó de comparar cada nota con todas las demás (inviable con miles de notas) a un grid espacial que solo compara vecinos cercanos.
  - **Corregido**: `getAllNotes()` devuelve notas "stub" en una bóveda grande (solo título/preview, contenido aún no leído del disco) — se detectaban por error como adjuntos y se descartaban todas, dejando el sitio vacío. Ahora cada nota exportable fuerza la carga completa de su contenido antes de renderizar. Una nota individual con frontmatter YAML inválido ya no aborta la exportación entera — se aísla, se cuenta aparte y las demás siguen exportándose.
  - Las notas privadas se excluyen siempre — ni se escriben, ni se listan, ni son enlazables (un wikilink hacia una nota privada queda igual de "roto" que uno hacia una nota que no existe, sin filtrar su título en ningún sitio, tampoco en la barra lateral).
  - Limitación conocida, dicha explícitamente en vez de implementada a medias: no copia imágenes/adjuntos referenciados en las notas (un `<img>` embebido saldrá roto en el sitio publicado) ni ofrece búsqueda de texto completo (solo por título) ni páginas de aterrizaje por carpeta (la miga de pan es texto plano, no enlaces) — se deja para una iteración futura.
  - El diálogo "Elige qué publicar" ahora tiene un árbol de carpetas de verdad (carpetas y subcarpetas colapsables, con "Expand all"/"Collapse all", ordenado igual que el árbol lateral de Jylos — carpetas antes que notas, cada grupo por nombre) además del modo de lista plana que ya existía, con un buscador que filtra en vivo y un botón para alternar entre ambos modos. Corrige de paso un bug de fondo en `FolderService.getRootFolders()`, no específico de este diálogo: en una bóveda respaldada por sistema de ficheros devolvía **cero** carpetas raíz (el filtro comparaba con `null`, pero ese backend siempre resuelve el padre de una carpeta de primer nivel como la carpeta sintética de la raíz del vault, nunca `null`) — en una bóveda real de 922 carpetas, esto aplanaba tanto el árbol del diálogo de publicar como la estructura de carpetas del propio sitio exportado.
  - El grafo de cada nota (mini-grafo en su propia página) ahora es interactivo (zoom con rueda, arrastrar para mover, igual que el grafo completo) y muestra de verdad las notas relacionadas — antes, si una nota tenía alguna relación, el JSON embebido salía con una coma de menos entre el nodo propio y el primer vecino, lo cual es sintaxis inválida y hacía que el script fallara en silencio sin pintar ni siquiera el nodo de la propia nota.
  - Los diálogos de "plantilla para copiar" (Dataview, Mermaid) ahora usan un cuadro de texto de verdad, seleccionable y copiable con los atajos habituales o un botón "Copy" explícito — antes el contenido se mostraba como una etiqueta de solo lectura de JavaFX, que no admite selección de texto en absoluto.
  - Los plugins integrados (Publish, Dataview, MCP Server, Outline, Calendario, Notas diarias, Tiempo de lectura, Copia de seguridad, Plantillas, IA, Contador de palabras, Índice) siguen ahora el idioma configurado en Jylos en vez de mostrar siempre sus menús y diálogos en inglés — nuevo `PluginI18n`, con cada plugin cargando su propio `messages_es.properties` empaquetado en su jar (`scripts/build-plugins.sh` ahora copia esos ficheros de recursos, algo que antes solo hacía con las clases compiladas).

- Corrige que las listas de tareas (`- [ ] pendiente`, `- [x] hecha`) se mostraran como texto literal `[ ]`/`[x]` en vez de una casilla real, tanto en la vista previa como en cualquier exportación a HTML — `MarkdownProcessor` no cargaba la extensión de listas de tareas de commonmark.

- `PluginContext` gana tres capacidades nuevas, y siete plugins integrados dejan de saltarse la API documentada para conseguirlas por su cuenta:
  - `applyTheme(DialogPane | Dialog<?> | Scene)` / `showThemed(Dialog<T>)`: aplica el tema actual de la app a un diálogo o ventana que el propio plugin construye. Hasta ahora, cualquier plugin con un diálogo propio (más allá de `showInfo`/`showError`) no tenía más remedio que llamar directamente a `com.example.jylos.ui.UiDialogs`, una clase interna sin ningún contrato de estabilidad de cara a plugins. Publish, Dataview (indirectamente, vía Publish), WordCount, Templates, Table of Contents, Reading Time, Auto Backup y AI migrados — cero referencias a `UiDialogs` fuera del propio core.
  - `getPluginPreferences()`: nodo de `java.util.prefs.Preferences` propio, namespaced por id de plugin, en vez de que cada plugin llame a `Preferences.userNodeForPackage(SuClase.class)` a mano — evita colisiones entre plugins (o con las claves de activado/desactivado que usa el propio host). Publish y AI migrados.
  - `runWithProgress(title, header, Task<T>, onSuccess, onFailure)`: encapsula el patrón diálogo-de-progreso + hilo en segundo plano + cierre + callback diferido (para evitar el bug ya conocido de JavaFX de diálogo modal en blanco al abrir uno nuevo justo al cerrar el anterior) que Publish repetía dos veces casi idéntico. Publish migrado, queda como capacidad reutilizable para cualquier plugin con trabajo largo.
  - `docs/PLUGINS.md` actualizado: tabla de extension points documenta ahora también `showInfo`/`showCopyableInfo`/`showError` (ya existían, nunca se habían documentado) además de los tres métodos nuevos, y la sección de ciclo de vida deja explícito que una clase interna alcanzable por reflexión no es una clase soportada.

- Classloader de plugins acotado a un API explícita, en vez de que cada plugin pueda alcanzar cualquier clase interna de Jylos por reflexión sin que nada lo impida:
  - Nueva `PluginApiSurface`: lista única de paquetes (`plugin`, `data.models`, `service`, `event`, `graph`) y clases sueltas (`util.MarkdownProcessor`, `util.WikiLinkResolver`, `util.AttachmentType`) que un plugin puede alcanzar del classloader de la app — el resto de `com.example.jylos.*` queda fuera.
  - Nuevo `PluginClassLoader` (sustituye al `URLClassLoader` plano que usaba `PluginLoader`): una petición de una clase `com.example.jylos.*` fuera de esa lista nunca llega al classloader de la app, aunque este pudiera resolverla — falla con un `ClassNotFoundException` claro, con el nombre exacto de la clase y un puntero a la documentación. Todo lo demás (JDK, JavaFX, dependencias de terceros) sigue exactamente igual que antes.
  - Verificado con los 12 plugins integrados reales, cargados a través del `PluginLoader` de verdad (no una compilación en plano): los 12 cargan e inicializan sin fallos. Sabotaje real hecho sobre el propio límite: desactivar el chequeo deja pasar una clase no listada (`UiDialogs`) sin problema — confirmado en rojo, restaurado.
  - Nuevo test-guardia (`PluginContractGuardTest`) que escanea el código fuente de cada plugin integrado buscando referencias a `com.example.jylos.*` fuera de `PluginApiSurface` — misma lista que usa el classloader real, así que no pueden desincronizarse. Complementa (no sustituye) al test de comportamiento real (`PluginClassLoaderBoundaryTest`), que compila y carga un plugin de verdad para probar que la carga falla de hecho, no solo que el código fuente "no debería" hacer algo.
  - `docs/PLUGINS.md` actualizado con el estado real del ciclo de vida y el alcance exacto (y los límites) de esta protección.
  - Se implementó y se retiró en la misma sesión un checksum SHA-256 por JAR instalado: chocaba con la propia capacidad de primera línea del sistema de plugins ("añadir/quitar un plugin soltando o borrando un JAR"), rechazando como "manipulado" un JAR recompilado y vuelto a soltar con el mismo nombre — indistinguible, en bytes, de una manipulación real, sin firma ni modelo de confianza que los diferenciara. Documentado en `docs/PLUGINS.md` como alternativa considerada y descartada, para no volver a proponerla sin este contexto.

- Nueva suite de contrato de comportamiento entre los dos backends de notas (`NoteDAOFlagsContractTest`, con subclases para SQLite y filesystem): el mismo cuerpo de test corre contra `NoteDAOSQLite` y `NoteDAOFileSystem` para favorito, pinned, papelera/restauración y privado, releyendo siempre del backend real (no de caché en memoria) tras cada mutación. Hasta ahora, cada backend reimplementaba estos cuatro atributos por su cuenta (columnas SQL vs claves de frontmatter YAML) sin ninguna red que detectara que uno de los dos dejara de escribir o de leer un atributo — ya ha pasado dos veces en el historial reciente (bucle infinito en `TagDAOFileSystem.deleteTag()`, caché sin conectar en `NoteDAOFileSystem`), cada vez en un solo backend. No se crea ninguna capa de código compartida entre los DAOs (las mecánicas son demasiado distintas: transacción SQL frente a mover fichero + caché + metadata sidecar + sufijo de colisión) — es intencionadamente solo una suite de test, complementaria a `NoteAttributeParityGuardTest` (que sigue igual, y solo comprueba que existen los nombres de columna/clave, no el comportamiento). Sabotaje real hecho en ambas direcciones: comentada la escritura de `is_private` en `NoteDAOSQLite` → falla solo la subclase SQLite; comentada en `FrontmatterHandler` (filesystem) → falla solo la subclase filesystem; restaurado ambas veces, confirmado verde.

## [2.5.5] - 2026-09-02

- Los scripts de empaquetado locales (`package-macos.sh`, `package-linux.sh`, `package-windows.ps1`) ahora generan también una copia con el nombre estandarizado que ya usaban los assets del release automático (`jylos-macos-arm64.dmg`/`jylos-macos-x64.dmg`, `jylos-linux-amd64.deb`/`.rpm`, `jylos-windows-x64.exe`/`.msi`, `jylos-windows-portable.zip`), junto al nombre crudo que produce jpackage — antes ese renombrado solo pasaba en el workflow de CI. La versión portable de Windows, que hasta ahora solo dejaba la carpeta de la imagen de la app sin comprimir, también genera ya el zip en local.

- Nuevo actualizador dentro de la app: el aviso de nueva versión incorpora un botón "Instalar ahora" junto al enlace de siempre a la página de descargas. Descarga el instalador correspondiente a la plataforma actual sin pasar por el navegador, lo verifica contra el checksum SHA-256 que el propio GitHub calcula al publicar cada asset de la release, y solo tras una confirmación explícita cierra Jylos y entrega el control al instalador nativo — sin eso, no instala nada. Al no pasar por el navegador, la descarga no lleva la marca de "viene de internet" que hace que macOS y Windows repitan su aviso de seguridad en cada actualización de una app sin firmar; ese aviso sigue apareciendo en la primera instalación, como es inevitable sin firma. Documentado en detalle en `docs/PACKAGING.md` (qué garantiza la verificación y qué no, y cuándo debe eliminarse este mecanismo). Gracias a [@lanthale](https://github.com/lanthale) por la idea original y el código de referencia (issue #55).

- Corrige que `scripts/build-plugins.ps1` pudiera reventar el empaquetado Windows entero (portable, exe y msi) en vez de solo saltarse el plugin que fallara. Causa real: el manifest de los plugins multi-fichero (bundles, como Dataview) se escribía con `-Encoding UTF8`, que en PowerShell añade BOM al principio del fichero — `jar.exe` no sabe parsear un `MANIFEST.MF` que empiece con BOM y falla con `IOException: invalid header field name`. Ese fallo, al ir por `2>&1` con `$ErrorActionPreference = "Stop"` activo en todo el script, se convertía en un error que mataba el proceso completo en vez de quedarse contenido en ese plugin, pese a que quien llama a este script (`package-windows.ps1`) ya lo trata como "best effort". Arreglados ambos: el manifest ahora se escribe en ASCII (su contenido siempre lo es, sin BOM posible), y las cuatro llamadas a `javac`/`jar` que capturan su salida por `2>&1` restauran `$ErrorActionPreference` alrededor, para que un aviso o fallo de un plugin concreto no pueda tumbar el resto del empaquetado.

- Corrige que `scripts/build-plugins.ps1` nunca mostrara el error real de compilación de un plugin (bundle) fallido — solo "ERROR: Failed to compile bundle X", sin ningún detalle. Causa: `$ErrorActionPreference = "SilentlyContinue"` no solo evita que un fallo de `javac`/`jar` mate el script entero (el problema original que se quería arreglar), también descarta el contenido del error antes de que llegue a mostrarse. Cambiado a `"Continue"` (el comportamiento por defecto de PowerShell: no lanza, sí muestra) en los cuatro puntos añadidos para ese arreglo original.

- Instalador Windows (`scripts/package-windows.ps1`): instalación por-usuario en vez de por-máquina (sin UAC/admin, como VS Code/Discord), activada. El asistente con banner/fondo de marca (construido a partir de `resources/images/banner.png`) se intentó pero queda desactivado: con WiX local ya sano (se descartó antes un falso positivo — `.tools\wix314` corrupto, sin `wix.dll`, que daba `Error: Invalid or unsupported type: [msi]` sin relación con esto), el propio `candle.exe` de jpackage falla al compilar el proyecto WiX generado (exit 104) en cuanto se activa `--resource-dir scripts\wix-resources`; jpackage no muestra el error real de WiX por consola, así que la causa exacta no se conoce todavía. Detalle completo y comando exacto que falla en `docs/PACKAGING.md`.

- Corrige que el plugin MCP nunca se hubiera podido compilar en ningún release oficial (local o de CI, en ninguna plataforma). Causa real: sus 19 dependencias de terceros (Jetty, Jackson, el SDK de MCP...) vivían vendorizadas como JARs sueltos en `plugins-source/.../mcp/lib/`, pero la regla `*.jar` del `.gitignore` (pensada para el output de Maven) también las excluía a ellas — nunca se subieron a git, así que esa carpeta llegaba vacía a cualquier clon del repo, incluido el de CI. `build-plugins.ps1`/`.sh` ahora resuelven esas dependencias con Maven de verdad (`mvn -f pom.xml dependency:build-classpath`, mismo mecanismo que ya usa el resto del proyecto) desde un `pom.xml` propio del bundle, en vez de JARs vendorizados — sin binarios de terceros en el repo, con verificación de checksum de Maven incluida. Verificado de extremo a extremo: coordenadas Maven reales extraídas de cada JAR vendorizado (no adivinadas), resolución contra Maven Central y compilación real de las 6 fuentes de mcp, todo comprobado antes de este cambio. `test-plugins.sh` y la documentación (`docs/PLUGINS.md`, `docs/MCP.md`, `scripts/README.md`, y sus versiones en español) actualizados para reflejar el nuevo mecanismo.

## [2.5.4] - 2026-09-02

- El contador de notas de cada carpeta del árbol lateral ahora es recursivo: incluye las notas de todas sus subcarpetas, no solo las que están directamente dentro. Se calcula recorriendo el árbol de carpetas real de abajo a arriba (cada carpeta suma su propio recuento directo más el de todos sus descendientes), en vez de intentar deducirlo del formato del id de carpeta — así funciona igual en bóveda de ficheros (ids tipo ruta) que en SQLite (ids opacos). Se recalcula tanto al refrescar el recuento de notas como al reconstruirse la forma del árbol (crear/mover/borrar carpetas), para no quedarse desactualizado en ninguno de los dos casos.

- La cabecera del panel de notas ya no dice "Notas - NombreCarpeta", solo el nombre de la carpeta. Nuevo botón de tipo interruptor (como el resto de botones de estado persistente de la aplicación: mostrar etiquetas, grafo local, etc. — se queda activado hasta volver a pulsarlo, no hay que mantenerlo apretado) que, activado, muestra todas las notas de la carpeta actual y de todas sus subcarpetas de forma recursiva; el propio código de carga de notas por carpeta consulta este estado en cada carga, así que si se cambia de carpeta desde el árbol lateral con el interruptor activado, la vista recursiva sigue aplicándose a la carpeta nueva.

- Corrige que ese botón nuevo saliera más ancho que el resto de botones de icono del mismo panel. Fuera del contexto de la barra principal o del grafo (que ya tienen su propia regla más específica fijando el tamaño), este tipo de botón solo tenía fijada la altura en la regla compartida de unificación, no el ancho — su relleno propio (6px arriba/abajo, 10px a los lados) lo dejaba más ancho que alto. Fijado el mismo cuadrado de 28×28px que ya usa el resto de botones de icono, sin afectar a los que sí caen bajo esas reglas más específicas (comprobado que miden igual que antes).

- Corrige que el modo concentración, al activarse con el panel derecho desplegado, lo dejara abierto pero vacío en vez de ocultarlo como al resto de paneles. El panel derecho vive dentro de un `SplitPane` (editor | panel), y un `SplitPane` sigue reservando el hueco dividido de un elemento aunque se le ponga invisible/no gestionado — así se colapsan el resto de paneles, pero éste en concreto siempre se ha colapsado en el resto de la aplicación estrechando su ancho a 0, no ocultándolo. El modo concentración era el único sitio que usaba la técnica equivocada para este panel; ahora usa la misma que ya usa el resto del código para colapsarlo y expandirlo.

- Eliminada la fila "Todas las notas" del árbol de carpetas: con el interruptor de "mostrar también las notas de las subcarpetas" del panel de notas, seleccionar la carpeta raíz de la bóveda con ese interruptor activado hace exactamente lo mismo, así que la fila era redundante. El comando de la paleta "Ir a todas las notas" y el acceso directo de teclado se mantienen — antes buscaban esta fila en el árbol y la seleccionaban, ahora cargan las notas directamente, sin pasar por el árbol. Limpiadas también todas las comprobaciones del identificador especial de esa fila que quedaban repartidas por seis ficheros (menú contextual, arrastrar y soltar, validación de mover carpetas, etc.) — ya no hacían nada, ninguna carpeta puede volver a llevar ese identificador.

- Nueva opción en Preferencias para desactivar el número de notas junto a cada carpeta del árbol lateral. Activada por defecto — la interfaz se comporta igual que antes hasta que se desactiva a mano.

- Adelgazada la cabecera de la vista de nota (edición y previsualización). Dos causas reales, no cosas de diseño: los botones de atrás/adelante (`.nav-btn`) tenían su propio relleno (4px/6px) en vez del cuadrado de 28×28px que ya usa el resto de botones de icono de la app, así que medían 30×26px — fijados al mismo estándar. Y el campo del título medía 37px de alto pese a que su CSS decía un relleno de solo 2px: todo `TextField` de JavaFX lleva además la clase implícita `text-field`, y esa regla base (relleno de 8px, declarada más abajo en la hoja de estilos) ganaba el empate de especificidad — el mismo tipo de bug ya corregido una vez esta sesión para el buscador. Reafirmado el relleno del título después de esa regla; ahora mide 25px, menos que los botones, sin recortar el texto (comprobado con acentos y letras con trazo descendente).

## [2.5.3] - 2026-08-23

- Corrige una pérdida de datos en notas privadas. Al listar notas, el cuerpo cifrado se sustituye por el candado para que ninguna vista muestre texto cifrado, pero en una bóveda de ficheros esa sustitución cae sobre la propia instancia cacheada, no sobre una copia. Bastaba con marcar como favorita una nota privada desde el panel de notas, con la sesión desbloqueada, para que se guardara el candado cifrado encima del contenido real y este se perdiera sin aviso. Ahora el guardado recupera el cuerpo almacenado antes de escribir, así que el cambio de metadatos se aplica y el contenido queda intacto; si no puede recuperarlo, no guarda nada.

- La vista de cuadrícula de notas ya no construye una tarjeta por nota de la bóveda: pasa a virtualizarse, creando solo las filas visibles. Antes eran seis nodos por nota vivos en el escenario a la vez, tuvieran o no que dibujarse — con unos pocos miles de notas, decenas de miles de nodos que construir y maquetar. Las columnas siguen recalculándose al redimensionar el panel, igual que antes.

- Editar una nota ya no invalida el contenido cacheado de todas las demás para la búsqueda de texto completo. Los eventos de guardado, creación y borrado saben de qué nota hablan, así que ahora solo se descarta esa; antes, cambiar una nota obligaba a la siguiente búsqueda a releer la bóveda entera de disco. Un guardado que renombra o mueve la nota descarta también la entrada de su id anterior, porque el id de una nota es su ruta.

- El render de la vista previa reutiliza un único hilo en vez de crear uno nuevo en cada refresco.

- Las suscripciones a eventos de un plugin se cancelan ahora automáticamente al desactivarlo, como ya ocurría con el resto de sus aportaciones (menús, paneles, preview enhancers, hooks de editor, botones de toolbar, renderizadores de bloque y comandos). Eran la única excepción: un plugin cuyo `shutdown()` fallara antes de llegar a su propio código de cancelación dejaba handlers vivos el resto de la sesión, ejecutando código de un plugin ya desactivado e impidiendo que su classloader se recolectara nunca. Los plugins que ya cancelaban a mano no se ven afectados: cancelar dos veces no hace nada.

- Corrige un bucle infinito real al borrar una etiqueta en una bóveda de ficheros. El borrado recorría las etiquetas de la nota por índice, decrementando el índice al eliminar una coincidencia — pero esa lista es una copia, nunca encoge, así que el índice quedaba clavado para siempre. Pasaba en el caso normal de una bóveda de ficheros: cualquier etiqueta `#inline` (sin id, se busca por título), no uno raro. Colgaba la aplicación entera.

- La caché de notas de la bóveda de ficheros ya se auto-limpia cuando un fichero desaparece por fuera de la aplicación (otro proceso, sincronización externa). El mecanismo existía pero no estaba conectado a ninguna lectura; ahora corre en cada listado de notas, limitado a como mucho una vez cada 3 segundos.

- El editor ya muestra los emojis correctamente, en vez de recuadros vacíos. WebKit (el motor de JavaFX) no sabe pintar fuentes de emoji a color, ni la del sistema ni una embebida — la vista previa ya lo resolvía rasterizando cada emoji a imagen con Java2D; el editor no tenía nada de eso. Ahora reutiliza el mismo rasterizado (con su misma caché) mediante una decoración de CodeMirror que sustituye el emoji por su imagen, salvo que el cursor esté encima — entonces se ve y se edita como texto normal.

- Cada encabezado del Preview tiene ahora un ancla estable (`id`, estilo GitHub: minúsculas, guiones, conserva acentos y letras de cualquier alfabeto — incluido texto con el acento pegado como carácter combinante en vez de la letra ya acentuada, que si no acaba dando un id distinto para el mismo título), así que los índices `[Texto](#texto)` — generados por el plugin de tabla de contenidos o escritos/pegados a mano — por fin llevan a algún sitio en vez de no hacer nada. Antes el Preview no ponía `id` a ningún `<h1>-<h6>`.

- El plugin Outline ahora lleva de verdad al encabezado al pulsarlo, tanto en modo edición como en Preview, en vez de solo mostrar un diálogo con su posición. Nueva capacidad de navegación expuesta a plugins (`PluginContext.navigateToHeading`), que salta al carácter exacto en el editor o al ancla correspondiente en el Preview según cuál esté visible.
  
- Corrige que cerrar la aplicación lanzara una excepción por cada plugin con vista previa registrada (`RejectedExecutionException` en el hilo de la interfaz). Un plugin puede pedir un refresco de la vista previa desde su propio apagado; esa petición se encola de forma asíncrona y siempre llega en un instante posterior del bucle de eventos, después de que los recursos del editor ya se hayan cerrado — ningún orden de apagado lo evita del todo. El refresco de vista previa ahora comprueba que su executor sigue vivo antes de usarlo, y el propio apagado ordena primero los plugins y después el editor, como ya decía el comentario del método.

- El modo concentración tiene ahora un botón dedicado en la barra de herramientas, además del atajo (`Cmd/Ctrl+Shift+F`). También se sumaron unos 28 comandos al Command Palette que ya existían como acción (menú, botón o atajo) pero no aparecían al buscarlos ahí: modo concentración, vista Kanban, historial de nota, bloquear/desbloquear notas privadas, navegar atrás/adelante, cerrar nota, cambiar de backend de almacenamiento, comprobar actualizaciones, fijar nota, listas de viñetas/numeradas, cita, código en línea, tachado, resaltado, y varios más — encontrados auditando el catálogo completo de acciones de la aplicación contra lo que había registrado en el Palette.

- En el grafo, pasar el ratón por un nodo ahora revela siempre el nombre de sus vecinos directos, sin importar el zoom — antes, por debajo del umbral de etiquetas, el hover solo mostraba el nombre del propio nodo señalado, justo cuando más falta hace saber a qué conecta (mirando el grafo entero, sin haber hecho zoom). Con el zoom suficiente para ver todas las etiquetas, las de los nodos que no forman parte de la relación resaltada se atenúan igual que ya se atenuaba su propio círculo — antes se quedaban a plena opacidad mientras el resto de la interfaz sí marcaba la diferencia. El resaltado (nodos, líneas y aparición/desaparición de estos nombres) ahora hace un fundido suave al entrar y salir del hover, en vez de cambiar de golpe en el siguiente frame.

- El nombre de cada nota aparece ahora al hacer zoom según el tamaño real de esa nota en pantalla, no un mismo umbral fijo para todas. Antes, hasta la nota con más enlaces del vault estaba invisible por debajo de una cifra de zoom arbitraria, igual que la más suelta — comprobado contra un vault real de 3.433 notas: el encuadre por defecto no mostraba ni un solo nombre, aunque la nota más conectada ocupara un círculo bastante mayor que el resto. Ahora una nota grande (muchos enlaces) rotula antes que una pequeña al hacer zoom, igual que un mapa rotula antes una ciudad grande que un pueblo. El deslizador de ajustes que ya existía sigue haciendo lo mismo para una nota de tamaño mínimo (grado 0); para el resto, escala con su tamaño.

- El grafo tiene ahora fuerza de colisión: los círculos de los nodos ya no se pisan entre sí cuando la simulación se asienta. Antes solo había repulsión general, muelles de enlace y gravedad al centro — el trío clásico de d3-force, pero sin nada que impida que dos círculos terminen superpuestos si el resto de fuerzas los deja cerca, sobre todo en nodos de mucho grado (círculo más grande). A diferencia de la repulsión y los enlaces, esta fuerza no se atenúa con el enfriamiento de la simulación: si se atenuara, un solape ya asentado se quedaría para siempre en vez de corregirse. Es puramente local — no cambia el tamaño ni el encuadre del grafo, solo separa círculos que se tocan.

- Nueva opción "ancho de línea legible" en Preferencias (editor y vista previa), estilo Obsidian: cuando está activada, el contenido de la nota se limita a una columna centrada de 700px en vez de ocupar todo el ancho del panel; el margen es un `max-width` con márgenes automáticos normal, así que se reduce y desaparece solo al estrechar el panel, sin lógica de redimensionado. Desactivada por defecto — la interfaz se comporta exactamente igual que antes hasta que se activa a mano. Se aplica tanto al editor (CodeMirror, vía su mecanismo existente de tema reconfigurable) como a la vista previa (la misma regla CSS en la hoja de estilos generada), y sobrevive al cambiar de nota sin volver a aplicarse a mano.

- El "tamaño de letra" de Preferencias solo afectaba a la barra de herramientas, panel lateral, menús y diálogos — nunca al texto del editor ni al de la vista previa, pese a llamarse igual. Nueva opción separada "tamaño de letra de editor y previsualización" (como en Obsidian, que también distingue interfaz de contenido: son tres motores de render distintos — JavaFX, CodeMirror y WebView — donde el mismo número de píxeles no se ve igual de grande en los tres). Reutiliza el mecanismo de zoom del editor que ya existía (Ctrl y rueda del ratón / atajo), que hasta ahora no se guardaba entre sesiones ni tocaba la vista previa para nada; ahora ambas cosas quedan resueltas: el zoom del editor persiste igual que ya persistía el de la interfaz, y se aplica también al cuerpo del texto de la vista previa (no a los bloques de código, que mantienen su tamaño fijo a propósito, igual que en la mayoría de editores).

- Corrige que el "tamaño de letra de la interfaz" de Preferencias solo afectara a una parte de la aplicación (algunos botones y paneles), dejando fuera la lista de notas, el árbol de carpetas y la mayoría de diálogos "complejos" como los de Git. El mecanismo aplica el tamaño como estilo heredable en la raíz de la ventana, pero casi 200 reglas repartidas en las dos hojas de estilo fijaban su propio `font-size` en píxeles absolutos — la herencia es lo más débil que hay en CSS, así que cualquier regla explícita las dejaba congeladas sin que el ajuste llegara nunca. Se han convertido todas a unidades `em` (relativas al tamaño heredado, el mecanismo estándar de JavaFX para esto, no una unidad inventada), manteniendo la proporción visual actual entre ellas — solo cambia que ahora escalan de verdad. Además, cada diálogo (Git, gestión de plugins, etiquetas, etc.) es su propia ventana con su propia raíz, así que necesitaba que se le reenviara el valor por su cuenta; antes solo se le enviaba al cambiar de tema, así que un diálogo abierto justo después de mover el zoom en caliente (Ctrl+rueda) seguía viéndose con el tamaño anterior. Verificado con una medición real de altura de texto renderizado, no solo revisando que la hoja de estilos compilara: una celda de la lista de notas pasa de 29px a 40px de alto y el título de un cambio en el diálogo de Git de 17px a 28px al subir el tamaño de 13 a 22.

- Corrige el desalineado del árbol de carpetas que a veces aparecía al arrancar o tras reconstruir el árbol (carpetas hermanas al mismo nivel con distinto sangrado). No era un bug de la aplicación sino de un mecanismo interno de JavaFX (RT-19656, documentado en el propio código fuente del JDK): el ancho de la flecha de desplegar se guarda en una caché compartida por todo el árbol, que arranca con un valor por defecto de 18px y solo se corrige la primera vez que se dibuja una carpeta con hijos — cualquier carpeta sin hijos dibujada antes de ese momento se queda con el sangrado equivocado para siempre. Cada celda del árbol usa ahora una flecha propia de ancho fijo exactamente igual a ese valor por defecto (18px, no un número cualquiera menor: se comprobó que dejaba un desajuste constante de 2px entre carpetas con y sin hijos), así la caché nunca necesita corregirse y todas las filas usan siempre el mismo desplazamiento. De paso, el contador de notas de cada carpeta `(N)` no tenía columna fija — su posición dependía de lo largo que fuera el nombre de la carpeta de cada fila; ahora un espaciador lo empuja siempre al mismo borde derecho. Verificado con dos tests que miden la posición real del texto renderizado tras el layout (no solo que compile): antes del arreglo, dos carpetas hermanas quedaban a 20.5px y 22.5px; con nombres de carpeta muy distintos de longitud, el contador caía en x=40.5px frente a x=214.5px. Ambos casos, sabotaje incluido, confirmados en rojo con el valor exacto y en verde tras el arreglo.

## [2.5.2] - 2026-08-14

- El servidor MCP expone ahora el conjunto completo de operaciones sobre la bóveda, no solo lectura y dos escrituras: renombrar y mover notas, borrarlas y restaurarlas, listar la papelera, crear y borrar carpetas, y añadir, quitar y renombrar etiquetas. Borrar siempre significa la papelera, igual que el borrado por defecto de Obsidian: nada de lo que un cliente MCP puede hacer es irreversible, y `permanently_delete_note`, `empty_trash` y `permanently_delete_folder` siguen sin herramienta. Las notas privadas se rechazan por todas las vías, no solo al leerlas y editarlas.

- Corrige que renombrar una etiqueta fuera imposible en una bóveda de ficheros. Una etiqueta que solo existía dentro de las notas volvía del catálogo sin id, porque el lector de frontmatter las construye solo con el título; como toda la escritura va indexada por ese id, el renombrado no hacía nada o fallaba con "Tag or tag ID cannot be null". En una bóveda el id de una etiqueta *es* su título, que es lo que ya asumían `createTag` y `getTagById` en ese mismo DAO — solo `fetchAllTags` no lo hacía.

- El servidor MCP valida ahora la cabecera `Origin` de cada petición, como exige la especificación de Streamable HTTP, y fija además el `Host` a las direcciones de loopback por las que realmente se le puede alcanzar. Escuchar solo en loopback no bastaba: mediante DNS rebinding, una página web que el usuario simplemente estuviera visitando podía llegar al servidor local y usar sus herramientas —incluida la escritura de notas— porque el navegador trataba `127.0.0.1` como mismo origen que el sitio atacante. Un cliente normal (Claude Desktop, Claude Code, cualquier cliente nativo) no envía `Origin`, así que ninguno se ve afectado.

- Las herramientas del servidor MCP declaran ahora sus anotaciones de protocolo (`readOnlyHint`, `destructiveHint`, `idempotentHint`, `openWorldHint`), de modo que un cliente sabe qué hace cada herramienta antes de llamarla y puede, por ejemplo, pedir confirmación para las que modifican la bóveda.

- `-Djylos.mcp.port=0` deja de aceptarse y cae al puerto por defecto avisando en el log: la lista de `Host` permitidos se construye antes de abrir el puerto, así que un puerto elegido al azar producía un servidor que se rechazaba a sí mismo todas las peticiones.

## [2.5.1] - 2026-08-11

- Nuevo punto de extensión `PluginContext.registerEditorBlockRenderer(...)`: un plugin puede reclamar un lenguaje de bloque cercado y mostrarlo como HTML generado dentro del editor. Los resultados se calculan en un hilo de fondo y se empujan al editor en vez de que este los pida, porque el JavaScript de un `WebView` se ejecuta en el hilo de la interfaz y una llamada de vuelta durante el scroll pondría ahí el trabajo del plugin.

- Los plugins pueden ahora post-procesar el HTML renderizado de una nota concreta (`PreviewEnhancer.transformHtml`), no solo inyectar recursos estáticos en la vista previa. Antes un plugin no tenía forma de saber qué nota se estaba renderizando, así que no podía generar contenido por nota sin adivinarlo siguiendo eventos de selección.

- El compilador de plugins admite plugins repartidos en varios ficheros: un directorio con un descriptor `plugin.properties` se compila entero en un único JAR, en vez de la regla anterior de un fichero por plugin. Se añade `scripts/test-plugins.sh` para ejecutar las pruebas de comportamiento de los plugins, que quedan fuera de la suite de Maven porque las fuentes se compilan contra la aplicación como cualquier plugin de terceros.

- Nuevo plugin **Dataview**: escribe un bloque ```dataview` en una nota y la vista previa lo sustituye por el resultado de consultar los metadatos de la bóveda. Soporta consultas `TABLE`/`LIST`/`TASK` con `FROM` (etiquetas, carpetas, enlaces entrantes y salientes), `WHERE`, `SORT`, `GROUP BY`, `FLATTEN` y `LIMIT`; metadatos desde frontmatter YAML, campos inline `clave:: valor`, etiquetas y atributos implícitos `file.*`; una librería de más de cuarenta funciones; y expresiones inline con `` `= expresión` ``. Los resultados se renderizan en modo lectura; los bloques `dataviewjs` no están soportados y se avisa de ello explícitamente. Las notas privadas quedan fuera del índice para que una consulta no pueda exponer su contenido.

- Corrige un fallo real en Dataview: una sola nota con frontmatter YAML que el parser no podía leer (por ejemplo tras una edición manual o sincronización externa) hacía fallar la indexación completa, dejando sin resultado todas las consultas de la bóveda. Ahora esa nota se excluye del índice y el resto de la bóveda sigue siendo consultable con normalidad.

- Dataview acepta ahora comillas tipográficas («, », ‘, ’) en literales de texto de las consultas, además de las rectas. La sustitución automática de comillas de macOS las introduce con frecuencia al escribir directamente en el editor.

- Corrige el resaltado de bloques de código y citas de varias líneas en Live Preview: solo la primera línea recibía el estilo correcto (fuente monoespaciada y fondo), y el resto de líneas del bloque quedaban con el formato base en vez del propio del bloque.

- Las consultas Dataview se renderizan ahora también dentro del editor, en Live Preview, no solo en modo lectura. Mientras el cursor está dentro de un bloque este vuelve a mostrar su código fuente para poder editarlo, igual que ya ocurría con tablas e imágenes. Ambas superficies comparten parser, motor y renderizador, así que una consulta no puede dar resultados distintos según se esté leyendo o editando la nota.

- El plugin Dataview añade "Insert Dataview Template" al menú de Plugins, igual que ya hace Mermaid con su plantilla de diagrama: inserta un ejemplo de consulta `TABLE` completo (filtro, orden y límite) para copiar y adaptar.

- Corrige un fallo real de extracción de etiquetas inline: cualquier `#etiqueta` dentro de un bloque de código (una consulta Dataview, un comentario de shell, un selector CSS de ejemplo) se interpretaba como una etiqueta real de la nota que lo contenía. Ahora, igual que ya hacía el índice de Dataview, el escaneo se salta los bloques de código.

- Corrige que las notas sin frontmatter YAML (habitual en una bóveda que Jylos no creó, como una bóveda de Obsidian existente) nunca extrajeran sus etiquetas inline hasta la primera vez que Jylos las guardaba.

- Corrige que una etiqueta escrita al vuelo en el contenido no apareciera de inmediato en ningún sitio: al guardar, la nota mantenía en memoria el conjunto de etiquetas de antes del cambio hasta reabrirla. Ahora la nota se resincroniza con el mismo recorrido de guardado/lectura que ya se hacía correctamente al reabrir, así que el efecto es inmediato.

- Corrige que quitar una etiqueta desde el panel de la nota (botón "×" en la barra de etiquetas) no tuviera ningún efecto visible: el ajuste anterior de esta misma lista reextraía las etiquetas del texto justo escrito tras cada guardado, y como quitar una etiqueta no borra la palabra `#etiqueta` del cuerpo, la resucitaba en el acto. Añadir y quitar etiquetas desde la UI ya no pasan por esa reextracción.

- Corrige el bug real detrás de "no puedo quitar una etiqueta": cualquier etiqueta escrita directamente en el contenido (`#etiqueta`) no tiene id persistente en modo bóveda de ficheros — solo existe como texto. El botón "×" comprobaba justo ese id antes de nada, así que rechazaba silenciosamente cada etiqueta inline sin siquiera abrir el diálogo de confirmación. Ahora usa el mismo criterio de id-o-título que ya usaba el filtrado por etiqueta.

- Corrige que el nombre de la etiqueta apareciera como `{0}` literal en los diálogos de "Quitar etiqueta" y "Eliminar etiqueta", y que las comillas alrededor de "Todas las Notas" desaparecieran en el diálogo de nueva carpeta: las comillas simples sin escapar de la plantilla se interpretan como sintaxis de cita literal en `MessageFormat`, no como texto, y suprimen la sustitución de cualquier marcador de posición que quede dentro.

- Los chips de la barra de etiquetas de la nota ahora se refrescan al guardar: antes se construían una sola vez al abrir la nota y nunca volvían a leer su lista de etiquetas, así que una `#etiqueta` recién escrita no aparecía hasta cerrar la nota y volver a abrirla.

- Corrige que el botón de alternar la barra de etiquetas pudiera quedar visualmente presionado con el panel ya cerrado: cerrar una nota o abrir un adjunto (PDF/imagen) ocultaba el contenedor de etiquetas directamente sin restablecer el estado del botón. Ahora la barra de etiquetas empieza siempre colapsada en cada cambio de nota, sea cual sea el estado con el que se dejó la nota anterior.

- El panel de notas ya no requiere cerrar y reabrir la nota para reflejar que su conjunto de etiquetas cambió: si estás filtrando por una etiqueta, guardar recalcula la lista con la nota añadida o quitada según corresponda.

- El panel lateral de etiquetas se actualiza ahora al crear, guardar o borrar una nota; antes no existía ningún disparador que lo recalculara y solo cambiaba reiniciando la aplicación.

- Filtrar notas por etiqueta ya no distingue mayúsculas de minúsculas: `#Proyecto` y `#proyecto` escritos en notas distintas se tratan como la misma etiqueta, en vez de dos etiquetas separadas silenciosamente.

- Nuevo plugin **MCP Server**: expone la bóveda a clientes MCP (Claude Desktop, Claude Code y cualquier otro cliente compatible con Streamable HTTP) mediante un servidor HTTP local mientras Jylos está en ejecución. Ofrece herramientas de solo-lectura-mayormente sobre notas, búsqueda de texto completo y etiquetas (`list_notes`, `search_notes`, `read_note`, `create_note`, `update_note`, `list_tags`); deliberadamente no expone borrar ni papelera. Escucha en `127.0.0.1:8843` por defecto (configurable con `-Djylos.mcp.port`), nunca en la dirección comodín. Usa el SDK Java oficial del protocolo sobre un Jetty embebido mínimo, aprovechando el mecanismo de dependencias de terceros por plugin ya existente.

- `scripts/test-plugins.sh` construye ahora los JAR de los plugins antes de compilar sus fuentes para probarlas, y excluye de esa compilación en plano a cualquier bundle con dependencias propias en `lib/` — esos se prueban solo a través de su JAR real, cargado con su propio `URLClassLoader`, para no enmascarar bugs de aislamiento de classloader que sí ocurrirían en una instalación real.

- Nueva política de marca (`TRADEMARKS.md`/`TRADEMARKS.es.md`): el código sigue MIT, pero el nombre Jylos, logo, iconos y branding quedan fuera de esa licencia y se rigen aparte. No cambia los términos ya concedidos a versiones publicadas. README/README.es enlazan el documento; la sección de contribución deja explícito que las contribuciones se licencian bajo la misma MIT del proyecto salvo acuerdo distinto.

## [2.5.0] - 2026-08-09

- El editor Markdown migra completamente de RichTextFX a CodeMirror 6 mediante un bundle offline y reproducible: recupera resaltado estable y adaptado al tema para Markdown/GFM y bloques fenced, historial aislado entre documentos, atajos nativos de plataforma, búsqueda/reemplazo localizada, menú contextual, modo de solo lectura efectivo y autocompletado de wiki-links sin mantener rutas legacy de edición.

- Se añade una vista previa en vivo editable inspirada en el flujo de Obsidian: oculta la sintaxis fuera del bloque activo y presenta encabezados, énfasis, enlaces, wiki-links, tareas, imágenes y tablas mediante decoraciones reversibles de CodeMirror, sin convertir HTML a Markdown ni duplicar el documento o su historial. La edición usa Live Preview por defecto, una única acción libro/lápiz alterna con la vista de lectura, el modo fuente se configura en Preferencias o la paleta y la vista de lectura enlazada se abre como layout independiente.

- La integración del editor queda encapsulada en `MarkdownEditorView`; CodeMirror gestiona texto, selección e historial, mientras `EditorController` conserva la coordinación de notas, guardado, preview y hooks de plugins.

- El frontmatter Markdown del vault filesystem usa ahora parseo YAML real para reconocer y conservar propiedades avanzadas de Obsidian y campos personalizados, evitando reescrituras destructivas al guardar, renombrar o actualizar metadata.

- Al pegar una cabecera YAML al inicio del cuerpo de una nota, Jylos la importa como propiedades del documento y limpia el contenido visible para mantener un único frontmatter canónico.

- La creación de notas y canvas desde el menú contextual de carpetas reutiliza el flujo canónico de creación de la aplicación, por lo que refresca la lista de notas, actualiza el sidebar y abre el documento nuevo igual que el botón principal.

- La lista de notas deja de tener un segundo flujo interno de creación, reduciendo duplicidad entre controladores y manteniendo `MainController` como coordinador de la acción.

- El árbol de carpetas mantiene alineadas las filas con y sin subcarpetas reservando el mismo espacio visual para el control de expansión en los temas claro y oscuro.

- Corrige un fallo donde un error al guardar en la base de datos SQLite podía pasar desapercibido: la creación o actualización de notas, carpetas y etiquetas ahora informa el fallo real en vez de continuar como si hubiera tenido éxito.

- El renderizado de diagramas Mermaid usa ahora un nivel de seguridad estricto, evitando que HTML o script embebido en el contenido de una nota se ejecute en la vista previa.

- La selección de texto en el editor usa ahora el mecanismo nativo del navegador en vez de un overlay propio de CodeMirror, corrigiendo un comportamiento errático al seleccionar palabra a palabra y reduciendo el coste de renderizado durante el scroll.

- El resaltado (`==texto==`) y el subrayado (`<u>texto</u>`) ya se muestran correctamente tanto en modo fuente como en Live Preview.

- El botón Buscar/reemplazar de la barra de formato abre ahora el panel con el campo de reemplazo enfocado en vez de reutilizar la búsqueda simple.

- El botón de bloque de código de la barra de formato inserta siempre un bloque delimitado por ``` en vez de caer a código en línea cuando no hay selección o esta es de una sola línea.

- Pegar con atajo de teclado justo después de cambiar de nota es ahora fiable, al depender del foco real de la ventana en vez de un estado interno del editor que podía ir con retraso.

- Se optimiza el recálculo de decoraciones de Live Preview durante el scroll, reduciendo trabajo redundante en cada desplazamiento del viewport.

- La barra de la nota reordena el botón de vista de lectura junto a fijar y favorito, y elimina separadores verticales innecesarios entre esos controles.

- Los plugins declaran ahora la versión de API del host que soportan; un plugin incompatible se rechaza con un mensaje claro en vez de un fallo genérico.

- Guardar y cerrar sesión de un workspace de forma simultánea (autoguardado y guardado manual) ya no puede perder una de las dos escrituras.

- Al pasar el ratón sobre un nodo del grafo de conocimiento, solo se muestra la etiqueta de ese nodo; antes se mostraban también las etiquetas de todos sus nodos conectados, dificultando la lectura en grafos densos.

- Las etiquetas del grafo se revelan de forma progresiva según el nivel de zoom, con aparición gradual de opacidad y priorizando los nodos más conectados; una etiqueta que colisionaría con otra ya visible se omite, en vez del criterio anterior de todo-o-nada según el número de nodos.

- Se corrige un problema de rendimiento real en el grafo: el orden de prioridad de las etiquetas se recalculaba en cada frame de renderizado (cada tick de scroll, cada píxel de arrastre), pese a ser constante mientras el grafo no cambia. Ahora se calcula una única vez al construir el modelo, y las etiquetas fuera de la zona visible se descartan antes de calcular colisiones.

- El panel derecho es ahora alcanzable con su botón de alternar también en las vistas de grafo y kanban, no solo en el editor; en el grafo muestra un resumen en vivo de notas y conexiones, y ya no quedan separadores verticales duplicados en el mecanismo de apertura.

- El modal de Knowledge Insights es ahora redimensionable y consistente en estilo y espaciado con el resto de modales de la aplicación.

- El texto renderizado de Live Preview (párrafos, encabezados, contenido revelado) usa ahora la misma fuente proporcional que el resto de la interfaz en vez de la fuente monoespaciada del editor; el texto fuente y el código siguen en monoespaciada.

- Las secciones de información de nota y backlinks del panel derecho empiezan ahora colapsadas por defecto en vez de expandidas. Se elimina además el bloque de ubicación/autor/URL de origen del panel: ninguna funcionalidad de la aplicación llega a escribir esos campos (solo se rellenaban editando el frontmatter YAML a mano), por lo que mostraban "-" permanentemente en la práctica totalidad de las notas.

- Un plugin puede ahora incluir librerías de terceros que el core no proporciona: los JAR colocados en un directorio `lib/` dentro del bundle entran en su classpath de compilación y se empaquetan dentro del propio JAR del plugin, que sigue siendo un único fichero instalable y eliminable desde el gestor. El empaquetado descarta los ficheros de firma de las dependencias (que si no harían que la JVM rechazara el JAR entero al cargarlo), concatena los registros `META-INF/services` en vez de sobrescribirlos, y descarta los `module-info.class`.

## [2.4.11] - 2026-08-02

- Se corrige una regresión de rendimiento en el panel Git de vaults grandes: el refresco ya no ejecuta consultas Git ni lecturas de contenido por cada archivo cambiado. La resolución de rutas y submódulos se realiza una vez por refresco, y los archivos sin seguimiento no se abren para calcular estadísticas opcionales.

## [2.4.10] - 2026-08-02

- La integración Git de vault se alinea con el flujo de Git estándar: los commits respetan el staging explícito por archivo, `Sync` ya no hace `git add -A` implícito y el primer `Push` configura el upstream de la rama actual.
- El panel Git valida y consulta el remoto de forma explícita, muestra la ausencia de upstream, limita estado/staging/historial a la ruta de la bóveda y refresca la bóveda tras un `Pull` correcto.
- Jylos deja de eliminar automáticamente `.git/index.lock`; si otro cliente Git mantiene el bloqueo, la operación falla de forma controlada sin tocar el repositorio.
- Las pruebas de Git cubren staging selectivo, repositorios padre con bóveda anidada, protección de `index.lock` y configuración de upstream contra un remoto temporal real.
- El espacio Git se rediseña como flujo de trabajo visible: cambios con acciones explícitas de preparar/quitar, estado y progreso de operaciones, registro de actividad redimensionable e instrucciones para conectar remoto, confirmar y hacer el primer push. Su carga inicial es local y estable; la consulta de red queda en `Actualizar`.
- Los vaults que son raíz de su repositorio pueden crear y cambiar ramas locales desde el panel Git; Jylos exige un árbol limpio y bloquea la acción para vaults anidados, evitando afectar repositorios padre.
- El panel Git distingue de forma explícita cambios preparados y sin preparar, incluso cuando un mismo archivo se modifica de nuevo después de prepararlo.
- Las acciones de preparar y quitar por archivo resuelven ahora las rutas respecto a la bóveda, también cuando esta vive dentro de un repositorio Git padre; el estado preparado se actualiza correctamente antes de confirmar o sincronizar.
- Los repositorios Git anidados registrados como submódulos se detectan de forma explícita: Jylos ya no informa falsamente de que sus cambios internos se han preparado. El panel los marca como bloqueantes hasta que se confirmen desde su propio repositorio.
- El `Push` a GitHub detecta antes de transferir blobs superiores a 100 MiB presentes en el historial, evitando fallos HTTP poco claros.
- Las transferencias Git remotas ya no se cancelan por un límite fijo de tiempo: el panel muestra el progreso nativo más reciente de Git y permite cancelar de forma explícita, terminando también los procesos auxiliares de la transferencia.

## [2.4.9] - 2026-08-01

- La documentación Javadoc queda saneada para el código principal: se corrigen errores de doclint, cabeceras HTML inválidas, tablas sin caption y contratos públicos incompletos en servicios, modelos, utilidades y records.

- `.gitignore` ignora explícitamente salidas de Javadoc (`apidocs/`, `javadoc/` y `target/site/apidocs/`) para evitar publicar documentación generada en el repositorio.

- README inglés y español documentan cómo generar Javadoc con `mvn -f jylos/pom.xml javadoc:javadoc` y dónde queda el resultado.

- El editor Markdown corrige el pegado duplicado de texto desde navegador/web y portapapeles enriquecidos: Jylos normaliza el pegado a una única inserción de texto plano controlada por el editor.

- El editor Markdown añade menú contextual nativo para copiar, cortar, pegar y seleccionar texto sin depender solo de atajos de teclado.

- El resaltado Markdown en vivo del editor queda desactivado temporalmente porque el pipeline anterior de estilos podía romper la edición de bloques de código fenced con triple backtick. Se prioriza estabilidad de escritura y ausencia de crashes hasta migrar o rehacer el resaltado con una implementación más robusta.

- El preview Markdown corrige la renderización de saltos de línea y caracteres de control invisibles que podían aparecer como cuadros en textos pegados desde fuentes externas.

- El arranque deja de preparar SQLite cuando la sesión activa usa vault filesystem; SQLite solo ejecuta backup e inicialización de esquema cuando es el backend seleccionado.

- El tema activo, incluidos snippets, se aplica antes del primer pintado de la ventana para evitar el flash inicial con estilo claro/base.

- El gestor de plugins respeta los plugins desactivados al reiniciar: un plugin marcado como deshabilitado en preferencias ya no se inicializa ni registra botones, menús, hooks o paneles durante el arranque.

- El gestor de plugins permite instalar JAR externos desde la interfaz, copiándolos al directorio de plugins del usuario, cargándolos cuando es posible y mostrando errores controlados si el JAR no es válido o el plugin ya existe.

- El gestor de plugins permite eliminar plugins instalados en el directorio del usuario, apagándolos, retirando sus aportaciones de UI, cerrando su classloader y borrando el JAR con confirmación previa.

- La documentación de plugins en inglés y español explica los nuevos flujos de instalación y eliminación desde el gestor y conserva la instalación manual como alternativa soportada.

## [2.4.8] - 2026-07-24

- El movimiento de documentos y carpetas pasa por `FolderService` y funciona de forma equivalente en SQLite y vault filesystem: documentos Markdown, canvas, PDFs, imágenes y adjuntos pueden moverse a carpetas, subcarpetas o raíz, preservando extensión, metadata y selección visible cuando corresponde.

- Los menús contextuales de notas/lista/cuadrícula y carpetas añaden `Mover a...`, con validación de raíz, nodos virtuales y movimientos cíclicos para evitar estados inválidos.

- El selector `Mover a...` ahora permite buscar carpetas y muestra rutas jerárquicas para distinguir destinos con el mismo nombre; el movimiento por arrastre refresca también la lista de notas y evita abrir el documento por accidente al iniciar el drag.

- Mover documentos en vault filesystem reindexa la caché de notas de forma dirigida, evitando una recarga completa del vault tras cada cambio de carpeta y manteniendo sincronizadas las pestañas abiertas cuando cambia el identificador del documento.

- Las escrituras principales del vault filesystem para Markdown, canvas y el sidecar de metadata usan escritura atómica con temporal en el mismo directorio y fallback controlado si el sistema de archivos no soporta `ATOMIC_MOVE`.

- El sidecar de metadata de adjuntos deja de tratar JSON corrupto como índice vacío: ahora falla de forma explícita y no destructiva para no sobrescribir metadata real por accidente.

- El guardado de canvas queda cerrado al flujo canónico `NoteService` + DAO; se elimina el fallback de escritura directa desde UI y se añade guarda para impedir que reaparezcan escrituras laterales de documentos del vault.

- La cobertura de integridad añade casos filesystem y SQLite para mover documentos/carpetas a raíz y subcarpetas, preservar metadata de canvas/PDF, rechazar ciclos y proteger sidecars corruptos.

- La ventana principal arranca maximizada de forma nativa, ocupando el espacio disponible del escritorio sin entrar en modo pantalla completa exclusivo.

- La apertura de la interfaz deja la barra de carpetas y la lista de notas en el mismo estado expandido que producen sus toggles, reutilizando la misma lógica de mostrar panel.

## [2.4.7] - 2026-07-17

- El refresh global vuelve a emitir el evento interno de notas refrescadas para que sidebar, índices y vistas suscritas invaliden cachés sin cambiar el filtro visible de la lista.

- La reconstrucción interna del árbol de carpetas ya no dispara navegación accidental durante el refresh global, preservando la carpeta visible en la lista de notas.

- El click derecho sobre notas o carpetas abre el menú contextual sin abrir la nota ni navegar de carpeta por accidente, incluyendo la vista de cuadrícula.

- Renombrar una nota Markdown desde una entrada ligera de listado ya no puede truncar el contenido real del archivo: el DAO filesystem recarga el cuerpo completo antes de persistir cambios de metadata o título.

- El menú contextual de carpetas en vault filesystem añade “Mostrar en el explorador de archivos”, alineado con la acción equivalente de documentos.

- Al refrescar un vault, una nota abierta eliminada externamente se cierra si está limpia; si tiene cambios sin guardar, Jylos la conserva abierta y avisa para evitar pérdida de contenido.

- Guardar una nota Markdown o Canvas que seguía abierta tras ser eliminada externamente recrea el documento en su ruta original, evitando que quede en un estado limbo sin persistencia real.

- Cerrar la ventana principal pasa ahora por la misma confirmación de cambios sin guardar que el resto de flujos de salida, permitiendo cancelar el cierre si el guardado falla o el usuario decide seguir editando.

- Los adjuntos binarios eliminados externamente ya no simulan un guardado correcto ni se recrean como archivos vacíos al renombrarlos desde Jylos.

- El guardado con `editorHooks.applyBeforeSave(...)` deja de reescribir el editor antes de confirmar persistencia: si el hook transforma contenido, la UI solo se sincroniza tras un guardado exitoso, evitando falsos guardados y reduciendo efectos extraños en el historial de deshacer.

- La toolbar inferior del editor añade botones visibles de `Deshacer` y `Rehacer` al inicio de la barra de formato, alineados con el flujo habitual de edición.

## [2.4.6] - 2026-07-16

- Los metadatos de la versión en tiempo de compilación ahora provienen del filtrado de Maven (`release.version`) en lugar de los recursos de la aplicación codificados, por lo que las versiones de CI etiquetadas incorporan la versión de la aplicación correspondiente.

- Las compilaciones de versiones de GitHub Actions inyectan la etiqueta semántica de la versión en los scripts de empaquetado nativos y de Maven.

- El workflow de release usa la propiedad Maven `revision` desde el tag, evitando tener que editar `pom.xml` manualmente y garantizando que los JAR generados lleven el mismo número de versión que la release.

- Las releases publican también `jylos.jar` y `jylos-uber.jar` como assets oficiales con nombres estables, evitando duplicados innecesarios y permitiendo usar tanto `releases/latest/download/...` como URLs de tags concretos.

- El catálogo JBang apunta ahora a `releases/latest/download/jylos-uber.jar`, de modo que `jbang jylos@RGiskard7/jylos` usa siempre el uber-JAR de la última release sin mantener URLs hardcodeadas por versión.

- Las notas de release generadas desde CI ya no añaden automáticamente el aviso final sobre paquetes Windows sin firmar y empaquetado macOS desactivado.

- Jylos ahora comprueba las versiones de GitHub al iniciarse y muestra una pequeña notificación no bloqueante en la aplicación cuando hay una versión pública más reciente disponible.

- El aviso visual de nueva versión pasa a ser un toast compacto y deja un indicador persistente en la barra inferior para volver a abrir la descarga sin molestar durante el trabajo.

- El menú **Ayuda** incluye ahora **Buscar actualizaciones...**, usando el mismo comprobador de releases y mostrando feedback explícito si no hay actualización o si GitHub no se puede consultar.

- Los workflows de CI ejecutan los tests JavaFX de Ubuntu bajo `xvfb-run`, evitando bloqueos en tests FXML/UI dentro de runners headless.

- El workflow de release usa `bash` para los comandos Maven con propiedades `-D...` y para scripts `.sh`, evitando errores de PowerShell en Windows y permisos de ejecución en Linux/macOS.

- El empaquetado Windows corrige la detección de JARs de plugins y genera el classpath de plugins mediante archivo Maven, evitando fallos de PowerShell con colecciones de un solo elemento y errores `package javafx... does not exist`.

- El workflow de release desactiva temporalmente el empaquetado macOS ARM en la matriz para evitar colas de varias horas en GitHub-hosted runners, manteniendo el bloque DMG documentado y listo para reactivarse.

- Nueva guía `docs/CICD.md` en inglés, con versión española en `docs/es/CICD.md`, documentando el flujo real de PR, pull de `main`, creación de tag, publicación automática, reintentos de release y estado actual de firmas.

- README principal, README español y documentación de build/packaging alinean sus índices y ejemplos de artefactos con la nueva documentación CI/CD y evitan rutas hardcodeadas a versiones antiguas.

- La documentación técnica mantiene ahora inglés como fuente principal en `docs/` y espejo español en `docs/es/`, con enlaces cruzados por documento y regla explícita en `AGENTS.md` para mantener ambas versiones sincronizadas.

- Los smoke tests JavaFX de FXML usan ahora un timeout más realista para runners Windows fríos, evitando falsos negativos al cargar `EditorView.fxml` durante CI.

## [2.4.0] - 2026-07-10

Release centrada en **fiabilidad del canvas**, **persistencia segura de metadata en vault filesystem**, **mejor compatibilidad con Obsidian**, y una pasada de rendimiento sobre **preview Markdown** y flujos calientes de apertura/listado.

### Canvas y compatibilidad con Obsidian

- **Canvas más completo y usable**: se añadieron nodos de archivo, mejoras en nodos embebidos, etiquetas y colores de aristas, controles laterales más cercanos al flujo de Obsidian y ajustes de interacción para conectar elementos con menos fricción.
- **Aristas más robustas**: se revisó la creación de conexiones entre nodos y grupos, evitando estados donde los elementos quedaban difíciles de mover o seleccionar tras activar el modo de conexión.
- **Edición externa más fiable**: al reabrir documentos desde un vault filesystem, Jylos vuelve a consultar el estado real del archivo para reflejar cambios hechos desde Obsidian u otras herramientas cuando corresponde.
- **Persistencia de `.canvas` segura**: los cambios de metadata como favorito/fijado ya no pueden sobrescribir un canvas real con contenido vacío procedente de una nota ligera de listado.
- **JSON de canvas compatible**: la normalización del documento se limita a guardados reales de canvas, preservando estructura válida y evitando escrituras innecesarias.

### Metadata de documentos en filesystem

- **Favoritos y fijados unificados por tipo de documento**: Markdown, canvas y adjuntos binarios comparten el mismo flujo de negocio en UI/service, con persistencia específica encapsulada en la capa filesystem.
- **Sidecar privado para adjuntos**: la metadata de documentos que no pueden contener frontmatter se guarda en `.jylos/document-metadata.json`, sin modificar binarios ni mezclar lógica de persistencia en la UI.
- **Markdown sigue usando frontmatter**: las notas `.md` mantienen su modelo compatible con vaults Markdown/Obsidian.
- **Cache como aceleración, no fuente de verdad**: al leer documentos completos, la metadata se obtiene desde su persistencia real para evitar estados visuales falsos tras cerrar/reabrir.
- **Cobertura de regresión**: se añadieron tests para persistencia de canvas, metadata filesystem, restauración/cache y contratos DAO.

### Rendimiento y preview Markdown

- **Preview más ligera en notas comunes**: `highlight.js` solo se carga cuando el HTML contiene bloques de código.
- **KaTeX bajo demanda**: los assets de fórmulas matemáticas se cargan únicamente cuando la nota contiene delimitadores LaTeX.
- **Soporte de fórmulas LaTeX** en preview Markdown mediante KaTeX offline.
- **Menos trabajo al abrir/listar en filesystem**: ajustes en lectura ligera, cache y rutas calientes para reducir I/O innecesario en vaults grandes.
- **Espaciado de preview ajustado**: se redujo margen extra al inicio/final del documento renderizado.
- **Visor PDF más escalable**: los PDFs ya no rasterizan todas las páginas al abrirse; ahora se abre el documento, se crean placeholders ligeros, se renderizan bajo demanda las páginas cercanas al viewport con una cache LRU pequeña, se calcula la página visible por posición real del viewport, se prioriza esa zona aunque el usuario haga scroll rápido y se recuerda la posición de scroll por documento durante la sesión. Esto reduce memoria, bloqueo inicial y lag en documentos grandes.

### UI, i18n y documentación

- **Vistas de adjuntos más consistentes**: se añadieron acciones de favorito/fijado donde faltaban y se alinearon con el flujo general del editor.
- **Menús contextuales más completos**: se amplió el soporte de acciones sobre documentos desde la lista.
- **Menú superior más integrado con el sistema**: el `MenuBar` usa la barra nativa del SO cuando JavaFX lo soporta, liberando espacio vertical en macOS sin cambiar el comportamiento en Windows/Linux.
- **Creación de canvas desde carpetas**: el menú contextual de una carpeta ahora incluye `Nuevo Canvas` debajo de `Nueva Nota`, creando el canvas directamente en esa carpeta.
- **Internacionalización documentada**: nueva guía para añadir idiomas y ajustes en bundles EN/ES.
- **Documentación y tooling actualizados a `2.4.0`**: `pom`, metadatos de aplicación, scripts de packaging, README, docs operativas, web landing y catálogo JBang.
- **Comentarios de intención revisados** en zonas sensibles: metadata filesystem, protección frente a sobrescritura de canvas y carga lazy de assets del preview.
- **Pulido final de UI**: botones de cierre en Graph/Kanban neutralizados y alineados con el resto de toolbars, scrollbar vertical real en el editor RichTextFX y scrollbar visible en el visor PDF.

## [2.3.0] - 2026-07-04

Release centrada en el **cierre del saneamiento arquitectónico**, la **normalización del wiring de la UI**, el **endurecimiento de guardas y contratos internos**, y un pulido importante de **temas, snippets CSS, overlays y diálogos** para dejar el proyecto en un estado más coherente de cara a una release pública.

### Arquitectura y saneamiento

- **Fronteras UI/service más claras**: se consolidó el uso de `TagService`, `FolderService` y `NoteService` como owners de sus workflows reales, reduciendo atajos desde la UI hacia DAOs cuando ya existía una capa de servicio válida.
- **Composición UI más explícita y homogénea**: controladores y supports principales quedaron alineados alrededor de wiring explícito, callbacks tipados y responsabilidades mejor delimitadas.
- **`AppContext` eliminado del flujo operativo**: se cerró su uso como atajo global, reforzando dependencias explícitas y eliminando residuos del patrón anterior.
- **`EventBus` más acotado**: se movieron flujos UI uno-a-uno hacia callbacks directos y se reservaron los eventos para fan-out real, coordinación shell y extensibilidad.
- **Taxonomía de `ui/controller` saneada**: separación de helpers, supports, stores y catálogos con naming y ubicación más consistentes, sin rehacer media arquitectura.
- **Guardas arquitectónicas reforzadas**: nuevos tests y reglas para evitar regresiones en composición UI, límites service/data, uso de `EventBus` y ownership de tags.

### Implementación y mantenimiento

- **MainController más limpio** dentro de su núcleo legítimo de coordinación, extrayendo flujos secundarios a supports cohesionados sin fragmentar su rol shell.
- **Servicios e índices más coherentes**: mejor separación entre negocio, infraestructura técnica e índices/cachés, con documentación normativa actualizada.
- **Cambio de vault sin reinicio en modo filesystem**: `filesystem -> filesystem` ahora rehace la sesión activa en caliente con confirmación de cambios sin guardar, cierre limpio de tabs, rewire de servicios/controladores, invalidación de índices/cachés y protección frente a callbacks tardíos del vault anterior; `sqlite <-> filesystem` sigue requiriendo reinicio.
- **Ajustes de robustez en filesystem/SQLite**: mejoras incrementales en carga de vault, refrescos, cachés, concurrencia y coherencia post-restore.
- **Acceso persistente más consistente**: se sincronizó mejor el acceso concurrente a la base de datos entre DAOs y se pulieron consultas calientes y resolución de nombres de archivo en SQLite.
- **Backlinks, índices y tareas internas más sólidos**: se ajustaron suscripciones, tareas y flujos incrementales para reducir estados intermedios frágiles.
- **Plugins y overlays alineados** con el modelo saneado de wiring y publicación de acciones.

### UX, theming y diálogos

- **Temas y snippets CSS** integrados de forma más consistente en overlays y diálogos visibles, evitando superficies que se quedaban con estilo por defecto.
- **Botonera unificada**: colores, bordes, hover y estados activos se normalizaron para reducir inconsistencias visuales entre core, overlays y plugins.
- **Nuevo color principal** más legible: se sustituyó el acento anterior por una variante más oscura y con matiz violeta para asegurar contraste correcto con texto blanco.
- **Command Palette y Quick Switcher** más integrados con el sistema real de temas y snippets.
- **Pulido de modales**: mejor coherencia visual en inputs, tabs, botones y fondos en diálogos clave como Preferencias, Acerca de, Git Sync y paneles de análisis.
- **Indicadores y microdetalles UI** revisados: conteo canónico en barra inferior, estado de guardado del editor más estable y ajustes en headers y empty states.

### Rendimiento percibido

- **Menos trabajo inútil en editor/preview**: la preview ya no se re-renderiza cuando no está visible y el debounce de refresco se suavizó para reducir tirones con `WebView` y Markdown pesado.
- **Syntax highlighting más conservador**: ajuste de debounce para aliviar recalculados agresivos en notas medianas y grandes.

### Documentación y distribución

- **Documentación técnica y de usuario actualizada** para reflejar el estado saneado de la arquitectura, el uso de JBang, el empaquetado y el flujo de lanzamiento.
- **Versión alineada a `2.3.0`** en `pom`, metadatos de app, scripts de packaging, README, docs operativas y catálogo JBang.

## [2.2.0] - 2026-06-25

Esta versión gira en torno a **Canvas** (visor → editor compatible con Obsidian), **transclusión** y **enlaces enriquecidos**, y un refuerzo importante de las **notas privadas** (modelo de desbloqueo por-nota/global, indicadores visuales y protección frente a borrado/exportación), además de varias correcciones de listas/paneles.

### Feat: Canvas — grupos al estilo Obsidian (mover contenido, renombrar, alinear)

- **El grupo arrastra su contenido**: al mover un grupo, los nodos cuyo centro está dentro de él se desplazan con el grupo (la pertenencia es geométrica y se calcula al empezar el arrastre).
- **Renombrar el grupo**: doble clic sobre un grupo edita su etiqueta in situ (Enter o perder foco confirma, Esc cancela).
- **Redimensionar**: el grupo se redimensiona con el mismo tirador de esquina que el resto de nodos.
- **Alinear miembros**: el menú contextual del grupo añade un submenú **Alinear** (izquierda / centrar horizontal / derecha / arriba / centrar vertical / abajo) que coloca sus nodos internos respecto a su caja envolvente común.
- **Tests**: `CanvasModelTest` +1 — `setNodeLabel` asigna y limpia la etiqueta. 257/257 verdes.

### Fix: Canvas — color de marco completo y tirador de redimensión visible

- **Color = marco completo**: colorear un nodo o grupo ahora tiñe **todo el borde** (los cuatro lados), como en Obsidian, en vez de solo una barra a la izquierda.
- **Redimensión usable**: el tirador de la esquina inferior derecha ahora es **visible** — era un nodo no gestionado en el `Pane`, que se quedaba a 0×0 (invisible aunque agarrable de casualidad); ahora se dibuja como un **punto circular** de 16 px (acento, borde blanco, sombra, realce al pasar el ratón) dentro de la esquina. Disponible en **todos los tipos de nodo** (texto, fichero, enlace y grupo).

### Feat: Canvas — eliminar desde el menú contextual y grupos usables

- El menú contextual de un **nodo** o una **arista** incluye ahora **Eliminar** (además del selector de color).
- **Nodos de grupo** rediseñados: fondo translúcido (visibles y arrastrables por toda su área, no solo por el borde) y etiqueta por defecto al crearlos, de modo que "Añadir grupo" produce un grupo claramente visible.

### Feat: Canvas — más paridad con Obsidian (flechas, redimensionar, color, nodos enlace/grupo)

- **Flechas en las aristas**: cada arista dibuja una punta de flecha en el extremo destino, orientada según la dirección (como Obsidian).
- **Redimensionar nodos**: el nodo seleccionado muestra un tirador en su esquina inferior derecha; arrastrarlo cambia el tamaño (con mínimo y clip redondeado sincronizados) y se persiste como `width`/`height` enteros.
- **Color de nodo y arista**: clic derecho sobre un nodo o una arista abre un selector con los 6 presets de Obsidian (1–6) y "Sin color"; se guarda en el campo `color` (o se elimina al limpiar).
- **Crear nodos de enlace y grupo**: nuevos botones en la barra — enlace (pide la URL) y grupo (rectángulo etiquetado) — además del nodo de texto ya existente.
- **Tests**: `CanvasModelTest` +3 — `addLinkNode`/`addGroupNode`, `resizeNode` (redondeo) y `setNodeColor`/`setEdgeColor` (asignar y limpiar). 256/256 verdes.

### Feat: notas privadas — indicador en el editor y protección en exportación

- **Indicador en el editor**: las notas privadas muestran un candado junto al título — cerrado cuando está bloqueada (🔒) y abierto cuando es legible esta sesión. (En la lista ya aparece el candado.)
- **Exportación protegida**: el export individual de una nota privada se bloquea con aviso (hazla normal primero), y el "exportar bóveda" **omite** las notas privadas, de modo que su contenido nunca se vuelca en claro a una carpeta sin proteger.

### Feat: notas privadas — desbloqueo por-nota vs global, toggle en el menú contextual, protección de borrado

Mejoras de usabilidad y lógica del cifrado, manteniendo el modelo AES-GCM/PBKDF2 existente:

- **Desbloqueo por-nota vs global**: al abrir una nota privada bloqueada y meter la contraseña, ahora se desbloquea **solo esa nota** (las demás siguen 🔒). El desbloqueo de **todas** las notas es una acción explícita: nuevo **Herramientas → Desbloquear Notas Privadas**. Internamente `EncryptionService` separa "tener la clave" (`hasKey`, necesaria para cifrar/descifrar) de la revelación: `revealNote(id)` (una), `unlock()` (todas) y `canRead(id)` como puerta de lectura.
- **Convertir privada/normal desde la lista**: el menú contextual de una nota incluye **Hacer Privada** / **Hacer Normal (Descifrar)** según su estado, operando sobre esa nota concreta (pide la contraseña solo si hace falta para cifrar/descifrar).
- **Las notas privadas no se pueden eliminar**: el borrado se bloquea (esté la nota bloqueada o no) en el punto central `deleteNote`, y la opción "Mover a papelera" aparece deshabilitada en el menú contextual de notas privadas. Para borrarla hay que **hacerla normal** primero, evitando perder una nota cifrada por un descuido.
- **Indicador visual**: las notas privadas muestran un **icono de candado** en la lista. Al **bloquear** (lock) la nota abierta se recarga directamente a 🔒 (ya no rebota a un prompt de desbloqueo).
- **Robustez**: cifrar/descifrar y el guard anti-sobrescritura usan `hasKey()` en vez del estado global, de modo que una nota revelada individualmente se guarda re-cifrada correctamente; descifrar el historial también usa `hasKey()`.
- **Tests**: `EncryptionServiceTest` +4 — reveal por-nota no es desbloqueo global, unlock global, `acquireKey` sin revelar, y `lock` limpia clave y revelaciones. 253/253 verdes.

### Fix: notas cifradas — fuga de ciphertext en listados, pérdida de datos al desmarcar, y favoritos

Tres correcciones de la auditoría de cifrado/favoritos:

- **Confidencialidad**: las vistas por **carpeta** y por **etiqueta** (y la búsqueda dentro de carpeta) mostraban el cuerpo cifrado en crudo (`JENC1:…`) como vista previa de una nota privada. `getAllNotes` ya lo sustituía por el candado 🔒, pero `getNotesByFolder`/`getNotesByTag` no. Ahora todos los listados pasan por un mismo helper `scrubEncryptedForList`, así que **ningún listado expone ciphertext** (en SQLite y en bóveda).
- **Pérdida de datos**: al **desmarcar como privada** una nota que estaba abierta bloqueada (el editor mostraba 🔒), se guardaba el placeholder `🔒` como contenido en claro, destruyendo el cuerpo. Ahora `handleTogglePrivate` detecta el placeholder y recupera el contenido real (descifrado) del almacén antes de guardar, y **recarga el editor** para reflejar el nuevo estado.
- **Favoritos**: marcar/desmarcar favorito desde la **lista** de notas no refrescaba el panel de Favoritos del sidebar (la ruta antigua usaba un evento que no disparaba ese refresh). Ahora publica `NoteSavedEvent` —el flag se persiste de verdad—, igual que el botón del editor, y el panel se actualiza en vivo (ambos modos).
- **Tests**: `FileSystemDAOContractTest` +1 — los listados por carpeta y `getAllNotes` sustituyen el cuerpo cifrado por el placeholder. 249/249 verdes.

### Fix (tests): `EncryptionServiceTest` destruía la configuración real de contraseña maestra

`EncryptionServiceTest` usaba el **mismo nodo de Preferences que la app** (`userNodeForPackage(EncryptionService.class)`) y borraba `enc.salt`/`enc.verifier` en cada `@BeforeEach`/`@AfterEach`. Ejecutar `mvn test` **eliminaba la contraseña maestra del usuario** (salt + verificador), dejando `isConfigured()` en `false`: la app dejaba de pedir desbloqueo al abrir notas privadas y volvía a pedir crear contraseña maestra. Ahora el test **respalda los valores reales en `@BeforeAll` y los restaura en `@AfterAll`**, de modo que la suite ya nunca toca la configuración del usuario.

### Feat: Canvas — edición Fase 2 (mover/crear/editar/borrar nodos, conectar/borrar aristas, guardar)

Edición completa sobre el visor de canvas:

- **Mover nodos**: arrastra un nodo para reposicionarlo; las aristas conectadas le siguen en tiempo real. Un clic simple no mueve (sigue abriendo nota/enlace con doble clic).
- **Crear nodo de texto**: botón **+** en la barra; crea un nodo en el centro de la vista y abre directamente su edición.
- **Editar texto en el nodo**: doble clic en un nodo de texto lo convierte en un editor in situ; se confirma con **⌘+Enter** o al perder el foco, y se cancela con **Esc**. El resto del tiempo el nodo muestra la **previsualización** renderizada.
- **Conectar nodos (aristas)**: botón **conectar** en la barra activa el modo conexión (cursor en cruz); clic en el nodo origen y luego en el destino dibuja la arista, eligiendo automáticamente los lados que se miran según la posición. Se pueden encadenar varias; **Esc** o clic en el fondo cancela.
- **Borrar arista**: clic sobre una arista la selecciona (resaltada en color de acento) y **Supr/Backspace** la elimina.
- **Borrar nodo**: selecciónalo (clic simple, resaltado con halo de acento) y pulsa **Supr/Backspace**; se eliminan también las aristas conectadas a él.
- **Crear un canvas nuevo**: desde **Archivo → Nuevo Canvas**, el command palette (*New Canvas*) o el menú contextual de la barra; crea un `.canvas` vacío en la carpeta actual y lo abre. Solo en modo vault Markdown (un canvas es un fichero del vault); en modo SQLite avisa. El `NoteDAOFileSystem` ahora reconoce adjuntos al crear: escribe el contenido en crudo conservando la extensión (sin `.md` ni frontmatter).
- **Barra de herramientas**: añadir nodo, conectar, zoom +/−, **ajustar al contenido**, y **Guardar** (se habilita solo cuando hay cambios).
- **Guardado fiel** (`.canvas`): nuevo `CanvasModel.Document`, un documento mutable respaldado por el JSON original; al guardar se actualizan solo los campos tocados (p. ej. `x`/`y`, redondeados a enteros como Obsidian) y se **preservan los campos desconocidos** → round-trip seguro con Obsidian.
- **Scroll en nodos**: los nodos de nota/texto largos ahora se pueden **desplazar con la rueda** (sin hacer zoom del lienzo); arrastrar el nodo sigue moviéndolo y la rueda sobre el fondo sigue haciendo zoom.
- **Tests**: `CanvasModelTest` +7 — `moveNode`/`addTextNode`/`setNodeText`/`removeNode` (borra también sus aristas), `addEdge` (lados en blanco omitidos)/`removeEdge`, y round-trip que preserva campos desconocidos; `FileSystemDAOContractTest` +1 — crear un adjunto `.canvas` escribe JSON en crudo sin frontmatter ni `.md`. 248/248 verdes.

### Feat: visor de Canvas (`.canvas`, compatible Obsidian) — Fase 1

Abre y visualiza ficheros **JSON Canvas** (`.canvas`) del vault, el formato de lienzo de Obsidian. Esta primera fase es **solo lectura** (la edición —crear/mover/conectar/guardar— vendrá en una fase posterior).

- **Apertura**: los `.canvas` del vault ahora aparecen en la lista de notas (como un adjunto más) y se abren en un **visor de lienzo infinito** con **zoom** (rueda, hacia el cursor) y **pan** (arrastrar el fondo); se ajusta al contenido al abrirse.
- **Render**: nodos de **texto**, **fichero**, **enlace** (clic abre el navegador) y **grupo** (rectángulo etiquetado), más las **aristas** entre nodos con su lado/etiqueta. Respeta los **colores** de Obsidian (presets 1–6 y `#rrggbb`). Los nodos se renderizan con controles JavaFX (texto legible), no sobre un Canvas.
- **Contenido en los nodos**: los nodos de **imagen** muestran la imagen incrustada; los de **nota** muestran su título + el cuerpo **renderizado como previsualización** (no el Markdown en crudo), y los de **texto** renderizan su Markdown — encabezados, negrita/cursiva, código, listas y citas. Doble clic en un nodo de nota la abre. El contenido se recorta al tamaño del nodo. (Editar el texto del nodo —ver/editar la fuente— llegará con la fase de edición.)
- **Render Markdown sin WebView**: nuevo `util/MarkdownMini`, que reutiliza el parser CommonMark del proyecto y construye nodos JavaFX (`TextFlow`) con estilo. Se usa en los nodos del canvas porque un `WebView` por nodo no compone bien en una superficie con zoom/pan (y evita su coste de memoria).
- **Distinción en la lista**: los `.canvas` usan ahora un icono propio (rejilla, `fth-grid`) para diferenciarlos de notas e imágenes/PDF.
- **Arquitectura**: nuevo `util/CanvasModel` (parseo tolerante del JSON con Gson — nueva dependencia, justificada para un formato JSON externo; entradas malformadas se descartan sin romper el documento) y `ui/components/CanvasView` (visor con pan/zoom). Se integra en el flujo de adjuntos existente: `AttachmentType` reconoce `.canvas` y `EditorController` enruta al visor (igual que PDF/imágenes). Estilado con variables de tema (claro/oscuro). 
- **Tests**: `CanvasModelTest` (4) — parseo de nodos/aristas, entradas vacías/ inválidas, descarte de entradas malformadas, defaults numéricos. 240/240 verdes.

### Feat: transclusión de notas (embeds `![[ ]]`)

Permite **incrustar** el contenido de otra nota (o una de sus secciones) dentro de la vista previa, estilo Obsidian. Escribe `![[Nota]]` para embeber la nota entera o `![[Nota#Encabezado]]` para una sección.

- **Render**: el embed se muestra como un bloque con un encabezado clicable (abre la nota origen) y el cuerpo renderizado (Markdown completo: encabezados, listas, código, etc.). Los `[[wiki-links]]` dentro del embed también se resuelven.
- **Secciones**: `#Encabezado` extrae desde ese encabezado hasta el siguiente del mismo nivel o superior.
- **Seguridad/robustez**: recursión acotada (profundidad máx. 3) con detección de ciclos por rama, de modo que `A → B → A` o cadenas profundas degradan a un aviso en vez de colgarse. Notas/secciones inexistentes muestran un placeholder discreto. Todo el texto incrustado se escapa.
- **Arquitectura**: nuevo `util/Transclusion` (puro y testeable: recibe un resolutor `título → contenido`). Se integra en `MarkdownPreview` **antes** de los wiki-links (porque `![[X]]` contiene `[[X]]`) usando tokens-placeholder que se reinyectan tras CommonMark — evita los problemas de meter HTML en bloques Markdown. El contenido se resuelve con el `NoteService` vivo mediante wiring explícito, igual que `NoteTitleIndex`.
- **Creación**: se teclea `![[` (el autocompletado de `[[` existente la cubre); sin botón nuevo, coherente con cómo se crean los wiki-links.
- **CSS** del embed en ambos temas. **Tests**: `TransclusionTest` (8) — expansión, secciones, ciclos, profundidad, nota/sección ausente, wiki-links internos, anidamiento. 236/236 verdes.

### Fix: el árbol de carpetas y la lista de notas perdían la selección al refrescarse

Al refrescarse (p. ej. cuando termina la carga en segundo plano del vault, o tras una recarga), tanto el árbol de carpetas como la lista de notas **borraban la selección y el scroll** y volvían al root/arriba — algo más visible al usar transclusión, porque resolver el contenido de los embeds toca la caché de notas en cada render del preview.

- **Árbol de carpetas**: `applyFolderTreeBuildResult` recuerda la carpeta seleccionada y la vuelve a seleccionar (con scroll) tras reconstruir.
- **Lista de notas**: cada recarga hacía `clearSelection()` + `setAll()` (instancias nuevas), reseteando selección y scroll. Ahora un helper `applyNotesPreservingSelection` mantiene la nota seleccionada y su scroll **cuando sigue presente** (refresco del mismo contexto); al navegar a otra carpeta/etiqueta la nota anterior no está y la selección se limpia sola, como antes.
- En ambos casos la re-selección está **guardada** para no republicar el evento (no re-navega ni recarga el editor, preservando el cursor/los cambios sin guardar). Beneficia a cualquier refresco, no solo a la transclusión.

### Fix: la lista central de notas se vaciaba al (auto)guardar

Al guardar (sobre todo en cada autoguardado mientras editabas), la lista central de notas se quedaba **vacía** hasta navegar a otra carpeta. Causa (diagnosticada con trazas): guardar disparaba **dos** recargas de la lista — una desde `handleSave` y otra desde la reconstrucción del árbol de carpetas (que `NoteSavedEvent` provocaba → reselección de carpeta → segundo `loadNotesForFolder`). Las dos cargas competían y la segunda, que por una race del prune de la caché durante la reescritura del fichero devolvía 0 notas, llegaba la última y **sobrescribía** el resultado correcto.

- **`handleSave` ya no recarga la lista central**: guardar el contenido no cambia qué notas hay en la carpeta, así que era una recarga redundante.
- **`NoteSavedEvent` ya no reconstruye el árbol de carpetas** (su estructura/conteos no cambian al guardar contenido), eliminando la segunda carga; solo se refrescan Recientes/Favoritos, cuyo orden sí puede cambiar.
- Defensa en profundidad en el prune (`pruneStaleCacheEntries`): actualiza primero y borra solo las claves obsoletas (nunca deja la caché vacía en una ventana intermedia) y **se salta la pasada si fuera a vaciar la caché entera** por un fallo transitorio del filesystem.

### Fix: las listas de Recientes/Favoritos del sidebar parpadeaban vacías

`applyRecentNotes`/`applyFavoriteNotes` hacían `clear()` + `add()` en bucle sobre la lista observable enlazada a la `ListView`, así que en **cada recarga** (p. ej. tras cada autosave, que dispara `NoteSavedEvent` → el sidebar recarga recientes/favoritos) la lista se veía **vaciar y rellenar** (parpadeo). Más visible al editar transclusiones, porque uno se detiene en el popup de autocompletado de `![[`/`[[` y, durante esa pausa, salta el autosave. Ahora se usa `setAll(...)` (reemplazo atómico), que no parpadea.

### Feat: rich links (tarjetas de enlace)

Convierte una URL en una **tarjeta visual** (título, descripción, miniatura y dominio) en lugar de un enlace plano.

- **Cómo se usa**: botón en la barra de formato del editor (icono marcador), comando **Insert Rich Link** en la paleta (`Ctrl+P`) o acción de menú. Pega una URL → se descarga su metadata en segundo plano (nunca bloquea la UI) → se inserta un bloque que se renderiza como tarjeta en la vista previa.
- **Formato en disco**: bloque de texto plano `::: rich-link` con `url/title/description/image/siteName`, legible y portable; solo `url` es obligatorio. Degrada a texto legible en cualquier otro editor.
- **Metadata**: `RichLinkService` descarga la página (timeout, User-Agent de navegador, tope de 512 KB) y extrae OpenGraph (`og:title/description/image/site_name`) con fallback a `<title>`, meta description y el host. Ante cualquier fallo inserta una tarjeta mínima (URL + dominio), sin lanzar excepción.
- **Enlaces externos**: al pulsar una tarjeta (o cualquier enlace `http(s)` del preview) se abre en el **navegador del sistema** vía el nuevo `SystemBrowser` (valida el esquema; usa `ProcessBuilder`, sin shell), en lugar de navegar dentro del WebView.
- **Arquitectura**: `util/RichLinks` (formato + parseo OpenGraph + render a tarjeta, puro y testeable), `service/RichLinkService` (única parte con red), `util/SystemBrowser`; integración en el pipeline de `MarkdownPreview` (antes de CommonMark, como los wiki-links) con CSS de tarjeta en ambos temas; acción `RICH_LINK` en `SystemActionEvent` cableada en editor, paleta y barra de formato.
- **i18n** EN/ES con paridad (`dialog.rich_link.*`, `tooltip.format.rich_link`).
- **Tests**: `RichLinksTest` (10) — OpenGraph + fallbacks, generación/round-trip del bloque, render a tarjeta, **escapado de HTML** e imágenes solo `http(s)` (seguridad); `SystemBrowserTest` (2) — rechazo de esquemas no `http(s)`. 228/228 verdes.

### Fix: los enlaces de la vista previa no abrían (bug latente)

Al pulsar un wiki-link o un enlace externo en la vista previa no ocurría nada. Causa (preexistente, no introducida por los rich links): el puente JS→Java `window.javaApp` se exponía desde una clase `private`, y JavaFX WebView **solo puede invocar métodos de una clase `public`** desde JavaScript, así que las llamadas fallaban en silencio. Se hace `public` la clase `PreviewJavaBridge`. Ahora los wiki-links abren la nota y los enlaces `http(s)` (incluidas las tarjetas rich-link) abren en el navegador del sistema.

### Fix: texto ilegible en la fila seleccionada de la paleta de comandos / quick switcher

La fila seleccionada usa texto blanco sobre fondo de acento, pero los manejadores de *hover* instalados cuando la fila no estaba seleccionada **no se limpiaban** al seleccionarse; al pasar el ratón por encima cambiaban el fondo al de hover (gris muy claro en tema claro) dejando el texto blanco → invisible. Se limpian los manejadores de ratón en el estado seleccionado, en `CommandPalette` y `QuickSwitcher`.

### Feat: snippets CSS por usuario (estilo Obsidian)

Permite retocar la interfaz con pequeños ficheros `.css` propios que se superponen al tema activo, sin tener que crear un tema completo. Funciona con temas integrados y externos.

- **Cómo funciona**: coloca ficheros `.css` en la carpeta `snippets/` (en `<appData>/snippets`, creada al arrancar) y actívalos desde **Preferencias → Snippets CSS**. Cada snippet activo se añade a la escena **después** del tema, así que sus reglas tienen prioridad. La activación se guarda en preferencias y se reaplica al arrancar.
- **UI**: la sección en Preferencias lista los snippets disponibles con casillas, más botones **Abrir carpeta** y **Recargar** (re-escanea sin cerrar el diálogo, conservando tu selección).
- **Seguridad**: el nombre de un snippet debe ser un fichero `.css` simple (sin separadores de ruta ni `..`), de modo que nunca puede apuntar fuera de su carpeta. Un snippet activado que ya no exista se ignora sin romper el arranque.
- **Arquitectura**: nuevo `CssSnippetCatalog` (descubre/valida/resuelve, espeja `ThemeCatalog`); `ThemeCommand.applyTheme` añade los snippets tras el tema y los limpia al reaplicar (rutas que contienen `/snippets/`); persistencia vía `UiPreferencesStore` (`ui.snippets.enabled`); carpeta `snippets/` creada por `AppDataDirectory`.
- **Snippets adaptables al tema**: Jylos marca el root de la escena con la clase `theme-dark` / `theme-light` (igual que las clases de `body` de Obsidian), de modo que un único snippet puede servir para claro y oscuro vía `.root.theme-dark { … }` / `.root.theme-light { … }`.
- **Ejemplos incluidos**: nueva carpeta `snippets-examples/` con tres snippets **adaptables** (cada uno con variante clara y oscura) — **Atom One**, **Nord** y **Solarized** — más un README con la guía de instalación y la lista de variables para crear los propios. (La carpeta runtime `jylos/snippets/` sí está en `.gitignore`, como `data/`/`logs/`: contiene los snippets activos del usuario; los ejemplos versionados viven en `snippets-examples/`.)
- **i18n** EN/ES con paridad (`dialog.preferences.css_snippets*`).
- **Tests**: `CssSnippetCatalogTest` (6 casos) — validación de nombres (incluye intentos de traversal), escaneo/orden/deduplicación y resolución de activos saltando los ausentes. 216/216 verdes.

### Fix: texto de checkboxes invisible en modo oscuro

Las etiquetas de los `CheckBox`/`RadioButton` no son nodos `.label`, así que sin un color explícito su texto caía al valor por defecto de la plataforma (oscuro) y resultaba **invisible sobre el fondo oscuro** — visible, p. ej., en el diálogo de Preferencias. Se añade una regla global en el tema oscuro (`.check-box, .radio-button { -fx-text-fill: -fx-text-main }`). El tema claro no se ve afectado (su texto por defecto ya contrasta).

### Fix: contador de columnas Kanban ilegible (negro sobre acento)

El badge con el número de tarjetas (`.kanban-lane-count`) se pintaba con texto oscuro sobre la píldora de color de acento en todos los temas. Causa: `.kanban-lane-count` y la regla global `.label` tienen la **misma especificidad** y, al ir `.label` después en la hoja, ganaba y forzaba su color de texto. Se sube la especificidad del badge a `.label.kanban-lane-count` en ambos temas, de modo que recupera `-fx-accent-contrast` (texto sobre acento).

## [2.1.0] - 2026-06-14

### Versión 2.1.0

Se sube la versión a **2.1.0**, recogiendo las funcionalidades añadidas desde la 2.0.0 (espacios de trabajo, búsqueda avanzada, panel de sincronización Git, Knowledge Insights, Kanban multilínea) que ya estaban marcadas como `@since 2.1.0` en el código pero seguían reportándose como 2.0.0. Actualizado en `app.properties`, `AppConfig`, `pom.xml` y los README.

### Refactor: auditoría de mantenimiento de la UI (2026-06-14)

Pasada de mantenimiento y eficiencia centrada en la capa UI/JavaFX, conservadora y sin cambios de comportamiento:

- **Lógica de plantillas fuera del controlador**: la sustitución de placeholders (`{{title}}`, `{{date}}`, `{{time}}`, `{{datetime}}`) vivía en `MainController`. Se extrae a `util/NoteTemplates` (función pura, con una sobrecarga que acepta el reloj para poder testearla) y se añade `NoteTemplatesTest` (7 casos). El controlador queda más pequeño y la lógica es ahora unit-testable.
- **Duplicado eliminado**: `MainController` reimplementaba un `findNoteByTitle` (búsqueda lineal por título) que ya existía en `NoteService`. Se elimina el privado y se usa el del servicio — una sola fuente de verdad.
- **Código muerto**: se elimina `MarkdownProcessor.containsMarkdown`, sin llamadas en todo el proyecto.
- **Verificado en la auditoría (sin cambios necesarios)**: el pipeline del preview (WebView) ya está bien acotado — assets (highlight.js, KaTeX, CSS) cacheados estáticamente una sola vez, KaTeX y emoji inyectados solo cuando la nota los usa, render del editor con debounce (120 ms) e índice de títulos caliente (`NoteTitleIndex`) sin reescaneos por tecla; el visor PDF cierra el `PDDocument` (try-with-resources) y rasteriza fuera del hilo FX; los componentes efímeros (paleta de comandos, quick switcher) se crean una vez y se cachean, y los suscriptores del `EventBus` son controladores de vida-aplicación (sin fugas). 210/210 tests verdes.

### Fix: icono de nota fijada — chincheta real (2026-06-14)

El icono de "nota fijada" era `fth-map-pin` (el marcador de ubicación de Google Maps), tanto en la lista de notas como en el botón de la barra del editor. Se reemplaza por `bi-pin-angle` (Bootstrap Icons), que es la chincheta diagonal clásica. Se añade `ikonli-bootstrapicons-pack:12.3.1` como dependencia Maven — mismo lenguaje visual que Feather (trazo outline, 2 px, minimalista), mismo proveedor (Ikonli). La clase CSS `.feather-pin-active` y la lógica de color/estado no cambian.

### Cambio: Git — un único panel consolidado (2026-06-14)

Los segmentos "cambios pendientes" y "commit" de la barra de estado abrían diálogos propios que **duplicaban** lo que ya hacía el panel Git Sync (estado + cambios + commit + pull/push/sync + log). Ahora ambos abren el panel consolidado. Eliminado el código muerto resultante en `GitController` (`showChangesDialog`, `showCommitDialog`, `reloadChangeSections`, `formatChangeStats`, la celda `GitChangeCell` y sus imports) y 8 claves i18n huérfanas. El historial de commits sigue siendo un diálogo aparte.

Pulida también la cabecera del panel: rama (en negrita) y resumen de cambios en la primera línea, y la URL del remote en una línea propia con elipsis (antes mezclaba tres tamaños de fuente en una sola fila y la URL larga desbordaba). El resumen deja de pintarse en verde (color reservado para líneas añadidas) y pasa a un tono neutro — nuevas clases CSS `git-status-remote` / `git-status-summary` en ambos temas.

### Fix: ubicación de almacenamiento real en Preferencias (2026-06-14)

El diálogo de Preferencias mostraba una ruta de BD **hardcodeada** (`jylos/data/database.db`) tanto en la etiqueta como en el valor, ignorando el modo real. Ahora muestra la ubicación real: la carpeta del vault en modo filesystem, o el fichero SQLite con ruta absoluta en modo base de datos. Clave renombrada `dialog.preferences.db_location` → `dialog.preferences.storage_location` (sin ruta horneada).

### Fix: coherencia de interfaz — i18n y placeholders (2026-06-14)

Auditoría de la UI buscando disonancias (strings hardcodeados, placeholders mal asignados, mezcla de idiomas):

- **Filtro de carpetas del sidebar**: usaba por error el placeholder del buscador de notas (`app.search.placeholder`, *"prueba tag:java modified:last-week"*), que anunciaba operadores de búsqueda que no aplican a un filtro de nombres de carpeta. Nueva clave `tab.folders.filter` ("Filtrar carpetas…"), coherente con los otros filtros del sidebar.
- **Command Palette y Quick Switcher**: textos en inglés hardcodeados (placeholders y pistas de teclado) migrados a i18n (`palette.*`, `switcher.*`) en los tres bundles.
- **Diálogo "Acerca de"**: la versión estaba horneada en la cadena traducible (`about.app_name=Jylos v2.0.0`) y duplicaba la etiqueta de versión. Ahora `about.app_name=Jylos` y la versión sale de fuente única (`AppConfig`) vía `about.version=Version {0}`.
- **Verificado (sin cambios necesarios)**: las 674 claves i18n tienen paridad en los 3 bundles, los 118 handlers de FXML existen, todas las `%clave` resuelven, y los operadores de búsqueda anunciados en el tooltip están todos implementados.
- Eliminado un fichero basura `sh` (0 bytes) de la raíz del repo.

### Fix: arranque instantáneo en vaults grandes / iCloud — carga de contenido en segundo plano (2026-06-14)

El arranque se quedaba colgado varios minutos con un vault Markdown en iCloud. Causa (preexistente, no introducida por los cambios recientes; verificado por `git diff`): el constructor de `NoteDAOFileSystem` hacía `refreshCache()`, que lee una cabecera de 16 KB de **cada** fichero del vault en el hilo de init. En iCloud con "Optimizar almacenamiento", leer cualquier byte de un fichero desalojado fuerza su descarga completa → el barrido entero bloqueaba el arranque.

- **Carga diferida (filesystem)**: el arranque construye una caché **solo de metadatos** (título desde el nombre de fichero + timestamps; sin leer contenido → sin descargas), así que la lista de notas aparece al instante y la app es usable de inmediato. El contenido, tags y enlaces se cargan en un **hilo daemon en segundo plano** con un pool acotado (≤32, I/O-bound), **sin retener el lock global** — una operación de la UI (abrir nota, pulsar carpeta) durante la carga no se bloquea.
- **Refresco al terminar**: el DAO notifica vía `setOnContentLoaded` (nuevo en la interfaz `NoteDAO`, no-op por defecto); `MainController` repinta lista + tags y emite `NotesRefreshRequestedEvent` (sidebar, grafo, índices) en el hilo FX.
- **Sin cambio de comportamiento donde importa**: el constructor de un argumento sigue cargando **síncrono y completo** (back-compat para tests y llamadas que necesitan la caché poblada al volver). Solo `FactoryDAOFileSystem` (única construcción en prod) activa el modo diferido. SQLite no se ve afectado (default no-op).
- **Mejora de concurrencia**: el barrido de contenido usa un pool dedicado y dimensionado para I/O en lugar del `ForkJoinPool` común (que el `.parallel()` saturaba con descargas bloqueantes).
- **Espacio en disco**: se eliminó un `app.log` obsoleto de 2 GB (resto de la tormenta de `SEVERE` previa) que tenía el disco al 99% y hacía fallar incluso las escrituras.
- **Tests:** `NoteDAOFileSystemTest` +1 (modo diferido: la nota es listable por título de inmediato y el contenido/enlaces aparecen tras `awaitContentLoaded`). 203/203 tests verdes.

### Fix: rendimiento de backlinks en vaults grandes / iCloud — sin tormenta de timeouts (2026-06-14)

En vaults Markdown alojados en iCloud con "Optimizar almacenamiento del Mac", leer **cualquier** byte de un fichero desalojado fuerza su descarga **completa** bajo demanda y bloquea hasta terminar (`java.io.IOException: Operation timed out`). El índice de backlinks releía el **contenido completo de cada nota** (un segundo `getNoteById` por nota, además de la cabecera ya leída al arrancar), provocando lentitud extrema y una avalancha de logs `SEVERE` con stack trace.

- **Sin segunda lectura por nota**: el DAO de filesystem extrae los enlaces salientes (`[[wiki]]` / `[label](note)`, misma semántica que `WikiLinkResolver`) **en el momento de leer** la nota y los cachea en `Note.linkTargets` (campo transitorio). `BacklinkService.ensureIndexed` reutiliza esos targets y **no hace I/O propio**. Se conserva el caché forward/inverse validado por `modified`.
- **Cobertura documentada**: en notas listadas (lectura *lightweight*) los targets cubren la cabecera indexada (~16 KB); una nota abierta o guardada (lectura completa) cubre todo el cuerpo. Es un trade-off deliberado para no releer cada fichero. `Note.setContent(...)` invalida el caché de targets, de modo que una edición en memoria fuerza re-derivación.
- **Modo SQLite intacto**: si una nota no trae targets precomputados, `BacklinkService` los deriva **en memoria** desde su contenido (sin lectura de fichero). El DAO SQLite ya carga el cuerpo completo, así que la cobertura es total.
- **Menos ruido de log (Task 3)**: un fallo de lectura en `NoteDAOFileSystem.getNoteById` pasa de `SEVERE` con stack trace a `WARNING` con mensaje (la nota se omite y el llamante maneja el `null`), evitando que un disco lento/offline o un fichero iCloud desalojado inunde el log.
- **Tests:** `NoteDAOFileSystemTest` +2 (lectura completa y *lightweight* pre-indexan los enlaces salientes). 202/202 tests verdes.

### Feat: Workspaces — guardar y restaurar contextos de trabajo (2026-06-13)

Permite guardar el estado de trabajo actual con un nombre y restaurarlo después (estilo VS Code/Obsidian, pero simple). Funciona en SQLite y vault Markdown; se persiste en la config local de Jylos, nunca dentro de las notas.

- **Acceso**: `File → Workspaces` (Save Current / Save As… / Open… / Manage…) y command palette (`Workspace:`). Borrado desde *Manage*.
- **Qué guarda**: nombre + id + timestamps, **tabs abiertas** (ids, en orden) y **nota activa**, **modo de vista** (editor/split/preview), y **layout básico** (focus mode, sidebar visible, posiciones de los dos split panes) + modo de almacenamiento (para avisar de discrepancias).
- **Robustez**: restaurar es **aditivo** (reabre las notas del workspace y activa la guardada; no cierra tus tabs actuales → sin pérdida de trabajo). Notas inexistentes → se omiten con aviso no bloqueante. Discrepancia de almacenamiento → aviso. Workspace vacío permitido. Líneas corruptas en el fichero → se ignoran sin romper.
- **Arquitectura nueva** (paquete `workspace`): `Workspace` (record + `serialize()`/`parse()` con separadores de control, sin dependencia JSON), `WorkspaceRepository` (fichero `<appData>/data/workspaces.dat`, una línea por workspace), `WorkspaceService` (list/save/update/delete, upsert por nombre). UI en `ui/controller/WorkspaceController`; captura/restauración del estado vivo en `MainController` (`captureLiveWorkspace`/`applyWorkspace`). `EditorTabs.getOpenIds()` nuevo.
- **Fuera de v1** (documentado): filtros del grafo y selección/expansión del árbol de carpetas no se persisten todavía.
- **i18n** EN/ES con paridad (`workspace.*`, `menu.workspaces`, `action.workspace_*`).
- **Tests**: `WorkspaceServiceTest` (8) — round-trip de serialización, líneas corruptas, save/load, overwrite por nombre conservando id, update por id, delete, y resiliencia ante línea corrupta.

### Fix: GitService ahora fuerza locale C en los subprocesos git (2026-06-13)

`GitService` clasificaba el resultado de git buscando frases en inglés ("nothing to commit", "conflict", "rejected"…), pero en sistemas con locale no inglés git responde traducido (p. ej. "nada para hacer commit"), devolviendo `ERROR` en casos como *nothing to commit*. Ahora cada invocación fija `LC_ALL=C`/`LANG=C`, de modo que los mensajes son estables en inglés y la clasificación funciona en cualquier idioma del sistema.

### Feat: búsqueda avanzada con operadores (2026-06-13)

Mejora incremental sobre la búsqueda full-text existente: si escribes texto normal funciona igual que siempre; si usas operadores, se aplican filtros (AND). Funciona en SQLite y vault Markdown, fuera del hilo de UI.

- **Operadores** (estilo Gmail/Obsidian): texto libre, `"frases exactas"`, `tag:`, `folder:`, `title:`, `body:`, `created:`, `modified:`, `favorite:true|false`, `private:`/`encrypted:`, `has:tag|links|backlinks`, `is:orphan`, y negación con prefijo `-` (`-tag:archive`). Fechas: `today`, `yesterday`, `last-week`, `last-month`, `YYYY`, `YYYY-MM`, `YYYY-MM-DD`.
- **Parser robusto y predecible** (`SearchQueryParser`): respeta comillas, tolera espacios extra, **nunca lanza excepción**. Operador desconocido → se busca como texto literal con aviso; valor inválido (fecha/booleano/`has`/`is`) → se descarta con aviso y el resto de la consulta sigue.
- **Arquitectura nueva** (paquete `search`): `SearchQueryParser`, `SearchQuery`, `SearchFilter`, `SearchResult`, `AdvancedSearchService`, `SearchDates`. El servicio reutiliza `TagService` y `GraphAnalysisService` (orphan/links/backlinks) — **sin segunda lógica de resolución de enlaces**. Metadata cara computada perezosamente y solo cuando la consulta la usa; degradación a "no match" si no está disponible, sin romper.
- **Integración no invasiva**: `NotesListController.performSearch` delega en `AdvancedSearchService` reutilizando el caché de contenido completo; el render de resultados (lista actual) no cambia. Si el servicio no está disponible, cae al filtrado simple anterior.
- **UI**: placeholder con ejemplo (`Search notes… try tag:java modified:last-week`) y tooltip «Search syntax» en la caja de búsqueda. i18n EN/ES con paridad.
- **Tests:** `SearchQueryParserTest` (13) y `AdvancedSearchServiceTest` (8) — texto libre, frases, tag/folder/title/body, negación, fechas, combinación AND y consultas inválidas. 192/192 tests verdes.
- **Doc:** nuevo `docs/SEARCH.md` con la sección "Advanced Search Syntax".

### Feat: Graph 2.0 + Knowledge Insights (2026-06-13)

Convierte el grafo de conocimiento en una herramienta analítica, sin lógica de enlaces paralela: todo reutiliza `GraphBuilder` + `WikiLinkResolver`. Funciona en SQLite y vault Markdown.

- **Panel «Knowledge Insights»** (`View → Knowledge Insights`, atajo `Ctrl/Cmd+Shift+K`, y command palette): diálogo tabulado de solo lectura con resumen (notas, enlaces, backlinks, tags, media de enlaces/nota), **notas más conectadas** (top 10), **notas huérfanas**, **enlaces rotos**, **notas sin tags** y **uso de tags**. Filas clicables (doble clic abre la nota; en un enlace roto abre la nota origen). El cómputo corre fuera del hilo de JavaFX.
- **Graph health score** (`KnowledgeInsightsService.healthScore`): puntuación simple y explicable 0–100 — parte de 100, resta hasta 40 por proporción de huérfanas, hasta 20 por sin-tags y 5 por enlace roto (tope 25), con el desglose visible. Orientativo, no absoluto.
- **Filtros del grafo** en el panel de ajustes: **filtrar por texto**, **por tag** y **por carpeta**, además de los toggles existentes de huérfanas/no resueltas/tags. El filtrado re-renderiza desde el `GraphData` ya construido (cacheado) — **sin reconstrucción pesada del modelo**.
- **Arquitectura nueva** (paquete `insights`): `GraphAnalysisService` (análisis estructural puro y testeable vía `analyze(GraphData)`), `KnowledgeInsightsService`, y DTOs `KnowledgeHealthReport` / `NoteConnectivityInfo` / `BrokenLinkInfo`. UI en `ui/components/KnowledgeInsightsPanel`; filtros en `GraphController`.
- **Definiciones** documentadas: *enlace resuelto* (ambos extremos existen), *enlace roto* (a nota inexistente / nodo ghost), *huérfana* (sin enlaces resueltos). 
- **i18n** EN/ES con paridad (`insights.*`, `graph.filter_*`, `action.knowledge_insights`) y CSS del panel en ambos temas. Acción `KNOWLEDGE_INSIGHTS` + comando `cmd.knowledge_insights`.
- **Tests:** nuevo `KnowledgeInsightsTest` (6 casos: huérfanas, enlaces rotos, ranking de conectividad, health score con clamp/tope y vault vacío). 171/171 tests verdes.
- **Doc:** nuevo `docs/GRAPH.md`.

### Feat: panel «Git Sync» de primera clase para vaults Markdown (2026-06-13)

Filosofía: *tus notas, tu repositorio, tu control*. Sin sincronización en la nube, sin backend, sin cuentas — solo Git, gestionado visualmente. Disponible **solo en modo Markdown vault** (no afecta a SQLite).

- **Nuevo panel consolidado** (`ui/components/GitSyncPanel.java`): una única ventana estilo IDE con estado del repositorio (rama, remoto, ↑adelante/↓atrás), lista unificada de cambios con prefijos `M / A / D / ?? / UU`, campo de mensaje de commit, registro de actividad y todas las operaciones seguras: *Refresh, Stage All, Unstage All, Commit, Pull, Push, Sync*. Toggle de stage/unstage por archivo en cada fila.
- **Acceso:** menú `Tools → Git → Panel de Git Sync…` (atajo `Ctrl/Cmd+Shift+G`) y command palette (`Git: Sync Panel`). Se abre vía `GIT_PANEL` (`SystemActionEvent`) → `GitController.showSyncPanel()`.
- **Conflictos:** `GitService.listChanges` ahora detecta rutas sin fusionar (códigos `DD/AU/UD/UA/DU/AA/UU`), las marca como `conflicted`, **nunca** como staged, y el panel muestra un aviso para resolución manual. No se auto-resuelve ningún conflicto y no se hace force push jamás.
- **`GitService` extendido** (reutilizado, no duplicado): `stageAll` (`git add -A`), `unstageAll` (`git reset -q`) y detección de conflictos. Se conservan `GitStatus`/`GitChange`/`GitResult` existentes.
- **No bloquea la UI:** toda operación corre en un `Task` daemon fuera del hilo de JavaFX; mientras tanto los botones se deshabilitan y se muestra una barra de progreso indeterminada. Errores claros para Git ausente, sin repo, sin remoto, conflicto en pull, push rechazado y fallo de credenciales.
- **i18n** EN/ES con paridad de claves (`git.panel.*`, `action.git_panel`) y CSS en ambos temas (`.git-change-badge`, `.git-conflict-banner`, `.git-primary-btn`, `.git-log-area`…).
- **Tests:** `GitServiceTest` amplía a 8 casos — round-trip de `stageAll`/`unstageAll` y detección de un conflicto de merge real. 165/165 tests verdes.
- **Doc:** nuevo `docs/GIT.md`.

## [2.0.0] - 2026-06-13

Versión **major** por dos rupturas de compatibilidad: el requisito mínimo de Java sube de 17 a **21** (quien ejecute el JAR con Java 17 ya no puede; los instaladores empaquetan su propio runtime y no se ven afectados) y el **formato de datos** incorpora notas cifradas (`JENC1:`, columna `is_private` / frontmatter `private:`) que una v1.0.0 no puede leer. El resto del contenido de esta versión —pestañas, editor RichTextFX, cifrado, Kanban, importadores, historial, API de plugins, instaladores— es aditivo y está detallado en las entradas siguientes.

### Fix: pulido exhaustivo de UI — coherencia visual y limpieza (2026-06-13)

- **Favoritos activos visibles:** la clase `.feather-favorite-active` (estrella de favorito activo en la lista de notas) no estaba definida en ningún tema, así que el estado activo era invisible. Definida en ambos temas en ámbar (`-fx-warning`), con variante de contraste cuando la fila está seleccionada (claro → `-fx-accent-contrast`, oscuro → `-fx-selected-text`).
- **Diálogo de Preferencias recortado:** el contenido creció (fila de acento) pero el tamaño era fijo (480×520) y se recortaba la parte inferior. Ahora el contenido va en un `ScrollPane` transparente (`.preferences-scroll`, solo barra vertical y solo si hace falta) y el diálogo pasa a 500×620.
- **i18n en tabs del editor:** el tooltip del botón × de cada pestaña era «Close» hardcodeado; ahora usa la clave `tooltip.close_note` (EN/ES) vía el i18n inyectado en `EditorTabs`.
- **Placeholder en inglés:** `wordCountLabel` arrancaba con `text="0 words"` en el FXML (visible un instante en locale español); ahora arranca vacío y lo rellena el contador i18n en cuanto hay nota.
- **CSS muerto eliminado:** `.path-close-btn` (el botón de cierre duplicado de la barra de ruta se eliminó hace tiempo) y `.kanban-card-preview` (del Kanban intermedio reemplazado), en ambos temas.
- **Claves i18n huérfanas eliminadas:** `kanban.more`, `kanban.new_card_title`, `kanban.no_status` (restos del Kanban por-status reemplazado por el modelo de tablero-en-nota), en los 3 bundles — paridad intacta (`I18nBundleFallbackGuardTest`).
- **Auditoría sin hallazgos pendientes:** cobertura de `:hover` completa en ambos temas para todas las clases interactivas; todos los diálogos pasan por `UiDialogs.show()` (tematizado consistente); las únicas styleClass sin CSS son contenedores de layout intencionadamente transparentes (`graph-canvas-holder`, `stacked-header`). Verificado: 163/163 tests, uber-JAR y arranque sin errores (JDK 21).

### Fix: scripts de empaquetado Windows en PowerShell 5.1 (2026-06-12)

- **`scripts/package-windows.ps1`**: sustituidos guiones largos Unicode (`—`) y separadores decorativos (`──`) por ASCII. Sin BOM, PowerShell 5.1 leía el UTF-8 como Windows-1252 y el byte `0x94` del em dash se interpretaba como comilla tipográfica, rompiendo el parseo (`MissingEndCurlyBrace` en las líneas 111–115). Los wrappers `package-windows-exe.ps1` y `package-windows-msi.ps1` heredaban el fallo.

### Fix: auto-deteccion JDK 21 y WiX embebido en empaquetado Windows (2026-06-12)

- **`scripts/package-windows.ps1`**: elige JDK 21+ aunque `java` en PATH sea 17; usa `.tools/wix314` si existe.
- **`scripts/setup-packaging-windows.ps1`**: setup one-shot (winget JDK 21 + descarga WiX 3.14 sin admin).
- **`docs/PACKAGING.md`**: documentado el flujo de setup.

### Feat: instaladores Windows, API de plugins, importadores, historial, Kanban+ y firma macOS (2026-06-08)

- **Instaladores Windows (.exe / .msi):** `package-windows.ps1` es ahora el núcleo parametrizado (`-Type portable|exe|msi`; portable por defecto) con dos wrappers `package-windows-exe.ps1` / `package-windows-msi.ps1`. Ambos instaladores requieren **WiX Toolset** (lo usa jpackage), incluyen selector de directorio, grupo de menú Inicio, acceso directo, página de licencia MIT y un **UUID de upgrade estable** (las versiones nuevas actualizan en vez de duplicarse). Documentado en `docs/PACKAGING.md`. *(No ejecutables en macOS — pendientes de prueba en Windows.)*
- **Fase 5a — API de plugins ampliada:** nuevos `EditorHook`/`EditorHooks` (dispatcher con cadena en orden de registro, hooks que lanzan se saltan) con `onBeforeTextInsert` (inserciones programáticas: diálogos de enlace/imagen, autocompletado `[[`, plantillas), `onBeforeSave` (transforma el contenido antes de persistir, editor sincronizado) y `onAfterSave`; y `ToolbarRegistry` → `PluginContext.registerToolbarButton(...)` (botones Feather en el toolbar, limpieza automática al deshabilitar). `WordCountPlugin` de ejemplo usa el botón. Tests `EditorHooksTest` + lifecycle ampliado. API documentada en `docs/PLUGINS.md`.
- **Importadores (menú Archivo):** **bóveda Obsidian** (jerarquía de carpetas recreada, título = nombre de fichero salvo `title:` explícito en frontmatter, cuerpo sin frontmatter intacto, etiquetas preservadas, `.obsidian/.trash` omitidos) y **Evernote `.enex`** (parser XML endurecido sin entidades externas; ENML→Markdown vía `EnexConverter`: negrita/cursiva/código, encabezados, listas, enlaces, checkboxes; etiquetas conservadas; adjuntos como placeholder). Importación aditiva y tolerante a fallos por nota (resumen + diálogo de errores). `ImportService` + `ImportSupport`; tests `ImportServiceTest`.
- **Historial de versiones de nota:** `NoteHistoryService` guarda un snapshot del contenido **tal como estaba almacenado** antes de cada `updateNote` (las notas privadas se historian **cifradas**), con ventana de coalescencia de 60 s (el autoguardado no genera ruido) y tope de 50 snapshots/nota con poda. Visor (Herramientas → Historial, `Ctrl/Cmd+Shift+H`): lista de versiones + **diff por líneas** (`LineDiff`, LCS con fallback prefijo/sufijo para notas enormes) + **restaurar** (el estado previo a la restauración se snapshotea, así que es reversible). Tests `NoteHistoryServiceTest`.
- **Kanban:** **límites WIP** y **colores por columna** como anotaciones serializables en el encabezado (`## Doing [wip=3] [color=#e06c75]`), configurables desde el menú ⋯ de columna (badge rojo al superar el límite; franja de color en la columna); **miniaturas** en tarjetas que referencian imágenes o PDFs (primera página vía PDFBox), resueltas en absoluto o relativo al fichero del tablero. Tests de round-trip en `KanbanModelTest`.
- **macOS firmado/notarizado (opt-in):** `package-macos.sh` firma con jpackage si `JYLOS_MAC_SIGN_IDENTITY` está definida (certificado *Developer ID Application*) y notariza+staplea el DMG si además `JYLOS_NOTARY_PROFILE` apunta a un perfil de `notarytool`; sin variables, build local sin firmar como siempre. Pasos de configuración en `docs/PACKAGING.md`.
### Docs: instalar temas externos tras el instalador (2026-06-12)

- **`themes/README.md`**: rutas por SO (macOS/Windows/Linux), copiar `themes/<id>/` al AppData, script `--appdata` y activación en Preferencias.
- **`README.md`**, **`README.es.md`**, **`docs/PACKAGING.md`**: enlace/resumen; los instaladores no incluyen temas.

### Feat: color de acento personalizable + tamaño de texto persistente (2026-06-08)

- **Color de acento (estilo Obsidian):** en **Preferencias** hay ahora un check «Color de acento personalizado» + selector de color. Se aplica como override `-fx-accent`/`-fx-accent-hover`/`-fx-selected-bg` en línea sobre la raíz de la escena, así que recolorea selección/foco/toggles en los temas integrados **y externos**; desactivado, cada tema usa su acento por defecto (morado en claro/oscuro, verde fósforo en Retro). Valor validado (`#rrggbb` o nada) — `UiPreferencesStoreTest`.
- **Tamaño de texto:** el zoom de interfaz (`Ctrl/Cmd +/−/0`) ahora **persiste** entre sesiones (antes solo persistía si pasabas por Preferencias); Preferencias y zoom comparten la misma preferencia.
- **Temas externos verificados:** `jylos/themes/retro-phosphor` instalado y sincronizado con el source; `base=dark` apila la hoja integrada + overlay correctamente (tests `ThemeCatalogTest`/`ThemeCommandTest` verdes).
### Fix: botón de cerrar nota duplicado (2026-06-08)

- Con las pestañas, había **dos botones de cerrar** la nota: la × de la pestaña y otra × en la barra de ruta de la nota. Se elimina la de la barra de ruta (`closeNoteBtn` + su handler en `EditorController`); cerrar se hace desde la pestaña (×), que es el sitio estándar. Sin pérdida de funcionalidad.
### Fix: coherencia de temas claro/oscuro (2026-06-08)

- **Tema oscuro:** foco de campos de texto, estado seleccionado de toggles y el icono de toggle seleccionado usaban un morado distinto (`#9f7aea`, el de `-fx-folder-all`) en lugar del acento del tema (`-fx-accent`, `#7c3aed`). Unificado a `-fx-accent`/`-fx-accent-contrast`, igual que el tema claro — fin de los "dos morados".
- **Auditoría:** verificada la **paridad de variables** de diseño entre ambos temas (sin variables huérfanas) y revisadas las asimetrías de selectores (el resto eran equivalencias `:filled:hover`/`:hover`, `.toolbar-btn-primary`/`.toolbar-btn.toolbar-btn-primary`, etc. — ambos temas cubren los mismos componentes). Los componentes nuevos (pestañas, Kanban, indicador de guardado) usan solo variables de tema. Sin errores de CSS al arrancar.
### Docs: documentación al día con las funcionalidades reales (2026-06-08)

- **READMEs (EN/ES):** nueva sección **«Why Jylos / Por qué Jylos»** — honesta, sin marketing: inspirada en Obsidian (el autor es fan), pero **no es un clon, alternativa ni competidor**; app independiente, local-first, offline, MIT, para la comunidad. Reflejadas las funcionalidades nuevas (editor con resaltado RichTextFX, pestañas, indicador de guardado, modo concentración, **Kanban**, **notas privadas/cifrado**, persistencia de splits) y stack (RichTextFX, PDFBox).
- **`docs/ARCHITECTURE.md`:** editor `CodeArea` (no `TextArea`), `EditorTabs`, overlays grafo+Kanban (`OverlaySupport`), modo focus, `KanbanModel`, cifrado (`EncryptionService`), columnas `status`/`is_private` + migraciones idempotentes, y el patrón «feature support» de `MainController` con los nuevos controladores.
- **`docs/EVENT_BUS_CONTRACT.md`:** acciones nuevas (`KANBAN_VIEW`, `FOCUS_MODE`, `PRIVATE_TOGGLE`/`NOTES_LOCK`) y delegación a los support.
### Refactor: adelgazar MainController (patrón "feature support") (2026-06-08)

- **`MainController` 3558 → 2822 líneas (−736, −21%)** extrayendo responsabilidades a clases dedicadas con `wire(...)` + callbacks (`i18n`, `status`, `scene`). Patrón documentado en `AGENTS.md`; los handlers FXML quedan como delegadores finos.
  - **`GitController`** — barra de estado Git + operaciones + diálogos (commit/cambios/historial). ~450 líneas fuera de MainController.
  - **`PrivacySupport`** — prompts de contraseña maestra (setup/unlock) y errores de las notas cifradas.
  - **`FocusModeSupport`** — modo concentración (estado + entrar/salir).
  - **`OverlaySupport`** — overlays de `centerStack` (grafo + Kanban): toggle/show/hide mutuamente excluyentes; posee el `KanbanBoard` lazy.
  - **`StatusBarSupport`** — contadores palabras/caracteres + indicador de almacenamiento.
  - **`BacklinksSupport`** — sección de backlinks del panel derecho (cálculo off-thread + render).
- Sin cambios funcionales; suite 149/149. Lo que queda en MainController es su núcleo legítimo de coordinación (flujo de nota: abrir/guardar/cerrar/pestañas/navegación) — extraerlo fragmentaría lógica cohesiva.
### Feat: Fase 4 — notas privadas cifradas (AES-256 con contraseña maestra) (2026-06-08)

- **Cifrado por nota** (no la bóveda entera, no solo SQLite). Marcas una nota como **privada** (`Tools → Hacer Nota Privada/Pública`, `Cmd/Ctrl+Shift+L`) y **solo su cuerpo** se cifra en reposo; las notas normales quedan en claro.
- **Contraseña maestra**: nuevo `service/EncryptionService` — clave AES-256 derivada con **PBKDF2-HMAC-SHA256** (210k iteraciones) sobre salt aleatorio; cifrado **AES-GCM** (IV por nota). La contraseña no se guarda: solo salt + un verificador. Estado de sesión **desbloqueado/bloqueado** (`Tools → Bloquear Notas Privadas`); al abrir una nota privada bloqueada se pide desbloquear.
- **Ambos modos de almacenamiento**: flag `Note.isPrivate` persistido como columna `is_private` en SQLite (migración idempotente) y `private:` en el frontmatter de la bóveda; el cuerpo cifrado se guarda como `JENC1:base64(iv‖ciphertext)`. En la bóveda el frontmatter (título/fechas) queda legible para listar la nota como 🔒 sin la clave.
- **Seguridad de datos**: `NoteService` cifra al guardar y descifra al leer; con la sesión bloqueada la lista muestra 🔒 (nunca el ciphertext) y **se bloquea el guardado** de una nota privada para no sobrescribir el cifrado con texto plano.
- Tests `EncryptionServiceTest` (round-trip, contraseña incorrecta, IV distintos, cifrar bloqueado falla). Suite 149/149.

### Chore: línea base Java 21 + JavaFX 23; Kanban de columnas fijas (2026-06-07)

- **JavaFX 21 → 23.0.2 y Java 17 → 21.** El crash nativo de CoreText en macOS persistía en JavaFX 21; se sube a JavaFX 23 (que trae correcciones del subsistema de fuentes). Como JavaFX 23 es bytecode Java 21, el proyecto pasa a compilar/ejecutar con **JDK 21** (núcleo `pom.xml` source/target 21; plugins `--release 21`; launchers detectan la versión de JavaFX más alta, no solo 21.x). Badges/docs/i18n actualizados a Java 21 / JavaFX 23. **Requiere JDK 21 para compilar y ejecutar.**
- **Kanban — modelo Obsidian/Trello (rediseño):** un **tablero es una nota** cuyo cuerpo es Markdown (`## columna`, `- tarjeta`), identificada por un marcador oculto `%% jylos-kanban %%` (sin cambios de esquema; funciona en SQLite y bóveda). La vista tiene **selector de tableros** + «Nuevo tablero»; permite **añadir/renombrar/borrar columnas**, **crear/editar/borrar tarjetas de texto**, **arrastrarlas entre columnas**, y por tarjeta: abrir nota enlazada (`[[Título]]`) o **convertir en nota**. Parse/serialize en `util/KanbanModel` (tests `KanbanModelTest`). Toolbar idéntica a la del grafo (mismas clases y padding). Fondo oscuro corregido.
  - El anterior modelo «agrupar todas las notas por `status`» se retira. La columna `status` añadida antes queda **sin uso** (nullable, inofensiva; se puede retirar en una migración futura).

### Feat: Fase 3 UI/UX — focus, Kanban, split persistente, tema claro (2026-06-07)

- **Vista Kanban (F3.2):** nuevo `ui/components/KanbanBoard` como overlay (menú Ver → Tablero Kanban, `Cmd/Ctrl+Shift+K`). Columnas por la propiedad `status` (todo/doing/done + las que existan + «sin estado»); arrastrar una tarjeta entre columnas cambia su `status` y persiste; clic abre la nota. Barra de herramientas tipo grafo con **botón de cierre** (y **Escape**), **scroll horizontal** cuando hay muchas columnas, y **botón «+ Nueva tarjeta»** por columna que crea una nota con ese estado.
  - **Persistencia de `status` (ambos modos):** nuevo campo `Note.status`, columna `status` en SQLite (migración idempotente `ALTER TABLE` en `SQLiteDB.initDatabase`) y clave `status:` en el frontmatter de la bóveda. Tests `NoteStatusPersistenceTest`.
- **Modo concentración (F3.1):** `Cmd/Ctrl+Shift+F` oculta sidebar, lista, panel derecho, toolbar y barra de estado dejando solo el editor; restaura el layout previo (respeta paneles ya colapsados). Nueva acción `FOCUS_MODE`.
- **Split panes persistentes (F3.4):** se recuerdan y restauran las proporciones del divisor sidebar|contenido y lista|editor entre sesiones (`UiPreferencesStore`). El divisor editor/preview lo sigue gobernando el modo de vista (50/50).
- **Tema claro mejorado (F3.5):** texto atenuado/tenue ahora cumple contraste WCAG AA, y sidebar/cabecera/bordes mejor diferenciados.
- **Drag & drop notas→carpeta (F3.3):** verificado que ya funcionaba desde lista y cuadrícula hacia el árbol de carpetas; sin cambios.

### Fix: crash de cuadrícula (CoreText) y codificación de «Acerca de» (2026-06-07)

- **Crash de JavaFX en macOS** al renderizar glifos en la cuadrícula (`CTFontCopyTable`, pre-existente): se sube **JavaFX 21 → 21.0.7** y se corrige la detección de versión en los launchers (`launch-jylos.sh`, `run_all.sh`, `get-javafx-module-path.sh`, `launch-jylos.bat`) para usar el módulo más reciente en runtime (antes fijaban 21.0.0).
- **«Acerca de» con acentos rotos:** `AppConfig` leía `app.properties` (UTF-8) como ISO-8859-1; ahora se lee con `InputStreamReader` UTF-8 → «Copyright © 2026 Eduardo Díaz Sánchez» correcto.

### Feat: editor con resaltado de sintaxis Markdown (RichTextFX) (2026-06-06)

- El editor pasa de `TextArea` a **`CodeArea` de RichTextFX** (`org.fxmisc.richtext:richtextfx:0.11.5`, empaquetado en el uber-jar). Resaltado **completo** en el propio editor: encabezados, **negrita**/*cursiva*, `código` inline y en bloque, `[[wiki-links]]`, enlaces `[texto](url)`, listas, citas y tachado. Computado por `util/MarkdownHighlighter` y aplicado con debounce (200 ms) para no recalcular en cada tecla.
- Migración contenida en `EditorController` (API equivalente: `replaceText`, `moveTo`, `getCaretBounds`); el autocompletado de `[[`, los botones de formato, find/replace y copiar/cortar/pegar/deshacer siguen funcionando. Estilos `.md-*` y de caret/selección en tema claro y oscuro.
- Nuevos guard tests en `UiPresentationFxmlGuardTest` (CodeArea, tab bar, indicador de guardado presentes en el FXML).

### Feat: pestañas de notas e indicador de guardado inline (2026-06-06)

- **Pestañas (tabs):** nuevo componente `ui/components/EditorTabs` — una pestaña por nota abierta con título, dot de cambios sin guardar y botón de cerrar. `MainController` es la única fuente de verdad: abre/activa pestañas al cargar una nota, cierra la pestaña activa con `Ctrl+W`/botón (con confirmación de guardado), y al cerrar activa la pestaña vecina o vacía el editor. Un único editor/WebView compartido (se intercambia el contenido al cambiar de pestaña). Las pestañas se ocultan cuando no hay notas abiertas.
- **Indicador de guardado inline:** dot junto al título — **ámbar** con cambios sin guardar, **verde** cuando está guardado, oculto sin nota. Sincronizado con el estado `isModified` del editor y con cada pestaña. Nuevas claves i18n `tooltip.unsaved_changes` / `tooltip.saved` (EN/ES, con paridad verificada por `I18nBundleFallbackGuardTest`).

### Perf: render de preview, backlinks y grafo sin recomputar todo (2026-06-06)

- **P1 — Preview:** `MarkdownPreview.buildPreviewHtml` ya no llama `getAllNotes()` en cada render (cada tecla al editar). El set de títulos para resolver `[[wiki-links]]` vive ahora en `service/NoteTitleIndex` (caché caliente invalidada por `NoteCreated/Deleted/Saved/Updated/NotesRefresh`). Lectura O(1) en la ruta de render.
- **P2 — Backlinks:** `BacklinkService` mantiene un índice **bidireccional** (forward `noteId→targets` + inverso `título→ids`), de modo que `backlinksFor` hace lookup O(1) en vez de un `contains()` sobre todas las notas. Invalidación incremental por eventos de nota (solo la nota cambiada se vuelve a leer, y de forma perezosa fuera del hilo de FX).
- **P3 — Grafo:** `GraphBuilder` expone `invalidateNote(id)`/`invalidateAll()` y su caché de enlaces es concurrente. `GraphController` se suscribe a eventos de nota/carpeta: invalida solo la nota cambiada y **refresca el grafo en vivo si está abierto** (re-lee únicamente esa nota, no toda la bóveda). Nuevos tests `GraphBuilderIncrementalTest`.

### Fix: icono negro en «Crear nota» con tema Retro (2026-06-04)

- `themes/retro-phosphor/theme.css`: botones del estado vacío (Crear nota / Ir a archivo) con texto e iconos en `-fx-accent` verde fosforo, sin relleno oscuro del tema integrado.

### Fix: tema externo en Ajustes no se aplicaba (2026-06-04)

- `ThemeCommand.effectiveThemeSource`: la preferencia **Temas externos** ya no la anula el menú Vista → Sistema.
- Al guardar Ajustes se llama `applyThemeAndRefreshDependents`; si el modo es externo sin tema elegido, se usa el primer tema externo disponible.

### Fix: tema Retro Phosphor alineado con la UI actual (2026-06-04)

- **Temas externos**: `ThemeCommand.applyTheme` apila la hoja built-in (`base=dark|light|…`) y luego `theme.css` del tema.
- **`themes/retro-phosphor`**: `base=dark`, overlay con variables estándar de Jylos (nav lateral, grafo, git, plugins, adjuntos, tarjetas, editor).
- **`themes/README.md`** y plantilla `_template` documentan `base=`.
- **Cobertura ampliada (gaps de la UI actual):** se taparon las reglas de `dark-theme.css` con color *hardcodeado* que el overlay no pisaba y rompían el look fósforo — gris `#2d2d2d/#252525/#404040` y el acento **morado `#9f7aea`** en: campos de texto (foco), combos, botones de diálogo, *toggle-buttons* (estado seleccionado), tooltips, separadores (incl. divisor del modal de Git), **panel derecho** (cabecera/secciones/cerrar) y barra de formato del editor (botón de resaltado → ámbar). Verificado: el overlay parsea sobre `dark-theme.css` con **0 errores/0 lookups sin resolver** y render visual confirmado.

### Docs: capturas completas en README (2026-06-04)

- `README.md` / `README.es.md`: sección Screenshots/Capturas con `interfaz-1` … `interfaz-14` (sin subtítulos, separación `1.5em` entre imágenes); el banner sigue arriba.

### Docs: licencia MIT alineada (2026-06-04)

- `LICENSE`: copyright 2025–2026.
- `jylos/pom.xml`: bloques `<licenses>`, `<developers>` y `<url>` del repositorio.
- `README.md` / `README.es.md`: sección Licencia con autor y contacto.

### Fix: grafo sin enlaces basura (URLs, anclas, etiquetas) (2026-06-04)

- **`WikiLinkResolver.internalNoteTarget`**: filtra URLs (`http`, `www.`), anclas puras (`#…`), adjuntos y `[[wiki]]` inválidos; usado en extracción del grafo y en preview.
- **Grafo**: etiquetas desactivadas por defecto (`showTagsBtn` off, `Options.includeTags` false); solo aristas nota→nota por wiki-links/enlaces internos.
- **Verificado y blindado:** construido un grafo desde una bóveda con todo tipo de basura (URLs, `www.`, anclas `#`, `mailto`, imágenes, PDFs, tags inline `#proyecto #dfsdf`) → solo aparecen las notas reales + nodos *ghost* de wiki-links sin resolver (estilo Obsidian), cero basura. Nuevos tests `WikiLinkTargetTest` y `GraphBuilderCleanTest` que fallan si vuelve a colarse cualquier nodo basura.

### Acerca de: copyright 2026 y autor (2026-06-04)

- `app.copyright` → `Copyright © 2026 Eduardo Díaz Sánchez` (`app.properties`, fallbacks en `AppConfig`).
- `about.developer_credit` en i18n (EN/ES): creador **Eduardo Díaz Sánchez**.

### Docs: README.md y README.es.md alineados con el código (2026-06-04)

- Estructura de carpetas actualizada (`graph/`, `git/`, `ui/graph/`, `icons/`, `backups/`; eliminado `sync/` obsoleto).
- Documentadas funcionalidades recientes: grafo (Canvas nativo), wiki-links/backlinks, Git en bóveda, KaTeX, exportación/plantillas, iconos `app-icon.png` vs Feather/`icon.*`.
- `AGENTS.md`: layout ampliado (grafo, git, iconos).

### Docs: resto de documentación técnica (2026-06-04)

- **`docs/ARCHITECTURE.md`**: reescrito (grafo, git, backlinks, `GraphCanvas`, paquetes actuales, UI con overlay; eliminado `AppShellServices` obsoleto).
- **`docs/PLUGINS.md`**, **`docs/PACKAGING.md`**, **`docs/LAUNCH_APP.md`**, **`docs/BUILD.md`**, **`docs/EVENT_BUS_CONTRACT.md`**, **`docs/README.md`**: iconos, Java 17 en plugins, smoke del grafo, `SystemActionEvent`, enlaces a README/i18n/icons.
- **`plugins-source/README.md`**, **`themes/README.md`**: Java 17, tema sistema, `UiDialogs`.
- **`scripts/README.md`**: nota bytecode 17 en build-plugins.
- **i18n** `dialog.documentation.content` (EN/ES): texto de Ayuda → Documentación alineado con funciones actuales.

### Fix: icono de ventana y diálogo Acerca de (2026-06-04)

- La barra de título cargaba `com/example/jylos/ui/images/app-icon.png` (enero), no `icons/app-icon.png` (actualizado por el usuario).
- `app.icon.window` apunta a **`icons/app-icon.png`**; `AppIconLoader` centraliza la carga para la ventana principal y **Ayuda → Acerca de Jylos** (icono grande encima del nombre).

### Fix: filtrar por etiqueta no mostraba notas (bóveda) + plugins incompatibles (2026-06-04)

- **Etiquetas no filtraban (modo bóveda):** al pinchar una etiqueta no salían sus notas. Causa: en la bóveda las etiquetas son cadenas del *frontmatter* y **no tienen id**, pero `TagService.getNotesWithTag` abortaba si `tag.getId()==null`. Ahora **usa el título como clave alternativa** cuando no hay id (el DAO de ficheros ya empareja por título). Arregla también las aristas de etiqueta del grafo en modo bóveda. Verificado end-to-end y con test `TagFilterFilesystemTest`.
- **`listChanges` de Git** ya consideraba adjuntos; sin cambios aquí.
- **Plugins compilados para Java 21 no cargaban:** los JAR de `plugins/` tenían bytecode v65 (Java 21) y la app es Java 17 → `UnsupportedClassVersionError` al cargarlos (y rompía la carga de plugins). Corregido: los scripts de build de plugins compilan ahora con `--release 17`, los 9 jars se **recompilaron a Java 17**, y `PluginLoader` captura `Throwable` (no solo `Exception`) para que un jar incompatible/corrupto se reporte como fallo y **nunca tumbe la carga ni el arranque**.

### i18n saneado + modal de cambios Git estilo IDE (2026-06-04)

**i18n:**
- Eliminado un **bloque en inglés dentro del archivo español** (`messages_es`) que ensuciaba la traducción (panel de propiedades) — ya no hay idiomas mezclados.
- **Deduplicadas** todas las claves repetidas en los tres bundles → los tres tienen exactamente **517 claves, sin duplicados ni divergencias**.
- 3 textos de interfaz que estaban hardcodeados en FXML pasan a i18n: `panel.preview.title` ("Preview"/"Vista previa"), `panel.editor.content_placeholder`, `action.sort_folders`.
- Carga de bundles confirmada como **UTF-8** (Java 17), por lo que los acentos se muestran bien.
- **`I18nBundleFallbackGuardTest` reforzado**: ahora exige paridad exacta de claves entre los 3 idiomas y ausencia de duplicados → cualquier futura traducción que se desincronice rompe el test.

**Git:**
- Revisada la implementación (commit sin firma GPG, recuperación de `index.lock`, stage/unstage, status) — correcta.
- `listChanges` ahora incluye **adjuntos** (pdf/imágenes) además de notas `.md` (antes solo `.md`), coherente con que la bóveda los muestra.
- **Modal de cambios estilo IDE:** dos secciones — **«Preparados — se incluirán»** arriba y, tras una **línea separatoria**, **«Sin preparar — no se incluirán»** abajo, cada una con su contador. El botón `+`/`−` de cada fila mueve el fichero entre secciones (stage/unstage). Nuevo test `listChangesIncludesAttachmentsAndTracksStaging`.

### Nombre del proyecto: Jylos (2026-06-04)

**Resumen:** Se fija el nombre de la aplicación como **Jylos** en todo el proyecto (motivos legales). Código, recursos, scripts y documentación usan exclusivamente este nombre.

- **Paquetes Java:** todo el código, tests, recursos y `plugins-source` viven bajo `com.example.jylos` (directorios movidos con `git mv`, historial preservado).
- **Módulo Maven:** `artifactId` = `jylos`, `mainClass` = `com.example.jylos.Launcher`, jar `jylos-1.0.0-uber.jar`, directorio del módulo `jylos/` (en minúscula).
- **Recursos:** rutas bajo `/com/example/jylos/...` (FXML `fx:controller`, `getResourceAsStream`, bundle i18n, KaTeX, fuentes), verificadas dentro del jar.
- **Marca y rutas de datos:** título de la app, directorio de datos (`AppDataDirectory` → `Jylos`), protocolo de enlaces internos `jylos://`, propiedad de sistema `jylos.data.dir` y nodo de `Preferences` (deriva del paquete).
- **Scripts:** lanzadores `launch-jylos.*` y todas las rutas/nombres de jar coherentes (`package-macos.sh`, `build-plugins.sh`, etc.).
- **Plugins integrados:** los 9 jars de `plugins/` recompilados desde la fuente (bytecode bajo `com/example/jylos`).
- **Verificación:** 124 tests en verde; jar empaquetado y arrancable; sin trazas de nombres previos en texto ni en binarios.

### Backlinks, búsqueda full-text, KaTeX, plantillas/nota diaria y exportación de la bóveda (2026-06-03)

**Resumen:** Cinco funciones nuevas estilo Obsidian.

- **Backlinks** ("¿qué notas enlazan a esta?"): nueva sección colapsable en el panel derecho que lista las notas que enlazan a la actual (`[[wiki-links]]` o `[label](nota)`), reutilizando `WikiLinkResolver`. Nuevo `BacklinkService` (lee el contenido completo, cachea por id+modified). Clic en un resultado abre la nota.
- **Búsqueda de texto completo**: la búsqueda ahora indexa el **contenido completo** de cada nota (antes solo los ~900 car. del *preview* lightweight), con caché perezosa invalidada al cambiar notas. Resultados navegables en la lista (clic abre la nota).
- **Math con KaTeX (offline)**: render de `$…$`, `$$…$$`, `\(…\)`, `\[…\]` en la vista previa. KaTeX (JS + CSS + 20 fuentes woff2) se empaqueta y las fuentes se incrustan como `data:` URI (el WebView es de origen opaco); solo se inyecta cuando la nota contiene math. Verificado visualmente en el WebView.
- **Plantillas + nota diaria**: comandos *Open Today's Daily Note* (abre/crea `yyyy-MM-dd`) y *New Note from Template…* (elige una nota de una carpeta "Templates" y crea una copia con sustitución de `{{title}}`/`{{date}}`/`{{time}}`/`{{datetime}}`). Funciona en bóveda y SQLite.
- **Exportar todas las notas**: comando *Export All Notes (PDF/HTML)…* → elige formato y carpeta; exporta cada nota a su fichero (reutiliza `NoteExporter`), fuera del hilo de UI, con resumen.
- Nuevos tests: `MarkdownPreviewTest` (KaTeX solo con math; emojis como imágenes). i18n añadido en los 3 idiomas. Dependencias: ninguna nueva (KaTeX es un asset). Jar ~62 MB.
- **Entradas de menú + atajo:** los tres comandos nuevos están también en el menú **Archivo** (Nota Diaria con atajo `Ctrl/Cmd+Shift+D`, Nueva desde Plantilla, Exportar Todas las Notas), además de en la paleta de comandos. Cableados vía `SystemActionEvent` (`DAILY_NOTE`, `NEW_FROM_TEMPLATE`, `EXPORT_VAULT`).

### Fix definitivo: emojis en la vista previa (2026-06-03)

**Resumen:** Los emojis seguían sin verse en el preview (salían como ◆?). Diagnosticado **renderizando el WebView a imagen**: JavaFX/WebKit no pinta los emojis del plano suplementario (🚀, 📁…) ni vía fuentes del SO ni vía `@font-face` (los del rango bajo como ✅/⭐ sí). En cambio, **Java2D (AWT) sí rasteriza** todos los glifos desde la fuente Noto Emoji incluida.

- **Solución:** `MarkdownPreview` ahora **sustituye cada emoji por un `<img>` con la imagen rasterizada** (AWT + la fuente monocroma incluida) incrustada como `data:` URI. Las imágenes siempre se renderizan en el WebView. Se cachean por (emoji, tema).
- Tintado según el tema (claro/oscuro) para que contrasten; tamaño `1.05em` alineado al texto.
- Se **elimina el `@font-face`** anterior (~1,3 MB en cada HTML) que no funcionaba para estos emojis; el HTML del preview es ahora más ligero (solo lleva imágenes de los emojis que aparezcan).
- Verificado **visualmente** rasterizando el WebView en ambos temas: 🚀 ✅ 📁 ⭐ 😀 se ven correctamente.
- Aplica a la vista previa, al HTML exportado (autocontenido) y **también al PDF**: `NoteExporter` reutiliza `MarkdownPreview.emojifyToImages` para incrustar los emojis como `<img>` en el PDF (openhtmltopdf los pinta sin romper el espaciado, al no meter la fuente en el `font-family`). Verificado visualmente rasterizando el PDF: emojis presentes y espaciado correcto.

### Fix: exportación trunca el contenido + emojis fuera del PDF (2026-06-03)

- **Contenido truncado en la exportación:** las notas de la lista llevan solo una versión *lightweight* (contenido recortado a ~900 caracteres para la vista previa), y la exportación las usaba tal cual → el PDF/HTML salía cortado. Ahora `exportNote` resuelve el **contenido completo** antes de exportar (`resolveFullNoteForExport`): usa el texto **vivo del editor** si es la nota abierta, o lee el fichero completo del servicio en caso contrario. Verificado: una nota de ~6,8 KB exporta un PDF de 3 páginas con todo el texto.
- **Emojis fuera del PDF:** se retira la incrustación de emojis en el PDF (era monocroma y poco fiable). Los emojis se siguen viendo en la **vista previa** y en el **HTML exportado**; solo el PDF prescinde de ellos, a cambio de un texto siempre correcto y código más simple.

### Fix: PDF exportado ilegible (espaciado y título duplicado) (2026-06-03)

**Resumen:** El PDF exportado salía con huecos enormes entre palabras (parecía justificado) y con el título repetido. Corregido y **verificado visualmente** rasterizando el PDF.

- **Causa raíz del espaciado:** al incluir la fuente de emoji en el `font-family` global, openhtmltopdf usaba el **glifo de espacio (muy ancho) de la fuente de emoji para todos los espacios**. Ahora la fuente de emoji **no** está en el `font-family` del cuerpo; solo los emojis se envuelven en `<span class="emoji">` con esa fuente (vía rangos Unicode), así los espacios usan la fuente de texto normal. Resultado: texto con espaciado correcto y emojis que siguen renderizando.
- **Título duplicado:** se eliminó el `<h1>` del título que `buildPrintHtml` anteponía, porque el Markdown de la nota ya suele incluir su propio encabezado (y coincide con el export a HTML, que no añade título).
- Verificado renderizando el PDF a imagen: encabezados, negrita/cursiva/tachado, código en línea y en bloque, listas, citas y emojis se ven correctamente.

### Visores nativos de PDF/imagen y exportación a PDF/HTML (2026-06-03)

**Resumen:** La bóveda ahora muestra y renderiza PDFs e imágenes (estilo Obsidian), y las notas se pueden exportar a HTML y PDF. Todo offline.

- **PDF/imágenes en la bóveda:** el escaneo del vault incluye ahora `.pdf` y `.png/.jpg/.jpeg/.gif/.bmp` además de `.md`, y se listan junto a las notas con su icono (imagen/archivo). Clasificación por extensión en el nuevo [`AttachmentType`](jylos/src/main/java/com/example/jylos/util/AttachmentType.java); los binarios nunca se parsean como Markdown.
- **Visor nativo** ([`FileViewer`](jylos/src/main/java/com/example/jylos/ui/components/FileViewer.java)): al abrir un adjunto, el área del editor muestra un visor en vez del editor Markdown.
  - **Imágenes:** `ImageView` con ajustar/zoom (Fit, 100%, +/−) y desplazamiento.
  - **PDF:** páginas rasterizadas con **Apache PDFBox** fuera del hilo de UI (spinner mientras carga), lista vertical con scroll y zoom.
- **Exportar a HTML y PDF** ([`NoteExporter`](jylos/src/main/java/com/example/jylos/util/NoteExporter.java)): el diálogo de exportar añade filtros PDF y HTML. HTML reutiliza el preview (documento autocontenido); PDF se genera con **openhtmltopdf** (Markdown→XHTML vía jsoup→PDF) con CSS de impresión. Validado end-to-end offline (HTML y PDF válidos, render de páginas OK).
- **Dependencias** (todas offline, ~+11 MB al jar): `pdfbox 2.0.31`, `openhtmltopdf-pdfbox 1.0.10`, `jsoup 1.17.2`. El shade ya fusiona `META-INF/services`.
- Solo modo bóveda (en SQLite no hay ficheros). Tests: `AttachmentTypeTest` (clasificación). i18n `viewer.*` y `file_filter.pdf/html` en los 3 idiomas.
- **Pulido del PDF exportado:** se **incrusta la fuente de emoji** (Noto Emoji, como *fallback* de glifos) para que los emojis aparezcan en el PDF, y el **`baseUri`** apunta ahora a la carpeta de la nota para que las **imágenes con ruta relativa** (`![](img.png)`) se resuelvan e incrusten. Verificado ejecutando la exportación (fuente de emoji e imagen relativa quedan embebidas en el PDF).
- **Imágenes locales en la vista previa y el HTML exportado:** las imágenes referenciadas por una nota (`![](img.png)`) no se veían en el preview porque el `WebView` (origen opaco) no carga `file://`. Ahora `MarkdownPreview` **incrusta las imágenes locales como `data:` URI** (resueltas contra la carpeta de la nota vía jsoup), por lo que se ven tanto en la vista previa como en el HTML exportado (que queda autocontenido). Las imágenes remotas (`http(s)`) y los `data:`/`file:` se dejan intactos; se omiten imágenes >12 MB. Verificado por ejecución.

### Sistema de plugins: coherencia visual y limpieza (2026-06-02)

**Resumen:** Revisión del sistema de plugins centrada en coherencia artística y eliminación de estilos antiguos (sin cambiar la arquitectura ni el contrato `Plugin`).

- **`PluginManagerDialog` reescrito:** se elimina el ~100% de estilos inline (hex hardcodeados que duplicaban el tema) y los textos en inglés. Ahora usa **clases CSS del tema** (sigue claro/oscuro automáticamente vía `UiDialogs.apply(Scene)`), está **internacionalizado** (`dialog.plugin_manager.*`) y el interruptor de cada plugin es un **toggle tipo «switch» real** (pista + perilla dirigidos por CSS y estado `:selected`), en vez del falso «●» de texto.
- **Diálogos de plugin temados:** `PluginContext.showInfo/showError` pasan ahora por `UiDialogs`, así los `Alert` que muestran los plugins respetan el tema (antes salían claros sobre fondo oscuro).
- **Paneles de plugin coherentes:** el «chrome» de los paneles laterales de plugin (en [PluginSupport](jylos/src/main/java/com/example/jylos/ui/controller/PluginSupport.java)) deja de construirse a mano con estilos inline y reutiliza el **patrón de sección colapsable nativo** de la app (`panel-section`/`section-header`/`collapse-icon`/`section-title`/`section-content`), idéntico a la sección «Información de la nota».
- **CSS muerto eliminado** en ambos temas: las reglas de **cabeceras de pestaña del sidebar** (ocultas desde la migración a nav-bar) y las definiciones **duplicadas/legadas de `.plugin-panel*`**.
- Nuevo helper `UiDialogs.apply(Scene)` para temar ventanas basadas en `Stage` (como el gestor de plugins).

### Corrección: estilos de plugins externos y scroll del panel derecho (2026-06-03)

**Resumen:** Arregla una regresión introducida al limpiar el CSS: los estilos `.calendar-*` y `.outline-*` los usan **plugins externos** (Calendar, Outline) cargados en runtime, no eran código muerto. Al borrarlos, esos paneles quedaron sin estilo (celdas enormes que forzaban scroll horizontal).

- **Restaurados** los estilos `.calendar-*` y `.outline-*` en ambos temas, ahora con tokens del tema y celdas dimensionadas (28×28) para caber en el panel.
- **Sin scroll horizontal:** el `ScrollPane` del panel derecho usa `hbarPolicy="NEVER"` (combinado con celdas que caben), de modo que nunca aparece la barra horizontal.
- **Icono del panel de plugin:** si el plugin pasa un literal de icono Ikonli (p. ej. `fth-calendar`), ahora se renderiza como **icono real** en la cabecera en vez de mostrarse como el texto «fth-calendar»; si es emoji/texto, se antepone como antes.

### Editor/preview: toolbar, emojis y título en modo lectura (2026-06-02)

**Resumen:** Pulido del editor Markdown y su vista previa.

- **Barra de formato rediseñada:** los botones con texto abreviado ("B", "Hi", "Lk", "Img", "[ ]", ">", "</>") pasan a **iconos Feather** (negrita, cursiva, subrayado, enlace, imagen, código, viñetas, casilla) con botones planos y uniformes (30×28, sin borde por botón, fondo solo al pasar el ratón). Los casos que Feather no cubre se mantienen como glifos tipográficos limpios y consistentes: H1/H2/H3, tachado, resaltado (sobre un *swatch* amarillo), lista numerada (`1.`) y cita (`❝`). *Tooltips* internacionalizados (`tooltip.format.*`). Sin dependencias nuevas.
- **Emojis que salían como ◆? en el preview:** el WebKit de JavaFX **no renderiza las fuentes de emoji del SO** (verificado: el HTML llega con el emoji intacto, es un fallo de fuente, no de codificación). Solución: se **empaqueta una fuente de emoji monocroma** (Noto Emoji, instancia estática peso 400, `ui/preview/fonts/NotoEmoji-Regular.ttf`, ~0,9 MB) y se declara con `@font-face` **incrustada como `data:` URI base64**. Un `file://` no sirve: los documentos cargados con `loadContent` tienen origen opaco y WebKit bloquea recursos externos; un `data:` URI es del mismo origen y siempre carga. Familia `'Jylos Emoji'` al principio del grupo de emoji en la pila de fuentes. 100% offline; emojis en blanco y negro (glifos de contorno).
- **Listas desplegables (ComboBox) ilegibles en los diálogos:** la regla genérica `.combo-box` solo fijaba el radio/borde, así que el botón del combo caía al estilo claro por defecto de JavaFX (caja clara, texto invisible) en los modales. Añadidos fondo, borde, color de flecha y color de la celda mostrada a `.combo-box` en ambos temas. Además `UiDialogs` propaga ahora el stylesheet del tema **también a la `Scene`** del diálogo (no solo al `DialogPane`), para que los *popups* de los combos —ventanas aparte que leen los estilos de la escena— se vean correctamente.
- **Título en modo solo-preview:** en la vista de lectura el `TextField` del título se **sustituye por un `Label`** (`title-heading`) que se lee como un título normal, sin la apariencia ni el comportamiento de un input. El `Label` está enlazado al texto del campo (`textProperty().bind`), y `EditorController.setReadOnlyView` alterna su visibilidad.
- **Botones de la barra homogéneos:** todos los botones de formato (icono y texto) se fijan al mismo tamaño exacto (30×28, `min`/`pref`/`max`), centrados y sin separación de gráfico, para que la barra se vea uniforme.

### Fixes Git, temado de modales y coherencia SQLite (2026-06-02)

**Resumen:** Correcciones sobre la barra Git y los diálogos, más una revisión de coherencia del modo SQLite.

- **Commit Git fallaba siempre ("la operación de git falló"):** la firma GPG (`commit.gpgsign=true`) hacía fallar cada commit en apps GUI sin firmador interactivo. Ahora `GitService.commit` antepone siempre `-c commit.gpgsign=false` (igual que ya hacía `init`). El commit local funciona sin remoto; *Confirmar* hace solo commit local y *Confirmar y subir* añade `push` (luego se puede subir desde el segmento de **Sincronización**).
- **`index.lock: File exists`:** un proceso git interrumpido (o dos operaciones solapadas) dejaba un `.git/index.lock` huérfano que bloqueaba todos los `git add`/commit posteriores. Ahora `GitService` (1) **serializa** todas las llamadas a git (un único `git` en vuelo a la vez) y (2) si una orden falla por el lock, **elimina el `index.lock` huérfano y reintenta una vez**. Cubierto por `GitServiceTest.commitRecoversFromStaleIndexLock`.
- **Errores Git opacos:** `describeGitResult` ahora añade el detalle real de git (truncado a 160 car.) en los estados de error, en lugar de un mensaje genérico. Sin remoto, *Confirmar y subir* informa de `NO_REMOTE` de forma clara.
- **El mensaje de estado largo rompía la barra inferior:** un error git largo expandía el `statusLabel` y comprimía los segmentos git a "||||". Ahora `statusLabel` es el elemento flexible de la barra (`hgrow=ALWAYS`, `maxWidth=∞`), trunca con elipsis y muestra el texto completo en un *tooltip* al pasar el ratón; el `gitBar` fija su ancho mínimo (`minWidth=USE_PREF_SIZE`) para no comprimirse.
- **Colores oscuro/claro en los modales:** los diálogos de JavaFX no heredan el stylesheet de la escena, por lo que aparecían con aspecto claro (p. ej. `TextArea` blanco sobre fondo oscuro). Nuevo `ui/UiDialogs` registra los stylesheets del tema activo y los aplica a cada diálogo/alerta; reglas `.dialog-pane`/`.text-area` añadidas a ambos temas. Todos los `showAndWait()` de `DialogSupport`, `EditorController` y `MainController` (incluido el de remoto y carpeta nueva) pasan por el temado.
- **Coherencia SQLite:** *Mostrar en el explorador de archivos* se oculta en modo SQLite (no aplica sin ficheros). Nueva opción **Exportar nota…** en el menú contextual de la lista para ambos modos (evento `NoteExportRequestEvent` → `MainController.exportNote`).

### Barra Git completa (2026-06-02)

**Resumen:** La barra de estado pasa de un indicador único a **cinco segmentos**, cada uno con su icono y acción.

- **Remoto** (`⎇ Sin remoto` / `Remoto configurado`) → modal para fijar la URL del remoto sobre el git local ya iniciado.
- **N cambios** → diálogo con la lista de notas modificadas (título, fichero, `+añadidas −borradas`) y **preparado por fichero** (botón `+`/`−` → `git add`/`reset`).
- **Confirmar** → modal con mensaje de commit y botones *Confirmar* / *Confirmar y subir*.
- **Sincronización** → muestra rama y `↑`/`↓` (ahead/behind), `✓` si está al día; clic = sincronizar.
- **Historial** → diálogo con los commits de **todas las ramas** (`git log --all`), con hash, autor, fecha y refs.
- Cuando la bóveda aún no es repo, solo aparece **Inicializar Git**.

**Nuevo en `GitService`:** `listChanges` (con `git diff --numstat` para `+/−` y conteo de líneas en *untracked*), `stage`/`unstage` por fichero, `history(--all)` (campos separados por `0x1F`) y `getRemoteUrl`. Modelos `GitChange` y `GitCommit`. Los diálogos heredan el stylesheet del tema (legibles en oscuro). Todo fuera del hilo de UI.

### Sincronización con Git (2026-06-02)

**Resumen:** Sincronización de la bóveda mediante Git, implementada en Java con `ProcessBuilder` y sin librerías nativas.

- **`git/GitService.java`** (+ `GitStatus`, `GitResult`): `init` (con autor local, `.gitignore` y commit inicial), `status` (nº de cambios + ahead/behind vs upstream con `fetch`), `commit` (reintenta sin firma GPG si falla), `pull --no-rebase`, `push` (clasifica rechazos/auth/red y autoconfigura upstream), `sync` (commit → pull → push) y `setRemote`. Streams drenados en hilos aparte; timeouts.
- **UI:** indicador Git en la barra de estado (rama, `●` cambios, `↑`/`↓` ahead/behind, `✓` limpio) **clicable para sincronizar**; submenú **Herramientas → Git** (Sincronizar / Commit & push / Pull / Inicializar / Añadir remoto); comandos en la paleta (`Ctrl+Shift+S` para sincronizar).
- Solo activo con almacenamiento en **bóveda (ficheros)**; en SQLite el indicador se oculta. Todas las operaciones corren fuera del hilo de UI.
- Tests `GitServiceTest` contra un repo temporal (se saltan si no hay `git` instalado).

### UI, almacenamiento y temas (2026-06-02)

**Resumen:** Pulido de interfaz y ajustes para acabado profesional.

- **Lista de notas:** nueva opción de menú contextual *Mostrar en el explorador de archivos* (reveal en Finder/Explorer/Files, vía comandos del SO; solo en almacenamiento de ficheros). API limpia: `NoteDAO.resolveFilePath` (default vacío) → implementado en `NoteDAOFileSystem` → `NoteService.getNoteFilePath`.
- **Barra de estado:** conmutador de almacenamiento (bóveda/base de datos) a la izquierda como primer elemento; palabras/caracteres de la nota actual a la derecha con divisores `|`; eliminado el mensaje "Carpeta cargada" duplicado (`noteCountLabel` ahora muestra el conteo; el mensaje transitorio va al `statusLabel`).
- **Ajustes:** nueva preferencia de **tamaño de letra** de la interfaz (`ui.font.size`, 10–22 pt) aplicada al arrancar y al guardar.
- **Toolbar:** el botón *Cambiar diseño* usa icono `fth-layout` (antes `fth-columns`, que colisionaba con el de vista dividida del editor).
- **Temas externos:** `_template/` con `theme.properties` + `theme.css` documentados; el catálogo ignora carpetas `_`/ocultas; eliminado un `applyTheme(...)` sobrecargado muerto en `ThemeSupport`.
- **CSS:** reglas explícitas de legibilidad para los popups de `ComboBox` en ambos temas (texto/selección con variables de tema) — evita listas desplegables ilegibles en oscuro.

### Feature: vista de Grafo tipo Obsidian (2026-06-01)

**Resumen:** Nueva vista de grafo de conocimiento (nodos = notas y etiquetas, aristas = wiki-links y relaciones nota→etiqueta), renderizada con un motor force-directed propio en `<canvas>` (JS puro, sin librerías ni CDN, 100% offline) dentro de un `WebView`. Físicas tipo Obsidian (repulsión Barnes-Hut O(n log n), muelles en aristas, gravedad central y enfriamiento de *alpha* para no consumir CPU al asentarse), zoom/pan, arrastre de nodos, *hover* que resalta vecinos y atenúa el resto, clic para abrir la nota. Soporta grafo global y grafo local (nota actual + vecindario) y alternar etiquetas.

**Archivos nuevos:**
- `graph/GraphNode.java`, `graph/GraphEdge.java`, `graph/GraphData.java` (modelo + serialización JSON sin dependencias).
- `graph/GraphBuilder.java` (construye el grafo desde `NoteService`/`TagService`; aristas nota→nota vía `WikiLinkResolver`).
- `ui/graph/graph.html` (motor force-directed autocontenido en canvas).
- `ui/view/GraphView.fxml` + `ui/controller/GraphController.java` (host `WebView`, puente JS↔Java, build en hilo de fondo).
- `tests/GraphModelTest.java`.

**Archivos modificados:**
- `util/WikiLinkResolver.java`: nuevo `extractLinkTargets()` público (misma semántica que el preview ⇒ 100% compatible).
- `ui/view/MainView.fxml`: `<center>` envuelto en `StackPane` con el overlay del grafo.
- `ui/controller/MainController.java`: cableado, toggle, tema en vivo, abrir nota por id desde el grafo.
- `event/events/SystemActionEvent.java`: acción `GRAPH_VIEW`.
- `ui/view/ToolbarView.fxml` + `ui/controller/ToolbarController.java`: botón + ítem de menú (`Ctrl+G`).
- `ui/components/CommandPalette.java` + `ui/controller/CommandSupport.java`: comando `cmd.graph_view`.
- `i18n/messages*.properties`: claves `graph.*`, `action.graph_view`, `status.graph_opened`.
- `ui/css/modern-theme.css` + `ui/css/dark-theme.css`: estilos `.graph-view`/`.graph-toolbar`/`.graph-title`.

**Rationale:** Reutiliza el `WebView` (como el preview) y la resolución de wiki-links existente para máxima fidelidad y consistencia, sin añadir dependencias pesadas. El enfriamiento de *alpha* y el quadtree Barnes-Hut evitan el lag con vaults grandes; el grafo se construye fuera del hilo de JavaFX.

**Próximos pasos sugeridos:** grupos de color por carpeta/etiqueta configurables, sliders de fuerzas (repulsión/longitud), filtro de huérfanos, y modo local embebido junto al editor.

### UI: sidebar folder icon in light theme (2026-06-01)

- **modern-theme.css**: selected sidebar nav icon uses `-fx-text-muted` like the other tabs (fixes invisible white icon; no accent color).

### Themes: system mode follows OS (2026-06-01)

- **Sistema** en el menú usa siempre tema integrado (aunque Preferencias tenga tema externo).
- **Monitor** cada 1,5 s + reaplicación al enfocar la ventana cuando el menú está en Sistema.
- Detección macOS: soporta valor `(Dark)` de `defaults`.

### Themes: revert retro regression (2026-06-01)

- **Fix**: external themes load **only** their `theme.css` again (removed built-in light/dark underlay that caused white panels, scrollbars and preview).
- **Preview/dark UI**: `darkLike` in `theme.properties` drives Markdown preview and overlays.
- **Retro Phosphor**: green scrollbars, dark preview pane, note-list dividers, selected row text in palette (not white).
- Removed system-theme focus watcher and theme template folder.

### Plugins & themes (2026-06-01)

- **Plugins**: `PluginIds` (IDs estables en Command Palette), `AbstractPlugin`, `PluginContext.unregisterAllCommands()`, orden por dependencias, persistencia `plugin.disabled.*`, limpieza de menú/paneles/preview/comandos al deshabilitar, re-inicialización al volver a habilitar; `CommandPalette.removeCommandById()`.
- **Themes**: `ThemeSupport`/`ThemeCommand` unificados (detección macOS/Linux/Windows, limpieza de stylesheets, temas externos); arranque aplica preferencias antes del menú de tema; menú claro/oscuro/sistema restablece `themeSource` builtin; preferencias sin hack de tema temporal; `applyUiPreferencesFromStore` aplica tema vía `Platform.runLater`.
- **Tests**: `ThemeCommandTest`, `PluginIdsTest`.

### Notes list layout (2026-06-01)

- **NotesListController**: cells bind to list width (minus vertical scrollbar), `computePrefWidth` matches viewport, graphic clipped; preview uses wrapping `Label` instead of `TextFlow`; no horizontal scroll.
- **NotesListView.fxml** / **CSS**: list fills panel width; horizontal scrollbar hidden; panel title ellipsis.

### Tech debt closure (2026-05-31)

- **Tests**: `SQLiteTestSupport`; integration tests for WAL, folder delete/restore transactions, `NoteDAOSQLite` on real SQLite, and `DatabaseBackupService.backupDatabaseFile`.
- **NotesListController**: grid/list view mode owned here (init, switch, refresh); toolbar toggles stay in sync from `MainController`.
- **EditorController**: word count delegates to `NoteService.countWords`.
- **Plugins**: `AutoBackupPlugin` compiles again and uses safe DB backup; 9 plugin JARs rebuilt via `scripts/build-plugins.sh`.
- **NoteDAOSQLiteTest**: fixed `tagDAO` field typo (H2 contract tests retained for fast CI).

### Editor preview extraction (2026-05-31)

- **EditorController**: preview HTML, wiki-link bridge, word count, favorite/pin sync, zoom, and clipboard helpers consolidated here.
- **MainController**: ~2377 → ~2190 lines; removed mirror editor widgets, `JavaBridge`, and duplicate metadata/preview logic.
- **AutoBackupPlugin**: database backup uses `DatabaseBackupService.backupDatabaseFile()` (`VACUUM INTO` with safe fallback).

### UI controllers cleanup (2026-05-31)

- **MainController**: removed dead cached widgets, unused methods, and duplicate handlers; direct access to child controllers for folder tree and preview.
- **EditorController**, **NotesListController**, **SidebarController**, **ToolbarController**, **ContentOperations**: removed unused API and wired language/shortcuts correctly.

### SQLite hardening (2026-05-31)

- `SQLiteDB`: WAL, `busy_timeout`, `foreign_keys`; `openConnection()` throws `DataAccessException` instead of returning null; `folders` schema includes trash columns.
- `FolderDAOSQLite` / `NoteDAOSQLite`: folder delete/restore in a single transaction.
- `DatabaseBackupService`: `VACUUM INTO` with file-copy fallback; integration test asserts `journal_mode = wal`.

### Git / runtime (2026-06-01)

- `.gitignore`: `jylos/backups/` and auto-backup `*.db` patterns; backups were never in git history.
- `DatabaseBackupService`: startup SQLite backup logic moved out of `Main`.

### Code quality (2026-06-01)

- Class-level Javadoc on `Main`, `MainController`, `NotesListController`; `EventBus` example uses logger instead of `System.out`.
- `Locale.forLanguageTag` in `Main` (replaces deprecated constructor).

### Documentation (2026-05-31)

- **README.md / README.es.md**: kept banner, badges, and screenshots; fixed plugin/theme paths, doc links, and removed a hardcoded local path; documented sidebar nav and note-list preview.
- Restored [docs/LAUNCH_APP.md](docs/LAUNCH_APP.md) and [docs/EVENT_BUS_CONTRACT.md](docs/EVENT_BUS_CONTRACT.md); updated [docs/README.md](docs/README.md) index.
- No intentional removal of README branding or portfolio visuals.

## [1.0.0] - 2026-03-03

Initial release: local note-taking with Markdown preview, folders, tags, trash, favorites, command palette, optional plugin JARs, built-in and external themes, SQLite and filesystem storage backends.
