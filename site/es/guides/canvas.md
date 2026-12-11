# Canvas

El editor Canvas abre y edita ficheros `.canvas` compatibles con Obsidian sobre una superficie infinita con zoom y paneo.

## Qué puedes hacer

- Crear, mover, redimensionar y colorear tarjetas de texto, de archivo (una nota, una imagen, un PDF u otro lienzo), de enlace y de grupo.
- Conectar y borrar aristas. Cada arista lleva las flechas que dice su archivo: ninguna, una al final o una en cada punta; el menú de una arista tiene **Dirección** (*Sin flechas*, *En un sentido*, *En los dos sentidos*).
- Crear nuevos canvas.
- Seleccionar varias tarjetas y moverlas, borrarlas, copiarlas y pegarlas juntas.
- Ver el lienzo en los enlaces entrantes de las notas que muestran sus tarjetas, y en el grafo. Si renombras o mueves una de esas notas, o la imagen de fondo de un grupo, Jylos puede actualizar el lienzo: ver [Renombrar y mover](/es/guides/wiki-links#renombrar-y-mover).

## Qué muestra una tarjeta

Un lienzo muestra todo lo que dice su archivo (formato JSON Canvas 1.0):

- **Una nota**, renderizada. Una tarjeta de nota que apunta a una sección (`#Encabezado`) o a un bloque (`#^id`) muestra solo esa parte, con el nombre de la sección junto al de la nota.
- **Otro lienzo**, dibujado y encajado en la tarjeta, con sus grupos, tarjetas, aristas y colores.
- **Un PDF**, su primera página y cuántas páginas tiene.
- **Una página web**: una tarjeta de enlace tiene el botón **Cargar página**, que muestra la página dentro de la tarjeta. Abrir un lienzo no conecta con ninguna web: la página se carga solo cuando lo pides, y sigue cargada mientras editas el lienzo.
- **La imagen de fondo de un grupo**, como dice el archivo: llenando el grupo (`cover`), entera (`ratio`) o en mosaico (`repeat`).

## Lienzos en notas

`![[Tablero.canvas]]` en una nota muestra un dibujo del lienzo (sus grupos con su imagen de fondo, tarjetas, aristas, flechas y colores) a todo el ancho de la nota, en la vista de lectura y en la vista previa en vivo. Un lienzo vacío, que no existe o privado muestra un aviso, y nada de lo que contiene un lienzo privado.

## Controles

- **Desplazarse:** rueda del ratón o dos dedos en el trackpad (con Mayús, en horizontal). También arrastrando el fondo con el botón central, o con el izquierdo mientras mantienes Espacio.
- **Zoom:** Cmd/Ctrl + rueda, pellizcar en el trackpad, o los botones de la barra. Mayús+1, o el botón de ajustar de la barra, encaja todas las tarjetas en la vista.
- **Donde se dejó:** un lienzo se abre donde se miró por última vez, con el mismo zoom, también al volver a abrir la app; uno que se abre por primera vez encaja todas sus tarjetas en la vista. Se guarda en este ordenador, no en el archivo `.canvas`.
- **Seleccionar:** clic en una tarjeta; Mayús+clic o Cmd/Ctrl+clic añade o quita tarjetas; arrastrar sobre el fondo dibuja un recuadro que selecciona las que toca; Cmd/Ctrl+A selecciona todas.
- **Mover:** arrastra una tarjeta seleccionada y se mueve toda la selección. Las tarjetas se ajustan a la rejilla y se alinean con los bordes y centros de las demás; los dos ajustes se activan o desactivan en el botón de ajustes de la barra y se recuerdan.
- **Copiar, cortar y pegar:** Cmd/Ctrl+C, X y V, con las aristas entre las tarjetas copiadas. Se puede pegar en otro canvas.
- **Conectar:** al pasar el ratón por una tarjeta aparece un punto en cada lado. Arrástralo hasta otra tarjeta para unirlas; si lo sueltas en el vacío, puedes crear allí una tarjeta de texto o de nota ya conectada.
- **Redimensionar:** arrastra cualquier lado o esquina de la tarjeta seleccionada.
- **Deshacer y rehacer:** Cmd/Ctrl+Z y Cmd/Ctrl+Mayús+Z.
- **Borrar:** Supr o Retroceso borra la selección.
- **Traer al frente y enviar al fondo:** el menú de una tarjeta la pone encima o debajo de las que se le superponen. Los grupos se dibujan siempre debajo de las demás tarjetas, así que un grupo pasa encima o debajo de los otros grupos. El orden se guarda en el archivo `.canvas`, en el orden de sus tarjetas.
- **Convertir en nota:** el menú de una tarjeta de texto tiene **Convertir en nota**. Crea una nota con su texto junto al lienzo, con el nombre que elijas (propone la primera línea), y la tarjeta pasa a mostrar esa nota sin moverse ni perder sus conexiones.
- **Exportar como imagen:** el botón **Más** (⋯) de la barra guarda el lienzo como PNG. Antes pregunta:
  - **Todo el lienzo** o **Lo que se ve**;
  - el **tamaño**, de 1× a 4× (por defecto 2×). Para todo el lienzo, 1× es su tamaño al 100 %; para lo que se ve, 1× es como se ve en pantalla;
  - **Ocultar el texto**: cada línea de texto se convierte en una barra de su largo, y las páginas web y las de PDF no salen. Sirve para enseñar la forma de un lienzo sin lo que dice.

  El diálogo dice cuántos píxeles tendrá la imagen. Si pasaría de 16384 píxeles por lado o de 32 megapíxeles, se hace más pequeña y lo avisa. Los botones **Cargar página** y los puntos de conexión no salen en la imagen.
- **Saltar a un grupo:** en el mismo botón **Más**, elige un grupo y el lienzo se mueve hasta él y lo encaja en la vista.

## Seguridad

El guardado hace round-trip de forma segura: los campos desconocidos se conservan, de modo que un canvas producido o editado por otra herramienta compatible con Obsidian se mantiene intacto.

## Para agentes

Con el servidor MCP activo, un agente puede leer un lienzo (`read_canvas`), crear uno (`create_canvas`), añadirle tarjetas y aristas (`add_to_canvas`), cambiar una tarjeta (`update_canvas_node`) y quitar tarjetas y aristas (`remove_from_canvas`). El resto del archivo queda como estaba, un lienzo privado no se lee ni se cambia, y un lienzo abierto en la app muestra el cambio al momento. Ver [MCP.md](https://github.com/RGiskard7/jylos/blob/main/docs/MCP.md).

## Relacionado

- [Kanban](/es/guides/kanban) — para tableros orientados a tareas.
