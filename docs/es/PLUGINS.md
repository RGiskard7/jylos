# Plugins

English: [../PLUGINS.md](../PLUGINS.md)

Los plugins son JARs que se cargan al arrancar; el core no importa clases concretas de plugins.
Hay dos tipos:

- **Plugins principales:** los de Jylos (`plugins-source/`, más Mermaid compilado en la app;
  la lista está en `CorePlugins`). Vienen con la instalación, junto a la app (jpackage
  `--app-content`: `Jylos.app/Contents/plugins/` en macOS, `/opt/jylos/lib/plugins/` en Linux,
  `<instalación>\plugins\` en Windows), y se actualizan con ella. Se encienden o apagan; no se
  quitan. En una instalación nueva MCP Server (abre un puerto local), Publish y Auto Backup
  (escriben ficheros fuera de la bóveda) empiezan apagados; el resto, encendidos.
- **Plugins de la comunidad:** los instala el usuario en su carpeta de plugins
  (`<appData>/plugins`, `PluginLoader.getPluginsDirectoryFile()`). Una copia de un plugin
  principal en esa carpeta no se usa: gana el de la instalación.

Si cada plugin está encendido se guarda como `plugin.enabled.<id>` en las preferencias del
gestor de plugins (`PluginStates`); las versiones anteriores solo guardaban
`plugin.disabled.<id>`, que se sigue leyendo. Al actualizar se conserva el estado de cada uno.

### Modo restringido

Los plugins de la comunidad son código de otras personas con acceso completo al equipo, así
que no se carga ninguno hasta que el usuario los permite en el gestor de plugins, que pide
confirmación. Una instalación nueva empieza en modo restringido; una actualización en la que
el usuario ya tenía plugins propios, no.

### La ficha del plugin (`MANIFEST.MF`)

Además de `Plugin-Class`, el manifiesto de un JAR de plugin indica:

| Atributo | Significado |
|----------|-------------|
| `Plugin-Id` | El id del plugin, el mismo que `getId()` |
| `Plugin-Min-Jylos` | La versión mínima de Jylos con la que funciona, p. ej. `2.6.0` |

Un plugin de la comunidad cuyo `Plugin-Min-Jylos` sea posterior al Jylos instalado no se
carga, y el gestor dice qué versión necesita. Sin ese atributo se carga y queda una nota en el
log. `scripts/build-plugins.sh` escribe los dos en los plugins principales.

## Instalación

En **Herramientas → Gestionar plugins**, con los plugins de la comunidad permitidos:
**Instalar plugin...** copia un `.jar` a la carpeta de plugins del usuario y lo carga. O
**Abrir carpeta de plugins**, copia ahí el JAR y pulsa **Recargar plugins**; no hace falta
reiniciar.

## Eliminación

**Eliminar** en la tarjeta de un plugin de la comunidad lo apaga, retira sus aportaciones de
UI, cierra su classloader, borra el JAR y olvida su estado. Los principales se apagan; no se
quitan.

## Plugins que Jylos ya no tiene

`RetiredPlugins` los enumera (el asistente de IA, `ai-assistant`). No se cargan nunca; al
arrancar se borran sus ajustes y las copias que versiones anteriores dejaron en la carpeta de
plugins del usuario (marcadas con `.bundled-plugins-copied`). Esas versiones copiaban ahí todos
los plugins principales en el primer arranque; Jylos ya no lo hace, y borra también esas copias.

## Build

```bash
./scripts/build-plugins.sh
```

```powershell
.\scripts\build-plugins.ps1
```

Compila `plugins-source/` con `javac --release 21` y escribe JARs en `jylos/plugins/`.

### Plugins de un fichero y multi-fichero

Por defecto **un fichero fuente es un plugin**, compilado a su propio JAR.

Un plugin demasiado grande para un solo fichero se declara como **bundle**: coloca un
descriptor `plugin.properties` en su directorio y todos los `.java` bajo él se compilan
juntos en un único JAR.

```properties
plugin.class=com.example.jylos.plugin.builtin.dataview.DataviewPlugin
plugin.jar=DataviewPlugin
```

`plugin.class` es obligatorio: con varias clases que implementan `Plugin` en un bundle, la
autodetección elegiría una arbitraria. `plugin.jar` es opcional y por defecto usa el nombre
del directorio.

### Dependencias de terceros

Un bundle puede necesitar librerías que el core no proporciona. Se declaran en un
`pom.xml` propio dentro del bundle — un POM Maven real, resuelto con
`mvn -f pom.xml dependency:build-classpath` (descargas con checksum verificado a la caché
local `~/.m2` de siempre), el mismo mecanismo de resolución de dependencias que ya usa el
resto del proyecto. No forma parte del reactor principal — `jylos/pom.xml` nunca lo
referencia — así que estas dependencias nunca acaban en el uber-jar de la app; solo
existen para compilar este bundle:

```
plugins-source/com/example/jylos/plugin/builtin/mcp/
├── plugin.properties
├── pom.xml
├── McpServerPlugin.java
└── ...
```

Solo hace falta listar los artefactos que el bundle importa directamente; Maven resuelve
el resto del árbol de dependencias de forma transitiva, igual que hace con el propio
`jylos/pom.xml`. Nada se vendoriza en el repositorio — cada JAR se descarga de Maven
Central (o de lo que apunte tu `~/.m2/settings.xml`) en el momento de compilar.

Los JAR resueltos se añaden al classpath de compilación del bundle y **se empaquetan
dentro del propio JAR del plugin**. Es deliberado: un plugin se instala y se elimina como
un único fichero — el selector del gestor acepta un solo `*.jar` y
`PluginLoader.deletePluginJar` borra un solo fichero — así que dependencias que solo
existieran en el classpath local de Maven nunca podrían viajar con un plugin instalado.
Empaquetarlo mantiene el plugin como artefacto autocontenido e instalable, y no exige
ningún cambio en cómo `PluginLoader` construye su classloader.

El build resuelve las partes del mezclado que si no fallarían en silencio:

- Se descartan los **ficheros de firma** (`*.SF`, `*.DSA`, `*.RSA`, `*.EC`). Los digests de
  una dependencia firmada dejan de cuadrar en cuanto sus clases viven en otro archivo, y la
  JVM rechazaría el JAR entero con `Invalid signature file digest` al cargarlo.
- Las entradas **`META-INF/services/*`** se concatenan en vez de sobrescribirse, para que
  `ServiceLoader` siga encontrando todos los proveedores cuando dos dependencias registran
  el mismo servicio.
- Se descarta el **`module-info.class`** de las dependencias: no significa nada en el
  classpath y dos dependencias colisionarían en él.
- Los **ficheros de licencia y de avisos** (`LICENSE*`, `NOTICE*`, `*-LICENSE`, `COPYING*`,
  `about.html`) van a `META-INF/third-party/<dependencia>/`, una carpeta por JAR. Comparten
  nombre, así que mezclados en la raíz solo quedaría el último, y se perderían las licencias
  de los demás, que tienen que viajar con su código.

Un plugin del núcleo que empaqueta dependencias las lista también, con sus versiones y
licencias, en [`THIRD-PARTY-NOTICES.md`](../../THIRD-PARTY-NOTICES.md), y añade a `licenses/` el
texto de cualquier licencia nueva.

Dos advertencias a tener presentes:

- **Ganan las clases de la aplicación.** El classloader de un plugin tiene el de la
  aplicación como padre y Java delega primero en el padre, así que incluir una *versión
  distinta* de algo que el core ya trae (Gson, SnakeYAML, …) no lo sustituye: se carga la
  del core. Incluye librerías que el core no tenga ya.
- **No se comparten entre plugins.** Dos plugins que incluyan la misma librería llevan cada
  uno su copia, en su propio classloader. Es el precio de que la instalación sea
  autocontenida.

## Pruebas de plugins

```bash
./scripts/test-plugins.sh
```

Las fuentes de plugins se compilan contra la aplicación como cualquier plugin de terceros,
así que `mvn test` no las ve. Este script primero construye los JAR de plugins
(`build-plugins.sh`), luego compila `plugins-source/` junto a `plugins-test/` y ejecuta el
`main()` de cada clase `*Test`, fallando si alguna devuelve código distinto de cero.

Un bundle que declara sus propias dependencias de terceros (vía `pom.xml`) se excluye de esa compilación plana
y se prueba solo a través de su JAR ya construido, cargado con su propio `URLClassLoader`
— el mismo aislamiento que `PluginLoader` le da en tiempo de ejecución. Compilar las
fuentes de ese bundle en plano junto a la prueba pondría sus librerías empaquetadas en el
mismo classpath que todo lo demás, lo cual puede ocultar bugs de carga de clases que una
instalación real sí sufriría (ver [MCP.md](MCP.md#pruebas) para uno concreto que esto
detectó).

## Autoría

- Extender `AbstractPlugin`.
- Usar ids estables desde `PluginIds` para comandos.
- Recompilar tras cambios.

### Dónde vive un plugin de primera parte

`plugins-source/com/example/jylos/plugin/builtin/` contiene todo plugin de primera parte
que se distribuye como JAR externo — un plugin, un subárbol, sea de un fichero
(`WordCountPlugin.java`) o multi-fichero (`dataview/`). El tamaño no es el criterio: todo
lo de aquí pasa por el mismo camino `PluginLoader`/`URLClassLoader` que un plugin de
terceros, y depende de que `scripts/build-plugins.sh` haya generado su JAR.

**Mermaid es la única excepción deliberada.** Vive en
`jylos/src/main/java/com/example/jylos/plugin/mermaid/`, compilado directamente en el core
(`PluginLifecycle.registerCoreAndExternalPlugins` lo instancia directamente — sin JAR, sin
classloader). Su renderizador no necesita un paso de build aparte y los diagramas se esperan
en cualquier instalación, así que está compilado dentro, no construido desde
`plugins-source/`. (El empaquetado ahora falla si los demás plugins principales no compilan,
así que ningún instalador sale sin ellos.) No muevas aquí otros plugins de primera parte por el mismo razonamiento
sin sopesar el trade-off: saca al plugin del mecanismo de JAR (sin activar/desactivar por
fichero independiente, sin `isPluginRemovable`) a cambio de disponibilidad incondicional.

## Extension points

| API | Uso |
|-----|-----|
| `registerCommand(...)` | Paleta de comandos |
| `registerMenuItem(...)` / `addMenuSeparator(...)` | Menú dinámico de plugins |
| `registerSidePanel(panelId, title, content, icon)` | Una vista del panel derecho: una pestaña con `icon` (un literal Feather como `fth-calendar`, un emoji o nada para uno genérico) y `title` en su tooltip, que muestra `content` con su propio scroll; la vista elegida la última vez se vuelve a elegir cuando el plugin vuelve. `setPluginPanelsVisible(false)` quita de la fila las pestañas de todos los plugins (y `true` las devuelve) |
| `registerPreviewEnhancer(...)` | CSS/JS en preview Markdown, más post-procesado de HTML por nota (abajo) |
| `registerToolbarButton(...)` | Botón de toolbar |
| `registerStatusBarItem(itemId, contenido)` | Nodo en la barra de estado: se guarda el nodo para actualizarlo (p. ej. un `Label` con `setText`); el mismo `itemId` lo sustituye; se quita solo al desactivar el plugin (`removeStatusBarItem(itemId)` / `removeStatusBarItems()` para quitarlo antes) |
| `registerEditorHook(EditorHook)` | Hooks del editor |
| `registerEditorBlockRenderer(language, renderer)` | Renderiza un bloque cercado dentro del Live Preview del editor |
| `registerEditorInlineRenderer(prefix, renderer)` | Renderiza el código en línea que empieza por `prefix` (como `` `= expresión` ``) dentro del Live Preview del editor |
| `renderMarkdown(markdown, source, darkTheme)` | El HTML que dibuja la vista de lectura para un trozo de Markdown escrito en `source` (más abajo) |
| `getNoteService().properties(nota)` | Todas las propiedades de una nota, por clave y en el orden en que se escriben: las que Jylos guarda en sus propios campos (etiquetas, estado…) y las demás. No lee ningún archivo y da lo mismo con cualquier almacenamiento |
| `registerFileView(extension, renderer)` / `refreshFileViews()` / `unregisterFileViews()` | Dibuja un tipo de archivo de la bóveda que no es una nota (hoy, `.base`) en su pestaña y donde una nota lo incrusta (más abajo) |
| `registerNewTabAction(actionId, etiqueta, iconLiteral, acción)` / `unregisterNewTabActions()` | Una ficha en la pestaña vacía (una pestaña nueva, o sin nota abierta), después de las de la app: como *Nueva base* de Bases. Icono Feather como `fth-database`, o ninguno; el mismo `actionId` la sustituye; se quita sola al desactivar el plugin. Las fichas van en filas parejas (cinco: cinco en fila, tres y dos, dos por fila o una) |
| `registerMcpTool(nombre, descripción, inputSchema, pistas, handler)` / `unregisterMcpTools()` | Una herramienta que los agentes llaman por el servidor MCP, junto a las suyas (más abajo, y [MCP.md](MCP.md)) |
| `registerMcpResource(uri, nombre, descripción, mimeType, contenido)` / `unregisterMcpResources()` | Un recurso que los agentes leen por el servidor MCP, como la guía de un formato (`jylos://guides/bases`): la dirección empieza por `jylos://`; el texto se pide cada vez que se lee, en el hilo del servidor; la misma dirección lo sustituye, una que ya tiene otro plugin se rechaza (`false`); se quita solo al desactivar el plugin |
| `getOpenNote()` / `insertText(text)` | La nota abierta en el editor, y escribir en su cursor (`false` si no hay ninguna abierta para editar) |
| `registerActionHandler(action, handler)` / `actionLink(action, parameters)` | Hace que un elemento de lo que dibuja el plugin se pueda pulsar, como una casilla o un botón, en la vista de lectura y en el Live Preview (más abajo) |
| `requestOpenNote(note)` | Pedir al shell abrir nota |
| `requestRefreshNotes()` | Pedir refresh fan-out |
| `publish(new NoteEvents.ExternalNoteChangesEvent(created, changed, deleted, foldersChanged, renamed))` | Decir a la app qué notas creó, cambió, movió (id antiguo a id nuevo) o borró tu plugin con los servicios. Esas escrituras pasan por el almacenamiento de la propia app, así que el vigilante de la carpeta las toma por suyas y nada en la ventana las sigue hasta refrescar: este evento hace que el explorador, las listas, las etiquetas, el grafo y la nota abierta en el editor las sigan, como un cambio hecho fuera de la app (se recarga, se sigue a su nuevo nombre o, con cambios sin guardar, se conserva con un aviso). Varios seguidos se muestran una vez, cuando paran. Publícalo cuando la escritura haya terminado, y solo si salió bien. El plugin servidor MCP lo hace en cada herramienta que escribe |
| `subscribe(...)` / `publish(...)` | Eventos tipados; las suscripciones se cancelan solas al deshabilitar |
| `showInfo(title, header, content)` / `showError(title, message)` | Un `Alert` de información/error, con tema aplicado, de solo lectura — el contenido se muestra como texto plano, no seleccionable |
| `showCopyableInfo(title, header, content)` | Igual que `showInfo`, pero el contenido es un área de texto real, seleccionable/copiable (más un botón "Copy") — úsalo en vez de `showInfo` para cualquier cosa pensada para pegarse en otro sitio (un fragmento de plantilla, una URL) |
| `applyTheme(DialogPane \| Dialog<?> \| Scene)` | Aplica el tema actual de la app a un diálogo o ventana que construyes **tú**. Un plugin que necesite más de lo que ofrecen `showInfo`/`showCopyableInfo`/`showError` (un formulario propio, su propio subtipo de `Alert`, un `Stage` sin bordes) sigue necesitando esto — es lo que esos tres helpers llaman internamente, y la única forma soportada de dar tema a UI propia de un plugin. Alcanzar `com.example.jylos.ui.UiDialogs` directamente en su lugar se rechaza al cargar (ver [Límite del classloader](#límite-del-classloader) más abajo) — es una clase interna, no forma parte de este API, y todo plugin integrado que hacía justo eso ya está migrado a `applyTheme` |
| `showThemed(Dialog<T>)` | `applyTheme(dialog)` seguido de `dialog.showAndWait()`, para el caso común donde no hace falta nada más entre medias |
| `runWithProgress(title, header, Task<T>, onSuccess, onFailure)` | Ejecuta un `Task` en segundo plano detrás de un diálogo de progreso con tema aplicado — la ceremonia que necesita un plugin haciendo E/S real (exportar una bóveda, una copia de seguridad): construir el diálogo, enlazar la barra de progreso, arrancar un hilo daemon, cerrar el diálogo y entregar el resultado a `onSuccess`/`onFailure` (cada uno ya diferido más allá del conocido bug de JavaFX de diálogo modal en blanco). Ver `PublishPlugin` para un ejemplo real |
| `getPluginPreferences()` | El nodo `java.util.prefs.Preferences` propio de este plugin, namespaced por su id — para ajustes que deben sobrevivir a un reinicio (una clave de API, "última carpeta usada"). Úsalo en vez de `Preferences.userNodeForPackage(TuPropiaClase.class)`: el nodo que devuelve está bajo el subárbol de preferencias del propio host, con garantía de no colisionar con el de otro plugin (ni, peor, con las claves de activado/desactivado que usa el propio host) |

## Preview enhancers

`PreviewEnhancer` tiene tres métodos por defecto:

- `getHeadInjections()` / `getBodyInjections()` — recursos estáticos (CSS, JS) añadidos a
  todo documento de vista previa.
- `transformHtml(PreviewContext context, String html)` — post-procesa el **cuerpo
  renderizado de la nota** y, a diferencia de los anteriores, sabe *qué* nota se está
  renderizando (`context.note()`, `context.darkTheme()`). Es lo que permite a un plugin
  sustituir contenido por nota, por ejemplo convertir un bloque <code>```dataview</code>
  en una tabla generada.

Reglas: los transforms se encadenan en orden de registro (cada uno ve la salida del
anterior), se ejecutan en el hilo de render de la vista previa (no en el de JavaFX), y uno
que lance excepción o devuelva `null` deja el HTML intacto en vez de vaciar la nota. Se
ejecutan *antes* de decidir si se inyectan los recursos de resaltado de sintaxis, de modo
que un plugin que elimina el único bloque de código de la nota no deja highlight.js
cargado. Ejemplo: `DataviewPlugin` (ver [DATAVIEW.md](DATAVIEW.md)).

La vista previa se ejecuta con una Content-Security-Policy basada en nonce. Cada etiqueta
`<script>` de `getHeadInjections()` / `getBodyInjections()` recibe automáticamente el nonce
de la página, así que los scripts inyectados siguen funcionando; lo que **no** se ejecuta
es el script sin nonce: los manejadores de eventos inline (`onclick="…"`, `onload="…"`) y
cualquier `<script>` que produzca `transformHtml`, cuya salida se trata como contenido de la
nota. Añade el comportamiento con `addEventListener` desde un script inyectado. La página
tampoco puede abrir conexiones de red (`connect-src 'none'`), frames ni formularios.

## Renderizadores de bloque del editor

`registerEditorBlockRenderer(String language, EditorBlockRenderer renderer)` muestra un
bloque cercado <code>```language</code> como HTML generado **dentro del editor**, volviendo a
su código fuente mientras el cursor está dentro. Junto con un `PreviewEnhancer`, un plugin
puede hacer que el mismo bloque se renderice igual en modo lectura y mientras se edita.

Los resultados se **empujan, no se piden**: la aplicación extrae los bloques reclamados,
llama al renderizador en un hilo de fondo y entrega el marcado terminado al editor como una
tabla de consulta. El JavaScript de un `WebView` se ejecuta en el hilo de JavaFX, así que
dejar que el editor llamara de vuelta a Java mientras construye decoraciones pondría el
trabajo del plugin — y su E/S — en el hilo de la interfaz durante el scroll. Los renders se
agrupan al escribir y se recalculan cuando cambia la nota o cualquier otra, ya que un bloque
puede resumir toda la bóveda.

El HTML devuelto se inserta tal cual, así que el renderizador debe escapar todo lo que venga
del contenido de las notas. Devolver `null` deja el bloque mostrando su código fuente. Los
renderizadores se eliminan automáticamente al deshabilitar el plugin.

Un renderizador cuyo marcado dependa del tema sobrescribe `render(note, source, darkTheme)`;
el `render` de dos argumentos es el que implementan los demás.

`registerEditorInlineRenderer(String prefix, EditorInlineRenderer renderer)` hace lo mismo con
el código en línea: `` `= this.file.name` `` (prefijo `=`) muestra el HTML devuelto mientras el
cursor está en otro sitio de la línea, y su código mientras el cursor está dentro. El
renderizador recibe el código entre las comillas invertidas, recortado y con su prefijo; se
elimina junto con los renderizadores de bloques del plugin.

### Acciones en lo que dibuja el plugin

`registerActionHandler(String action, PluginActionHandler handler)` registra lo que se ejecuta
cuando quien lee pulsa un elemento de lo que dibuja el plugin marcado con
`data-jylos-action="<enlace>"`. El enlace lo da `actionLink(action, Map.of("clave", "valor"))`
(`jylos://plugin/<id del plugin>/<acción>?…`, escapado como atributo HTML). Funciona en la
vista de lectura y en el Live Preview del editor, donde ese clic no mete el cursor en el
bloque.

El manejador se ejecuta en el hilo de JavaFX con los parámetros del enlace, y se elimina
junto con los renderizadores de bloques del plugin. El clic conserva su efecto propio, así
que una casilla se sigue marcando. Así funcionan las casillas de las tareas de Dataview.

Un bloque cuyos controles funcionan solos, sin manejador (botones de radio y etiquetas que
cambian lo que se ve, como el calendario de Dataview, hecho solo con HTML y CSS), marca su
elemento exterior con `data-jylos-interactive`. En el Live Preview, un clic en una etiqueta,
un campo o un botón de dentro se le deja a él, y el cursor no entra en el bloque.

Para cambiar una nota desde un manejador, guárdala con `getNoteService()` y publica después
`NoteEvents.ExternalNoteChangesEvent`, como cualquier cambio hecho fuera del editor. Así, una
nota abierta con cambios sin guardar se conserva con un aviso en vez de pisarse. Para saber
qué notas cambió otro plugin o un cliente, lee del evento `getCreated()`, `getChanged()`,
`getDeleted()` y `getRenamed()`.

### Dibujar Markdown (`renderMarkdown`)

`renderMarkdown(String markdown, Note source, boolean darkTheme)` devuelve el HTML del cuerpo
que la vista de lectura dibuja para `markdown` escrito en la nota `source`:
- el formato y las `#etiquetas`;
- los enlaces a las notas de la bóveda, resueltos desde `source`;
- las notas incrustadas y las imágenes encontradas desde ella, en línea, para que el HTML
  funcione en cualquier sitio (la vista de lectura y el Live Preview del editor).

Sirve para el Markdown que va dentro de lo que dibuja un plugin, como la celda de una tabla o
una tarjeta, para que se vea como la página que lo rodea. Dataview lo usa para dibujar las
incrustaciones y las imágenes de sus resultados.

Lo que otros plugins añaden a la vista de lectura (bloques de consulta, diagramas) no se
aplica al resultado, así que un resultado nunca puede contenerse a sí mismo. Las notas
incrustadas llegan a unos pocos niveles, y una incrustación que vuelve a una nota ya mostrada
se convierte en un aviso corto.

El HTML que lleve el Markdown pasa tal cual, como en la vista de lectura, cuya
Content-Security-Policy impide que se ejecuten scripts. Escapa `<` en el texto que deba
seguir siendo texto antes de pasarlo. `darkTheme` decide el color de los emojis.

### Vistas de archivo (`registerFileView`)

`registerFileView(String extension, FileViewRenderer renderer)` hace que el plugin dibuje los
archivos de la bóveda con esa extensión. Solo vale para los tipos de archivo que la bóveda lista;
hoy, además de notas, imágenes, PDF y lienzos, las bases (`base`). El renderer recibe un
`FileViewRequest`:

| Campo | Qué es |
| --- | --- |
| `file()` | El archivo como lo nombra el enlace; en su pestaña, su ruta desde la raíz |
| `content()` | Su texto, tal como está guardado |
| `subpath()` | Lo que va tras `#` en la incrustación (`![[Libros.base#Vista]]`), o `null` |
| `source()` | La nota que lo muestra: la que lo incrusta, o el propio archivo en su pestaña |
| `darkTheme()` | Si la página es oscura |

Devuelve el HTML que se muestra, o `null` para un aviso de que no se pudo dibujar. Se usa:
- en la pestaña del archivo, sobre su texto; un botón de la cabecera cambia entre la vista y el
  texto, que se edita y se guarda como una nota;
- donde una nota lo incrusta, en la vista de lectura, en el Live Preview y en lo que dibuja
  `renderMarkdown`.

Se llama fuera del hilo de JavaFX, cada vez que se vuelve a dibujar. El HTML va tal cual, sin
estilos del plugin alrededor: incluye su `<style>` y escapa lo que venga de la bóveda. No se
ejecutan scripts; los controles sin script (radio y CSS) funcionan, y `actionLink` llega al
plugin. Si lanza una excepción, sale un aviso con el mensaje y el resto de la página sigue. Un
archivo dibujado dentro de otro se corta a los dos niveles.

`refreshFileViews()` vuelve a dibujar los archivos abiertos en su pestaña cuando cambia algo del
plugin que no es la bóveda (la vista elegida, por ejemplo); los cambios de la bóveda ya los
redibujan. Las vistas se quitan al desactivar el plugin.

### Herramientas MCP (`registerMcpTool`)

`registerMcpTool(String nombre, String descripción, Map<String, Object> inputSchema,
McpToolHints pistas, McpToolHandler handler)` ofrece a los agentes una herramienta que el plugin
del servidor MCP, cuando está activo, lista y atiende junto a las suyas; así se atienden
`query_base` y `create_base` de Bases. Los plugins no ven el código de los demás: el registro
está en la app.

- **Nombre:** minúsculas, cifras y `_`, empieza por letra, máximo 64. El mismo nombre sustituye
  la herramienta; uno que ya tiene otro plugin se rechaza (`false`), y el de una herramienta del
  propio servidor no se atiende.
- **Argumentos:** `inputSchema` es un objeto JSON Schema (`{"type": "object", "properties": …}`);
  el handler los recibe como `Map` (números como `Number`, listas como `List`, objetos como
  `Map`).
- **Pistas:** `McpToolHints.READS` para una herramienta que solo lee, `McpToolHints.writes(destructive,
  idempotent)` para una que escribe: `destructive` cuando quita o sobrescribe lo que había,
  `idempotent` cuando repetirla con los mismos argumentos no cambia nada más. Se le dicen al
  cliente antes de llamarla (un cliente puede preguntar al usuario antes de una destructiva). Sin
  pistas se toma como una herramienta que puede quitar contenido.
- **Resultado:** un `McpToolResult`: `of(texto)`, `of(texto, datos)` (lo mismo como un objeto que
  el agente lee campo a campo) o `error(mensaje)`. Una excepción del handler le llega al agente
  como error con su mensaje.

Lo que las herramientas del propio servidor hacen por sí mismas, la de un plugin tiene que
hacerlo:

- **Notas privadas:** nunca devolver, buscar ni cambiar una (`Note.isPrivate()`), aunque esté
  desbloqueada en la app.
- **La bóveda:** nunca leer ni escribir fuera de ella. Una ruta que da un agente puede ser
  absoluta o salir con `..`: hay que rechazarla antes de usarla.
- **Avisar a la app de lo que cambió:** publicar un `NoteEvents.ExternalNoteChangesEvent` con lo
  creado, cambiado o borrado, cuando ha terminado y solo si ha pasado; la app actualiza el
  explorador, las listas y la nota abierta como con un cambio hecho fuera de ella, y muestra una
  tanda de ellos una sola vez (`VaultWatchSupport` los agrupa, los publique quien los publique).
- **Hilos:** el handler se ejecuta en el hilo del servidor, no en el de JavaFX: no puede tocar
  la interfaz, y lo que comparte con el resto del plugin tiene que poder usarse desde dos hilos.
- **Al desactivar:** las herramientas se quitan al desactivar el plugin; `unregisterMcpTools()`
  las quita antes.

### Colores del tema

El editor y la vista de lectura dan los colores del tema como variables CSS, así que el HTML de
un plugin puede seguir al tema claro, oscuro o externo con una sola hoja de estilos:

| Variable | Color |
|----------|-------|
| `--jylos-accent` | Enlaces y lo que se puede pulsar |
| `--jylos-muted` | Texto secundario |
| `--jylos-border` | Bordes y separadores |
| `--jylos-panel` | Cabeceras y superficies elevadas (cabeceras de tabla, tarjetas) |

Pon un valor de reserva, como en `var(--jylos-border, #c6c9ce)`. Los colores de los temas
incluidos están en [BRAND.md](BRAND.md). Ejemplo: `DataviewRenderer.styles`.

## Hooks de editor

- `onBeforeTextInsert` transforma inserciones programáticas (diálogos de
  enlace/imagen, autocompletado `[[` y plantilla de tarea), no pulsaciones ni
  pegado; devolver `null` conserva el valor original.
- `onBeforeSave` transforma contenido antes de persistir.
- `onAfterSave` observa guardado correcto.

Deben ser rápidos, se ejecutan en JavaFX Application Thread y se eliminan al deshabilitar plugin.

## Ciclo de vida

1. Descubrir JARs en los directorios de plugins.
2. Cargar con un `URLClassLoader` dedicado por plugin, que además acota el
   límite descrito abajo, y luego comprobar `Plugin.getHostApiVersion()`
   contra lo que soporta este build — un plugin incompatible se rechaza con
   un mensaje que nombra el desajuste, no un fallo genérico.
3. Registrar metadata, comandos, menús, preview enhancers y paneles; inicializar los plugins activados.
4. Deshabilitar: retirar hooks de UI, comandos y suscripciones a eventos; cerrar classloaders al salir de la app.

### Límite del classloader

Cada plugin tiene su propio `PluginClassLoader` (un `URLClassLoader`), para
que los JAR de dependencias de un plugin no choquen con los de otro — pero, a
diferencia de un `URLClassLoader` normal, una petición de una clase
`com.example.jylos.*` fuera de
[`PluginApiSurface`](https://github.com/RGiskard7/jylos/blob/develop/jylos/src/main/java/com/example/jylos/plugin/PluginApiSurface.java)
nunca llega al classloader de la propia app (su padre), aunque ese padre
pudiera resolverla — falla de inmediato con un `ClassNotFoundException` que
nombra la clase exacta y apunta de vuelta a esta tabla, en vez de cargar y
romperse en algún release futuro en cuanto esa clase interna cambie de forma
o de sitio. `PluginApiSurface` es la única fuente de verdad de la lista
permitida: la misma que `PluginClassLoader` impone en tiempo de carga es la
que `PluginContractGuardTest` usa para escanear el código fuente de cada
plugin integrado en tiempo de build, así que las dos no pueden desincronizarse.

Esto es un **límite de contrato** impuesto por el compilador/cargador, no un
**sandbox** de seguridad — la distinción sigue importando, y sigue siendo
honesto trazarla: un plugin no está confinado a un conjunto restringido de
*operaciones* (E/S de fichero, red, reflexión sobre el propio JDK, …), solo a
un conjunto restringido de *clases internas de la app* que puede alcanzar por
nombre. Una vez cargado, un plugin sigue corriendo con los privilegios
completos del proceso de la JVM — nada de esto impide a un plugin decidido
alcanzar una clase no listada por una vía de reflexión más exótica que un
`Class.forName` simple. Lo que esto da es honesto, no absoluto: un plugin
normal (integrado o de terceros, escrito contra el API documentado) falla
rápido y con claridad en cuanto se sale de ese API, en vez de funcionar en
silencio hoy y romperse sin aviso en algún refactor interno futuro.

**Considerado y descartado: un checksum por JAR** (grabar un hash al
instalar, rechazar cargar un JAR cuyos bytes cambiaran después). Se retiró
tras construirlo y probarlo de verdad: la primera capacidad, literal, de este
sistema de plugins es *"añadir o quitar un plugin colocando o borrando un
fichero JAR"* — un desarrollador (o un usuario probando su propio build)
recompila y suelta un JAR actualizado con el mismo nombre habitualmente, y
eso es exactamente indistinguible, en bytes, de una manipulación. Un hash
grabado una vez no tiene forma de diferenciar ambos casos, y aquí no hay
firma ni modelo de confianza al que recurrir que sí pudiera (ver el límite
del classloader de arriba para la garantía de integridad que sí merece la
pena mantener en su lugar — acotar *qué puede alcanzar* un plugin, que no
choca con recompilarlo).

El desmontaje no depende de que el plugin colabore. `PluginManager` llama a su
`shutdown()` y después retira todas sus aportaciones —entradas de menú, paneles, preview
enhancers, hooks de editor, botones de toolbar, renderizadores de bloque, comandos y
suscripciones a eventos— aunque ese `shutdown()` haya lanzado. Cancelar tus propias
suscripciones en `shutdown()` sigue siendo buena práctica y no cuesta nada (`cancel()` es
idempotente), pero un plugin que falla a mitad del desmontaje ya no deja handlers vivos
detrás, cosa que además impedía que su classloader se recolectara nunca.

Un plugin roto no debe impedir arranque de la app. Los plugins desactivados desde el gestor quedan persistidos como desactivados y no se inicializan al siguiente arranque, evitando que registren botones, menús o paneles antes de aplicar su estado.
