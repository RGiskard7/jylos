# Canvas

El editor Canvas abre y edita ficheros `.canvas` compatibles con Obsidian sobre una superficie infinita con zoom y paneo.

## Qué puedes hacer

- Crear, mover, redimensionar y colorear nodos de texto, enlace y grupo.
- Conectar y borrar aristas, con puntas de flecha.
- Crear nuevos canvas.
- Seleccionar varias tarjetas y moverlas, borrarlas, copiarlas y pegarlas juntas.
- Ver el lienzo en los enlaces entrantes de las notas que muestran sus tarjetas, y en el grafo. Si renombras o mueves una de esas notas, o la imagen de fondo de un grupo, Jylos puede actualizar el lienzo: ver [Renombrar y mover](/es/guides/wiki-links#renombrar-y-mover).

## Controles

- **Desplazarse:** rueda del ratón o dos dedos en el trackpad (con Mayús, en horizontal). También arrastrando el fondo con el botón central, o con el izquierdo mientras mantienes Espacio.
- **Zoom:** Cmd/Ctrl + rueda, pellizcar en el trackpad, o los botones de la barra.
- **Seleccionar:** clic en una tarjeta; Mayús+clic o Cmd/Ctrl+clic añade o quita tarjetas; arrastrar sobre el fondo dibuja un recuadro que selecciona las que toca; Cmd/Ctrl+A selecciona todas.
- **Mover:** arrastra una tarjeta seleccionada y se mueve toda la selección. Las tarjetas se ajustan a la rejilla y se alinean con los bordes y centros de las demás; los dos ajustes se activan o desactivan en el botón de ajustes de la barra y se recuerdan.
- **Copiar, cortar y pegar:** Cmd/Ctrl+C, X y V, con las aristas entre las tarjetas copiadas. Se puede pegar en otro canvas.
- **Conectar:** al pasar el ratón por una tarjeta aparece un punto en cada lado. Arrástralo hasta otra tarjeta para unirlas; si lo sueltas en el vacío, puedes crear allí una tarjeta de texto o de nota ya conectada.
- **Redimensionar:** arrastra cualquier lado o esquina de la tarjeta seleccionada.
- **Deshacer y rehacer:** Cmd/Ctrl+Z y Cmd/Ctrl+Mayús+Z.
- **Borrar:** Supr o Retroceso borra la selección.
- **Convertir en nota:** el menú de una tarjeta de texto tiene **Convertir en nota**. Crea una nota con su texto junto al lienzo, con el nombre que elijas (propone la primera línea), y la tarjeta pasa a mostrar esa nota sin moverse ni perder sus conexiones.
- **Exportar como imagen:** el botón **Más** (⋯) de la barra guarda el lienzo entero como PNG, al doble de su tamaño.
- **Saltar a un grupo:** en el mismo botón **Más**, elige un grupo y el lienzo se mueve hasta él y lo encaja en la vista.

## Seguridad

El guardado hace round-trip de forma segura: los campos desconocidos se conservan, de modo que un canvas producido o editado por otra herramienta compatible con Obsidian se mantiene intacto.

## Relacionado

- [Kanban](/es/guides/kanban) — para tableros orientados a tareas.
