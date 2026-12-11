# Jylos

<div align="center">
  <strong>Español</strong> |
  <a href="README.md">English</a>
</div>

<div align="center">
  <img src="resources/images/banner.png" alt="Banner de Jylos" style="width: 100%; max-width: 100%;">
</div>

<div align="center">

[![Licencia: MIT](https://img.shields.io/badge/Licencia-MIT-yellow.svg)](LICENSE)
[![Versión](https://img.shields.io/github/v/release/RGiskard7/jylos?label=versi%C3%B3n&color=success)](https://github.com/RGiskard7/jylos/releases/latest)
[![Java](https://img.shields.io/badge/Java-21+-orange.svg)](https://www.oracle.com/java/)
[![JavaFX](https://img.shields.io/badge/JavaFX-23-blue.svg)](https://openjfx.io/)
[![SQLite](https://img.shields.io/badge/SQLite-3-lightgrey.svg)](https://www.sqlite.org/)
[![Maven](https://img.shields.io/badge/Maven-3.9+-red.svg)](https://maven.apache.org/)
[![Plataforma](https://img.shields.io/badge/Plataforma-Windows%20%7C%20macOS%20%7C%20Linux-lightgrey.svg)]()

</div>

<div align="center">
  <strong>Gestión del conocimiento local-first de escritorio: notas Markdown, wiki-links, backlinks, grafo de conocimiento interactivo, Kanban, archivos canvas, cifrado por nota, plugins y almacenamiento SQLite o bóveda Markdown.</strong>
</div>

<br>

<div align="center">
  <a href="https://jylos.es/">jylos.es</a>
</div>

## Descarga

Los paquetes precompilados para las principales plataformas están disponibles en la [página de Releases](../../releases/latest):

- **Windows** — instalador `.exe`, instalador `.msi`, ZIP portable
- **Linux** — DEB/RPM (vía `jpackage`), `.pkg.tar.zst` para Arch Linux (pacman)
- **macOS** — instalador `.dmg` para Apple Silicon; en Mac con Intel usa JBang o compila desde fuente
- **Linux x64** — uber-JAR (requiere Java 21). Incluye JavaFX solo para Linux: en otros sistemas usa JBang, que añade el JavaFX de tu sistema
- **Vía [JBang](https://www.jbang.dev/)** — un solo comando, sin compilar:
  ```bash
  jbang jylos@RGiskard7/jylos
  ```
  JBang descarga automáticamente Java 21 y los módulos JavaFX si hacen falta.

## Índice

- [Jylos](#jylos)
  - [Descarga](#descarga)
  - [Índice](#índice)
  - [Por qué Jylos](#por-qué-jylos)
  - [Resumen](#resumen)
  - [Funcionalidades](#funcionalidades)
    - [Núcleo](#núcleo)
    - [Editor y vista previa](#editor-y-vista-previa)
    - [Tablero Kanban](#tablero-kanban)
    - [Notas privadas (cifrado)](#notas-privadas-cifrado)
    - [Grafo de conocimiento](#grafo-de-conocimiento)
    - [Plantillas y nota diaria](#plantillas-y-nota-diaria)
    - [Compatibilidad con Obsidian](#compatibilidad-con-obsidian)
    - [Bóveda, Git y adjuntos (modo filesystem)](#bóveda-git-y-adjuntos-modo-filesystem)
    - [Productividad](#productividad)
    - [UI/UX](#uiux)
    - [Extensibilidad](#extensibilidad)
  - [Capturas](#capturas)
  - [Stack Tecnológico](#stack-tecnológico)
  - [Requisitos](#requisitos)
  - [Inicio Rápido](#inicio-rápido)
    - [1) Clonar](#1-clonar)
    - [2) Compilar](#2-compilar)
    - [3) Ejecutar](#3-ejecutar)
  - [Scripts y Comandos (Todos los SO)](#scripts-y-comandos-todos-los-so)
    - [Matriz Build / Run](#matriz-build--run)
    - [Tests y Gates de Calidad](#tests-y-gates-de-calidad)
    - [Javadoc](#javadoc)
    - [Plugins (JAR externos)](#plugins-jar-externos)
    - [Temas (externos)](#temas-externos)
    - [Empaquetado (instaladores nativos)](#empaquetado-instaladores-nativos)
    - [Ejecución Maven (desarrollo)](#ejecución-maven-desarrollo)
  - [Estructura del Proyecto](#estructura-del-proyecto)
  - [Configuración](#configuración)
    - [Almacenamiento](#almacenamiento)
    - [Iconos de la aplicación](#iconos-de-la-aplicación)
    - [Temas](#temas)
    - [Snippets CSS](#snippets-css)
    - [Plugins](#plugins)
  - [Documentación](#documentación)
  - [Resolución de Problemas](#resolución-de-problemas)
    - [Errores JavaFX Runtime](#errores-javafx-runtime)
    - [JAR no encontrado](#jar-no-encontrado)
    - [Java o Maven no encontrados](#java-o-maven-no-encontrados)
    - [Warnings de parent-POM JavaFX](#warnings-de-parent-pom-javafx)
  - [Contribución](#contribución)
    - [Convenio del changelog](#convenio-del-changelog)
  - [Licencia y marcas](#licencia-y-marcas)

## Por qué Jylos

Jylos es una aplicación de gestión del conocimiento local-first: notas Markdown, wiki-links, backlinks, grafo de conocimiento interactivo, tablero Kanban, cifrado opcional por nota, sistema de plugins y, a tu elección, almacenamiento en **SQLite** o en una **bóveda Markdown** plana en disco.

Los flujos de trabajo que Obsidian popularizó — wiki-links, backlinks, navegación mediante grafo — fueron una inspiración directa para Jylos, y quien ya esté cómodo con ese estilo de toma de notas se encontrará en terreno familiar desde el primer momento. Jylos es, no obstante, una aplicación independiente: su propio código en Java/JavaFX, su propio modelo de almacenamiento (SQLite o bóveda Markdown plana), su propia arquitectura de plugins y sus propias decisiones de diseño. Es open-source y con licencia MIT. Cada persona elige la herramienta que mejor se adapte a su flujo de trabajo.

En concreto:

- **Local-first y offline** — tus notas son ficheros `.md` planos (modo bóveda) o una única base de datos SQLite; los datos son tuyos, sin backend en la nube, sin cuenta, sin telemetría.
- **Una app de escritorio enfocada** — un solo usuario, escrita en Java/JavaFX, funciona en Windows, macOS y Linux.
- **Gratis y con licencia MIT** — un proyecto open-source para la comunidad.

## Resumen

Jylos es una app de escritorio Java 21 + JavaFX 23 para notas Markdown enlazadas:

- Editor Markdown CodeMirror 6 con vista previa en vivo por defecto, vista de lectura dedicada, modo fuente opcional y vista de lectura enlazada lado a lado (GFM, matemáticas KaTeX, emoji)
- **Dos diseños**: un árbol **Explorador** con carpetas y notas juntas, o el **clásico** en columnas carpetas | notas | editor (lado a lado o apiladas). Se elige con el botón de diseño de la barra superior o en Preferencias
- **Pestañas como en VS Code**: un clic abre la nota en la pestaña actual; Cmd/Ctrl+clic, clic central o "Abrir en pestaña nueva" abren otra. El grafo y los tableros Kanban también se abren en pestañas, y **Jylos reabre la última sesión** al arrancar
- Jerarquía de carpetas + etiquetas + favoritos + recientes + papelera
- **Enlaces internos compatibles con Obsidian** (`[[wiki-links]]`, `[texto](nota.md)`) con clic en la vista previa
- **Grafo de conocimiento** (vista global de la bóveda o grafo local alrededor de la nota abierta)
- **Panel de enlaces**: menciones con enlace, menciones sin enlace (un clic las convierte en enlace) y enlaces salientes de la nota abierta
- **Plantillas**, con la sintaxis de **Templater** opcional, **nota diaria** y ajustes de cada bóveda en Preferencias → Bóveda
- **Comparte bóveda con Obsidian**: Jylos no escribe nada suyo en las notas, deja las propiedades como estaban escritas y puede tomar de Obsidian los ajustes de plantillas, nota diaria y Templater y los marcadores (de `.obsidian` solo lee)
- **Tablero Kanban** guardado dentro de una nota, y **modo concentración** sin distracciones
- **Editor de Canvas**: abre y edita ficheros `.canvas` compatibles con Obsidian (JSON Canvas 1.0) en un lienzo infinito con pan/zoom — tarjetas de texto, archivo, enlace y grupo; aristas sin flecha, con una o con dos; tarjetas que muestran su nota (o solo una sección), PDF, imagen, otro lienzo o página web; imagen de fondo en los grupos; traer al frente / enviar al fondo, convertir en nota, exportar como PNG; incrustar un lienzo en una nota con `![[Tablero.canvas]]`; el guardado hace round-trip seguro (preserva campos desconocidos)
- **Bases**: tablas, listas y tarjetas de tus notas a partir de una base en YAML (un bloque ```` ```base ```` o un archivo `.base`, el formato de las bases de Obsidian), con filtros, fórmulas, grupos y resúmenes; los `.base` se abren en su pestaña, donde sus vistas se ordenan, filtran y editan
- **Notas privadas**: cifrado opcional del cuerpo con AES-256 tras una contraseña maestra, con desbloqueo por-nota o global y protección frente a borrado
- Paleta de comandos (`Ctrl+P`) y conmutador rápido (`Ctrl+O`)
- Plugins externos (JAR en `jylos/plugins/`, desde `plugins-source/`) y temas (`themes/` → `jylos/themes/`)
- Almacenamiento: **SQLite** (por defecto) o **bóveda Markdown** en disco (`.md` + frontmatter YAML; menú **Git** opcional)

## Funcionalidades

### Núcleo

- Crear, editar, guardar, eliminar y restaurar notas
- Carpetas y subcarpetas jerárquicas
- **Diseño Explorador**: un solo árbol con carpetas y notas, que lee cada carpeta al desplegarla; un filtro que busca por nombre en toda la bóveda (sin distinguir mayúsculas ni acentos), orden de notas por nombre, edición o creación, y un botón para mostrar en el árbol la nota abierta. El panel de notas solo aparece para los resultados de búsquedas y etiquetas
- **Pestaña nueva** (`Ctrl/Cmd+T`) con nueva nota, nuevo lienzo, ir a archivo, grafo, Kanban y nueva base
- **Espacios de trabajo como contextos**: la barra de estado muestra el espacio en uso y permite cambiarlo, guardarlo o gestionarlos; la última sesión (pestañas con su atrás y adelante) vuelve al arrancar
- Etiquetas con asignación/eliminación (SQLite y bóveda)
- Favoritos y notas recientes
- Papelera con restauración de notas y carpetas anidadas
- **Búsqueda de texto completo** en títulos y cuerpos (navegación desde resultados)
- Ordenación y vistas lista/cuadrícula (título, preview, fechas) en el diseño clásico

### Editor y vista previa

- Editor Markdown basado en un bundle offline de CodeMirror 6, con resaltado de sintaxis adaptado al tema, presentación fuente/vista previa en vivo, selección, deshacer/rehacer, búsqueda/reemplazo, portapapeles, menú contextual y autocompletado `[[`
- **Pestañas** como en VS Code: un clic sustituye la nota de la pestaña actual, una nota ya abierta activa su pestaña, y Cmd/Ctrl+clic, clic central o el menú contextual abren una pestaña nueva ("Abrir siempre las notas en una pestaña nueva" en Preferencias vuelve a una pestaña por nota)
- **Estado de guardado y modo del editor en la barra de estado**: "Guardado" / "Sin guardar" (el tooltip indica cada cuánto se autoguarda) y el modo actual, que abre un menú para cambiar entre vista previa en vivo, fuente, lectura y lectura enlazada
- **Autocompletado de `[[`** para títulos de nota (sin distinguir tildes ni mayúsculas, lo más parecido primero); barra de formato plegable (negrita, listas, enlaces, …)
- **Propiedades** tras un botón en la cabecera de la nota, en edición y en lectura; los enlaces en propiedades (`up: "[[Índice]]"`) cuentan en el grafo y los backlinks
- **Emojis en color** en el editor, la vista de lectura y el PDF, e imágenes **WebP**
- La **vista previa en vivo** muestra cada elemento renderizado y solo revela el Markdown del elemento bajo el cursor (encabezados, citas y listas, por línea), todo renderizado mientras el editor no tiene el foco, manteniendo un único documento editable y un único historial de deshacer. Dibuja los callouts y las notas incrustadas en su propia línea como la vista de lectura, las imágenes incrustadas con `![[…]]`, las fórmulas con el KaTeX incluido, las notas al pie como números, las `#etiquetas` clicables (Cmd/Ctrl+clic), los `%%comentarios%%` y los identificadores de bloque atenuados, y el lenguaje de cada bloque de código; nada se renderiza dentro del código
- Una única acción libro/lápiz alterna entre edición y lectura; el modo fuente se configura en Preferencias y la vista de lectura enlazada lado a lado es un comando independiente de Ver
- La vista de lectura separada sigue siendo el render completo canónico para transclusiones, KaTeX y plugins de preview
- Markdown con tablas GFM, autolinks y tachado; resaltado de bloques de código en la vista previa (highlight.js)
- **KaTeX** para `$…$`, `$$…$$` y delimitadores LaTeX (assets offline en el JAR)
- Emoji en preview mediante glifos rasterizados (fiables en el WebView de JavaFX)
- **Resolución de wiki-links** compartida con el grafo y los backlinks (`WikiLinkResolver`)
- **Transclusión / embeds**: `![[Nota]]` (o `![[Nota#Encabezado]]`, o un solo bloque con `![[Nota#^id]]`) incrusta el contenido renderizado de otra nota en la vista previa, con encabezado clicable; recursión acotada con detección de ciclos
- **Sintaxis de Obsidian en la vista de lectura**: callouts (`> [!tip] Título`, plegables con `+`/`-`), `==resaltado==`, `%%comentarios%%` ocultos, notas al pie (`[^1]` y en línea `^[…]`), identificadores de bloque (`^id`) a los que apuntan los enlaces e incrustaciones `[[Nota#^id]]`, y `#etiquetas` clicables que muestran las notas con esa etiqueta; nada de esto se aplica dentro del código. Los enlaces a un encabezado o bloque abren la nota ahí, y `[[#Encabezado]]` salta dentro de la nota
- **Rich links**: pega una URL para insertarla como tarjeta visual (título, descripción, miniatura, dominio) — la metadata se descarga en segundo plano; los enlaces externos abren en el navegador del sistema
- **Modo concentración** (`Ctrl/Cmd+Shift+F`): oculta todo salvo el editor
- Las proporciones de los paneles divididos se recuerdan entre sesiones

### Tablero Kanban

- Un tablero es una nota normal cuyo cuerpo Markdown contiene columnas (`## Encabezado`) y tarjetas de texto (`- tarjeta`)
- Abrir con **Ver → Tablero Kanban** o **`Ctrl/Cmd+K`**; elige o crea tableros desde la barra
- Añadir/renombrar/borrar columnas, crear/editar/borrar tarjetas y **arrastrar tarjetas entre columnas**
- Una tarjeta puede enlazar a una nota (`[[Título]]`) o **convertirse en nota**
- **Límites WIP** por columna (`[wip=N]`, el contador se pone rojo al superarse) y **colores** (`[color=#rrggbb]`) — ambos guardados en la línea de encabezado, configurables desde el menú de columna
- Las tarjetas que referencian una imagen o PDF (`![…](foto.png)`, `[[escaneo.pdf]]`) muestran una **miniatura embebida** (primera página del PDF vía PDFBox)

### Notas privadas (cifrado)

- Marca una nota como privada para cifrar **solo su cuerpo** en reposo (AES-256-GCM) — desde **Herramientas → Hacer Nota Privada/Pública** (`Ctrl/Cmd+Shift+L`) o el menú contextual de la nota
- Una única **contraseña maestra** las protege (clave derivada con PBKDF2; la contraseña nunca se guarda). Abrir una nota bloqueada pide desbloquear **solo esa nota**; **Herramientas → Desbloquear Notas Privadas** las revela todas, y **Bloquear Notas Privadas** vuelve a bloquear
- Un **candado** marca las notas privadas en la lista y en el editor (cerrado = bloqueada, abierto = legible esta sesión)
- Las notas privadas están **protegidas frente a borrado y exportación** — hazla normal primero
- Funciona en **ambos** modos: columna dedicada en SQLite, flag `private:` en el frontmatter de la bóveda; los metadatos quedan legibles, así que una nota bloqueada se muestra como 🔒 sin la clave

### Grafo de conocimiento

- Se abre en su pestaña: **Ver → Vista de Grafo**, botón en barra o **`Ctrl+G`** / paleta de comandos
- **Grafo global**: todas las notas y aristas resueltas por wiki-links; nodos de **etiquetas**, adjuntos, huérfanas y enlaces no resueltos opcionales
- **Grafo local**: la nota abierta y sus vecinas, de 1 a 5 saltos, con enlaces entrantes, salientes y entre vecinas
- **Grupos de color**: una consulta (texto, `path:`, `file:` o `tag:`) con un color; cada nota toma el del primero que coincide
- Fuerzas, tamaños y dibujo: una nota con muchos enlaces sigue viéndose grande de lejos, al pasar el ratón se resaltan solo sus enlaces y las líneas son de un gris discreto
- Simulación de fuerzas en **Canvas JavaFX** (repulsión Barnes–Hut, muelles, enfriamiento de alpha — en reposo no consume CPU)
- Zoom/pan, arrastrar nodos, **clic en nota para abrirla**; fuerzas, filtros, grupos y opciones del grafo local se recuerdan

### Plantillas y nota diaria

- **Carpeta de plantillas** en Preferencias → Bóveda (con sus subcarpetas); **Edición → Insertar plantilla…** escribe una plantilla en el cursor y fusiona sus propiedades con las de la nota
- Las variables de Obsidian: `{{title}}`, `{{date}}`, `{{time}}` y `{{date:FORMATO}}` con los formatos de Obsidian (moment), en inglés y español; además, **Insertar fecha / hora actual**
- **Nota diaria** (`Ctrl/Cmd+Shift+D`) con su carpeta, su formato de nombre (`YYYY/MM/DD` crea carpetas) y su plantilla; las notas nuevas pueden ir a la carpeta que estás viendo, a la raíz o a una carpeta elegida
- **Sintaxis de Templater** (opcional): `tp.date`, `tp.file`, `tp.frontmatter` y `tp.system` con el control de espacios de Templater, el cursor y las plantillas por carpeta; lo que ejecuta JavaScript se deja tal cual y se avisa
- Los ajustes se guardan en la bóveda (`.jylos/settings.json`), así que cada bóveda tiene los suyos. Guía: [Plantillas y nota diaria](https://jylos.es/es/guides/templates)

### Compatibilidad con Obsidian

- Jylos y Obsidian pueden abrir la misma bóveda: Jylos no escribe nada suyo en las notas (favoritos y fijadas van en `.jylos/`), deja byte a byte las propiedades que no cambian y las lee como YAML 1.2, así que las dos apps las leen igual
- **Herramientas → Limpiar metadatos de Jylos…** quita los campos que escribían versiones anteriores, con copia de cada nota
- **Herramientas → Importar ajustes de Obsidian…** toma los ajustes de plantillas, nota diaria, ubicación de las notas nuevas y Templater de los plugins que Obsidian tiene activos; **Importar marcadores de Obsidian** convierte los marcadores en favoritos. De `.obsidian` solo se lee
- Guía: [Compatibilidad con Obsidian](https://jylos.es/es/guides/obsidian-compatibility)

### Bóveda, Git y adjuntos (modo filesystem)

- Bóveda Markdown con layout opcional por carpetas; los archivos no-`.md` (PDF, imágenes) se abren con visores integrados
- **Git** si la bóveda es un repositorio: estado, preparar/despreparar, commit con mensaje y sincronización push/pull — todo en el **panel Git Sync** unificado (menú **Git**)

### Productividad

- **Panel derecho**: una fila de pestañas, una por vista — **enlaces entrantes** (menciones con enlace y la línea de cada una, menciones sin enlace con un botón **Enlazar**), **enlaces salientes** (uno que no existe crea la nota) y las vistas de los plugins (esquema, calendario…)
- **Nota diaria** y **nueva nota desde plantilla** — ver [Plantillas y nota diaria](#plantillas-y-nota-diaria)
- Exportación por nota y **exportación masiva** de la bóveda a HTML/PDF
- Importar/exportar notas individuales
- **Importar una bóveda**, cualquier carpeta de notas Markdown, de Obsidian, de Jylos o de otra app (jerarquía de carpetas, propiedades y etiquetas preservadas; las carpetas que empiezan por punto, como `.obsidian/`, se omiten; las imágenes y demás adjuntos no se copian), o un export **`.enex` de Evernote** (ENML convertido a Markdown, etiquetas conservadas, adjuntos marcados como placeholder) — menú Archivo. Importar copia las notas, e importar otra vez la misma bóveda trae solo lo que aún no está; para trabajar con una bóveda tal como está, con sus adjuntos, abre su carpeta como bóveda
- **Historial de versiones de nota** (Herramientas → Historial de la Nota, `Ctrl/Cmd+Shift+H`): snapshots locales antes de cada guardado (coalescidos, máximo 50 por nota), con visor de **diff** por líneas y **restauración** en un clic; los snapshots de notas privadas permanecen cifrados

### UI/UX

- Temas claro, oscuro y **sistema** (sigue el SO cuando eliges Sistema) + temas CSS externos
- **Snippets CSS**: coloca ficheros `.css` en `snippets/` y actívalos en Preferencias para retocar la interfaz sobre el tema activo
- Temas externos en `themes/`: Gruvbox, Gruvbox Material, Nord, Catppuccin (Mocha y Latte), Rosé Pine (y Dawn) y Retro Phosphor — se descargan en la [página de temas](https://jylos.es/es/guides/themes)
- **Iconos de colores** por tipo (opcional), **color propio por carpeta** y **tamaño de iconos** aparte del texto; todo crece con la letra de la interfaz
- Preferencias de botones lateral/editor (texto/iconos/auto)
- Barra lateral centrada (carpetas, etiquetas, recientes, favoritos, papelera)
- Menú de diseño en la barra superior: Explorador, clásico en columnas o clásico apilado; la elección se recuerda
- Interfaz en **inglés** y **español** (`i18n/messages*.properties`)
- Iconos de barra/menús: fuente **Feather** y **Bootstrap Icons** vía Ikonli (`fth-*` / `bi-*` en FXML)

### Extensibilidad

- Plugins JAR en `jylos/plugins/` (`scripts/build-plugins.sh`; bytecode **Java 21**)
- Gestor de plugins con **plugins principales** (vienen y se actualizan con Jylos, solo se encienden o apagan) y **plugins de la comunidad** (en tu carpeta de plugins; modo restringido hasta que los permites), IDs estables y carga/deshabilitado seguro
- API de plugins: paleta de comandos, menús, paneles laterales, enhancers del preview, **botones de toolbar**, **hooks del editor** (`onBeforeTextInsert` / `onBeforeSave` / `onAfterSave`), vistas de archivo, acciones pulsables, render de Markdown y herramientas y recursos MCP — ver [docs/PLUGINS.md](docs/PLUGINS.md)
- **Mermaid** integrado en preview (fuente en `plugins-source/`)
- Catálogo de temas externos con fallback seguro

## Capturas

<div align="center">
  <img src="resources/images/interfaz-33.png" alt="Diseño Explorador y vista previa en vivo, con el panel de enlaces" style="width: 100%; max-width: 100%; display: block;">
  <p><em>Diseño Explorador y vista previa en vivo, con el panel de enlaces</em></p>
  <img src="resources/images/interfaz-34.png" alt="Fuente y vista de lectura enlazada, lado a lado" style="width: 100%; max-width: 100%; display: block;">
  <p><em>Fuente y vista de lectura enlazada, lado a lado</em></p>
  <img src="resources/images/interfaz-35.png" alt="Diagramas Mermaid en la vista de lectura" style="width: 100%; max-width: 100%; display: block;">
  <p><em>Diagramas Mermaid en la vista de lectura</em></p>
  <img src="resources/images/interfaz-36.png" alt="Grafo global de una bóveda grande, con grupos de color" style="width: 100%; max-width: 100%; display: block;">
  <p><em>Grafo global de una bóveda grande, con grupos de color</em></p>
  <img src="resources/images/interfaz-37.png" alt="Ajustes del grafo: filtros, grafo local y grupos de color" style="width: 100%; max-width: 100%; display: block;">
  <p><em>Ajustes del grafo: filtros, grafo local y grupos de color</em></p>
  <img src="resources/images/interfaz-38.png" alt="Grafo local alrededor de una nota" style="width: 100%; max-width: 100%; display: block;">
  <p><em>Grafo local alrededor de una nota</em></p>
  <img src="resources/images/interfaz-39.png" alt="Tablero Kanban dentro de una nota" style="width: 100%; max-width: 100%; display: block;">
  <p><em>Tablero Kanban dentro de una nota</em></p>
  <img src="resources/images/interfaz-40.png" alt="Canvas compatible con Obsidian" style="width: 100%; max-width: 100%; display: block;">
  <p><em>Canvas compatible con Obsidian</em></p>
  <img src="resources/images/interfaz-41.png" alt="Consultas Dataview sobre las propiedades de las notas" style="width: 100%; max-width: 100%; display: block;">
  <p><em>Consultas Dataview sobre las propiedades de las notas</em></p>
  <img src="resources/images/interfaz-42.png" alt="Gestor de plugins: principales y de la comunidad" style="width: 100%; max-width: 100%; display: block;">
  <p><em>Gestor de plugins: principales y de la comunidad</em></p>
  <img src="resources/images/interfaz-43.png" alt="Preferencias → Bóveda: plantillas, nota diaria y Templater" style="width: 100%; max-width: 100%; display: block;">
  <p><em>Preferencias → Bóveda: plantillas, nota diaria y Templater</em></p>
  <img src="resources/images/interfaz-44.png" alt="Paleta de comandos" style="width: 100%; max-width: 100%; display: block;">
  <p><em>Paleta de comandos</em></p>
  <img src="resources/images/interfaz-45.png" alt="Diseño clásico: carpetas, notas y editor en columnas" style="width: 100%; max-width: 100%; display: block;">
  <p><em>Diseño clásico: carpetas, notas y editor en columnas</em></p>
  <img src="resources/images/interfaz-46.png" alt="Tema externo: Gruvbox Material" style="width: 100%; max-width: 100%; display: block;">
  <p><em>Tema externo: Gruvbox Material</em></p>
  <img src="resources/images/interfaz-47.png" alt="Tema claro" style="width: 100%; max-width: 100%; display: block;">
  <p><em>Tema claro</em></p>
</div>

## Stack Tecnológico

- Java 21
- JavaFX 23
- Maven 3.9+
- SQLite JDBC
- CodeMirror 6 integrado en JavaFX WebView (editor Markdown offline con fuente y vista previa en vivo)
- JavaFX WebView + CommonMark (vista previa Markdown renderizada; assets offline de highlight.js y KaTeX)
- Ikonli (iconos Feather + Bootstrap Icons)
- PDFBox + OpenHTMLToPDF (exportar/visor PDF)
- JUnit 5 + H2 (tests)

## Requisitos

1. Java JDK 21
2. Maven 3.9+

Comprobación:

```bash
java -version
mvn -version
```

## Inicio Rápido

### 1) Clonar

```bash
git clone https://github.com/RGiskard7/jylos.git
cd jylos
```

### 2) Compilar

Desde la raíz del repositorio (genera `jylos/target/jylos-<versión>-uber.jar`):

```bash
./scripts/build_all.sh
```

```powershell
.\scripts\build_all.ps1
```

Equivalente Maven:

```bash
mvn -f jylos/pom.xml clean package -DskipTests
```

### 3) Ejecutar

**Opción A — JBang (sin compilar):**

```bash
jbang jylos@RGiskard7/jylos
```

**Opción B — Launcher** (configura el `--module-path` de JavaFX; requiere el uber-JAR del paso 2):

```bash
./scripts/launch-jylos.sh
```

```powershell
.\scripts\launch-jylos.bat
# o
.\scripts\launch-jylos.ps1
```

`run_all.*` es un runner alternativo. `java -jar` sin module-path suele fallar con JavaFX.

## Scripts y Comandos (Todos los SO)

Todos los comandos asumen la **raíz del repositorio** (la carpeta que contiene `jylos/` y `scripts/`).

### Matriz Build / Run

| Propósito | Linux/macOS | Windows PowerShell | Windows CMD |
|---|---|---|---|
| Compilar app | `./scripts/build_all.sh` | `.\scripts\build_all.ps1` | N/A |
| Ejecutar app (runner dev) | `./scripts/run_all.sh` | `.\scripts\run_all.ps1` | N/A |
| Ejecutar app (launcher recomendado) | `./scripts/launch-jylos.sh` | `.\scripts\launch-jylos.ps1` | `.\scripts\launch-jylos.bat` |

### Tests y Gates de Calidad

La política de testing y tipos de prueba está documentada en [docs/TESTING.md](docs/TESTING.md).

```bash
mvn -f jylos/pom.xml test
mvn -f jylos/pom.xml clean test
```

```bash
./scripts/smoke-phase-gate.sh
./scripts/hardening-storage-matrix.sh
```

```powershell
.\scripts\smoke-phase-gate.ps1
.\scripts\hardening-storage-matrix.ps1
```

### Javadoc

Genera la documentación de API con Maven:

```bash
mvn -f jylos/pom.xml javadoc:javadoc
```

El sitio generado queda en `jylos/target/reports/apidocs/` y está ignorado por Git de forma intencionada.

### Plugins (JAR externos)

```bash
./scripts/build-plugins.sh
./scripts/build-plugins.sh --clean
```

```powershell
.\scripts\build-plugins.ps1
.\scripts\build-plugins.ps1 -Clean
```

### Temas (externos)

```bash
./scripts/build-themes.sh
./scripts/build-themes.sh --clean
./scripts/build-themes.sh --appdata
```

```powershell
.\scripts\build-themes.ps1
.\scripts\build-themes.ps1 -Clean
.\scripts\build-themes.ps1 -AppData
```

### Empaquetado (instaladores nativos)

**Requisitos:** **JDK 21+** completo (no JRE) con `jpackage` en `PATH`. Ejecutar desde la **raíz del repositorio**.

Cada script `package-*` compila el uber-JAR, opcionalmente `build-plugins.sh`, y llama a `jpackage`. Clase principal: `com.example.jylos.Launcher`.

| Plataforma | Comando | Salida típica |
|---|---|---|
| macOS (DMG) | `./scripts/package-macos.sh` | `jylos/target/installers/Jylos-<versión>.dmg` |
| Linux (deb/rpm) | `./scripts/package-linux.sh` | `jylos/target/installers/` |
| Arch Linux (pacman) | `./scripts/package-linux-arch.sh` (en Arch, como usuario normal) | `jylos/target/installers/jylos-linux-amd64.pkg.tar.zst` |
| Windows portable (app-image) | `.\scripts\package-windows.ps1` | `jylos\target\installers\Jylos\` |
| Windows instalador .exe (WiX) | `.\scripts\package-windows-exe.ps1` | `jylos\target\installers\Jylos-<versión>.exe` |
| Windows instalador .msi (WiX) | `.\scripts\package-windows-msi.ps1` | `jylos\target\installers\Jylos-<versión>.msi` |

```bash
./scripts/package-macos.sh
./scripts/package-linux.sh
```

```powershell
.\scripts\package-windows.ps1
```

Iconos: ventana y diálogo Acerca de usan `jylos/src/main/resources/icons/app-icon.png`; instaladores usan `icon.{icns,ico,png}` (`app.properties` y [jylos/src/main/resources/icons/README.md](jylos/src/main/resources/icons/README.md)). Detalle: [docs/PACKAGING.md](docs/PACKAGING.md).

### Ejecución Maven (desarrollo)

Preferir los launchers para JavaFX. Con Maven:

```bash
mvn -f jylos/pom.xml javafx:run
```

O:

```bash
mvn -f jylos/pom.xml clean compile exec:java -Dexec.mainClass="com.example.jylos.Launcher"
```

## Estructura del Proyecto

Raíz del repositorio (contiene el módulo Maven `jylos/` y `scripts/`):

```text
<repo-root>/
├── jylos/                              # módulo Maven (aplicación)
│   ├── pom.xml
│   ├── src/main/java/com/example/jylos/
│   │   ├── config/                     # LoggerConfig
│   │   ├── data/                       # modelos; DAOs (sqlite/, filesystem/)
│   │   ├── event/                      # EventBus + eventos de dominio
│   │   ├── exceptions/
│   │   ├── git/                        # GitService (repositorios en bóveda)
│   │   ├── graph/                      # GraphBuilder, GraphData, nodos/aristas
│   │   ├── insights/                   # análisis de salud y reportes de conocimiento
│   │   ├── plugin/                     # loader, manager, registros; mermaid/
│   │   ├── search/                     # parser y servicio de búsqueda avanzada
│   │   ├── service/                    # Note, Folder, Tag, Backlink, backup, …
│   │   ├── ui/
│   │   │   ├── controller/             # Main, Editor, Sidebar, Graph, Toolbar, …
│   │   │   ├── components/             # CommandPalette, QuickSwitcher, diálogos Git/insights, canvas
│   │   │   ├── preferences/            # estado persistido de preferencias UI
│   │   │   ├── theme/                  # aplicación de temas, catálogos y snippets
│   │   │   └── graph/                  # GraphCanvas (render del grafo)
│   │   ├── util/                       # WikiLinkResolver, MarkdownPreview, NoteExporter
│   │   └── workspace/                  # espacios de trabajo guardados
│   ├── src/main/resources/
│   │   ├── app.properties              # nombre, iconos, título de ventana
│   │   ├── icons/                      # app-icon.png + icon.{ico,icns,png}
│   │   └── com/example/jylos/
│   │       ├── i18n/                   # messages.properties, messages_en/es
│   │       ├── ui/css/                 # modern-theme.css, dark-theme.css
│   │       ├── ui/view/                # FXML (MainView, EditorView, GraphView, …)
│   │       └── ui/preview/             # KaTeX, highlight.js (offline en el JAR)
│   ├── src/test/java/com/example/jylos/
│   ├── plugins/                        # JAR de plugins en runtime (suele ignorarse en git)
│   ├── themes/                         # temas externos instalados
│   ├── snippets/                       # snippets CSS del usuario sobre el tema activo
│   ├── data/                           # BD o bóveda en runtime (gitignored)
│   ├── logs/
│   └── backups/
├── plugins-source/                     # fuentes → build-plugins → jylos/plugins/
├── themes/                             # fuentes → build-themes → jylos/themes/
├── resources/images/                   # banner y capturas del README
├── scripts/                            # build, launch, package, smoke tests
├── docs/                               # documentación técnica (docs/README.md)
├── AGENTS.md
├── changelog.md
├── README.md
└── README.es.md
```

## Configuración

### Almacenamiento

- **SQLite** (por defecto): `jylos/data/database.db`
- **Bóveda filesystem**: carpeta de notas `.md` con frontmatter YAML; cambio en **Herramientas → Cambiar almacenamiento**. Cambiar de una bóveda filesystem a otra recarga la sesión **sin reiniciar**; cambiar entre **SQLite** y **filesystem** sigue requiriendo reinicio
- Otros directorios runtime bajo `jylos/`: `logs/`, `backups/`, `plugins/`, `themes/`, `snippets/`

### Iconos de la aplicación

| Recurso | Ruta | Uso |
|---------|------|-----|
| Ventana + Acerca de | `jylos/src/main/resources/icons/app-icon.png` | `app.icon.window` en `app.properties` |
| Instalador Windows | `icons/icon.ico` | `app.icon.windows` |
| Instalador macOS | `icons/icon.icns` | `app.icon.macos` |
| Instalador Linux | `icons/icon.png` | `app.icon.linux` |

Los iconos de barra y menús son glifos **Feather** y **Bootstrap Icons** vía Ikonli (`fth-*` / `bi-*` en FXML), no ficheros en `icons/`.

### Temas

Paquetes en `themes/<id>/` (`theme.properties` + `theme.css`). En desarrollo: `./scripts/build-themes.sh` (copia a `jylos/themes/`). **App instalada:** Preferencias → Apariencia → *Abrir carpeta de temas*, copia ahí la carpeta del tema y pulsa *Recargar temas*; la carpeta es `~/Library/Application Support/Jylos/themes/<id>/` (macOS), `%APPDATA%\Jylos\themes\<id>\` (Windows) o `~/.local/share/jylos/themes/<id>/` (Linux); detalle en [themes/README.md](themes/README.md).

### Snippets CSS

Coloca ficheros `.css` en la carpeta `snippets/` para retocar la interfaz sobre el tema activo, sin crear un tema completo. Actívalos en **Preferencias → Snippets CSS**; cada snippet activo se superpone **después** del tema, así que sus reglas tienen prioridad. Usa **Abrir carpeta** en ese diálogo para llegar al directorio (`<appData>/snippets`). El nombre de un snippet debe ser un fichero `.css` simple. Hay ejemplos listos para usar y adaptables al tema (Atom One, Nord, Solarized — cada uno con variante clara y oscura) en [snippets-examples/](snippets-examples/). Los snippets pueden ramificar con la clase `theme-dark` / `theme-light` que Jylos pone en el root de la escena, y esas mismas capas de estilo se propagan también a diálogos tematizados y overlays de comandos como la paleta y el quick switcher.

### Plugins

- **Plugins principales** (los de Jylos): vienen con la instalación y se actualizan con ella; se encienden o apagan en **Herramientas → Gestionar plugins**.
- **Plugins de la comunidad**: van en tu carpeta de plugins; permítelos en el gestor de plugins (en una instalación nueva está activo el modo restringido) y allí se instalan, recargan o eliminan.
- Compilar los principales: `./scripts/build-plugins.sh` → `jylos/plugins/*.jar` (objetivo **Java 21**). Ver [docs/es/PLUGINS.md](docs/es/PLUGINS.md).

## Documentación

- [docs/es/README.md](docs/es/README.md) — índice
- [docs/es/BUILD.md](docs/es/BUILD.md)
- [docs/es/LAUNCH_APP.md](docs/es/LAUNCH_APP.md)
- [docs/es/ARCHITECTURE.md](docs/es/ARCHITECTURE.md)
- [docs/es/ARCHITECTURE_GUIDELINES.md](docs/es/ARCHITECTURE_GUIDELINES.md)
- [docs/es/I18N.md](docs/es/I18N.md)
- [docs/es/PLUGINS.md](docs/es/PLUGINS.md)
- [docs/es/PACKAGING.md](docs/es/PACKAGING.md)
- [docs/es/CICD.md](docs/es/CICD.md)
- [docs/es/TESTING.md](docs/es/TESTING.md)
- [docs/es/EVENT_BUS_CONTRACT.md](docs/es/EVENT_BUS_CONTRACT.md)
- [docs/es/GIT.md](docs/es/GIT.md)
- [docs/es/GRAPH.md](docs/es/GRAPH.md)
- [docs/es/SEARCH.md](docs/es/SEARCH.md)
- [docs/es/WORKSPACES.md](docs/es/WORKSPACES.md)
- [Sitio web](https://jylos.es/) — sitio web del proyecto y guías de usuario (fuente en `site/`)
- [AGENTS.md](AGENTS.md)
- [changelog.md](changelog.md)

## Resolución de Problemas

### Errores JavaFX Runtime

Usa `launch-jylos.*` (incluye module-path). Ejecuta `build_all` antes si falta el JAR.

### JAR no encontrado

```bash
./scripts/build_all.sh
```

### Java o Maven no encontrados

Asegura ambos en `PATH`:

```bash
java -version
mvn -version
```

### Warnings de parent-POM JavaFX

Warnings del tipo `Failed to build parent project for org.openjfx:javafx-*` son conocidos y no bloqueantes.

## Contribución

- Cambios pequeños e incrementales.
- Ejecutar tests antes de PR.
- Mantener compatibilidad SQLite/FileSystem y plugins.
- Actualizar documentación cuando cambie comportamiento.
- Al enviar una contribución, aceptas que queda licenciada bajo la [Licencia MIT](LICENSE) de este proyecto (los mismos términos que el resto del código), salvo acuerdo distinto por escrito.

### Convenio del changelog

- Mantén `## [Unreleased]` arriba sin fecha; úsalo solo para cambios todavía no asignados a una release.
- Al preparar una release, ejecuta `scripts/prepare-release.sh x.y.z` en lugar de editar a mano: mueve los puntos de `[Unreleased]` a `## [x.y.z] - YYYY-MM-DD` (por defecto con la fecha de hoy) y pone la misma versión en `jylos/pom.xml`. Haz commit, merge a `main` y después sube el tag `vx.y.z`; el workflow de release rechaza un tag que no coincida. Pasos completos: [docs/es/CICD.md](docs/es/CICD.md#release-normal).
- Una misma sección de release puede incluir trabajo hecho durante varios días. No crees secciones duplicadas para la misma versión.
- Escribe los puntos desde el punto de vista del usuario: fixes, cambios de comportamiento, compatibilidad, migraciones y documentación.
- Si un PR corrige un issue de GitHub, pon `Fixes #123` en la descripción del PR para que GitHub lo cierre al hacer merge.

## Licencia y marcas

[Licencia MIT](LICENSE) — Copyright © 2025–2026 **Eduardo Díaz Sánchez**.

Puedes usar, modificar y distribuir este software bajo los términos de la MIT; conserva el aviso de copyright y el texto de la licencia en copias o porciones sustanciales. Contacto: ed.dzsn@protonmail.com

Jylos incluye librerías, fuentes e imágenes de emojis de terceros con sus propias licencias (MIT, BSD, Apache-2.0, LGPL-2.1, CC-BY 4.0, SIL OFL 1.1 y otras): ver [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).

El nombre Jylos, el logo, los iconos y el branding no están cubiertos por la Licencia MIT — ver [TRADEMARKS.es.md](TRADEMARKS.es.md).
