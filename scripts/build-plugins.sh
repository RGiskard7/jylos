#!/bin/bash
# Build script for Jylos plugins (macOS/Linux)
# Compiles and packages plugins as JAR files in the plugins/ directory

set -e

# Colors for output
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
CYAN='\033[0;36m'
GRAY='\033[0;90m'
NC='\033[0m' # No Color

# Get script directory
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
PLUGINS_SOURCE="$PROJECT_ROOT/plugins-source"
JYLOS_DIR="$PROJECT_ROOT/jylos"
PLUGINS_OUTPUT="$JYLOS_DIR/plugins"
TARGET_DIR="$JYLOS_DIR/target/classes"

echo -e "${CYAN}Building Jylos Plugins...${NC}"
echo -e "${GRAY}Source: $PLUGINS_SOURCE${NC}"
echo -e "${GRAY}Output: $PLUGINS_OUTPUT${NC}"
echo ""

# Clean if requested
if [ "$1" = "--clean" ] || [ "$1" = "-c" ]; then
    echo -e "${YELLOW}Cleaning plugins directory...${NC}"
    if [ -d "$PLUGINS_OUTPUT" ]; then
        rm -f "$PLUGINS_OUTPUT"/*.jar
        echo -e "${GREEN}Cleaned plugins directory${NC}"
    fi
fi

# Ensure plugins directory exists
if [ ! -d "$PLUGINS_OUTPUT" ]; then
    mkdir -p "$PLUGINS_OUTPUT"
    echo -e "${GREEN}Created plugins directory: $PLUGINS_OUTPUT${NC}"
fi

# Check if plugins source exists
if [ ! -d "$PLUGINS_SOURCE" ]; then
    echo -e "${RED}ERROR: plugins-source directory not found!${NC}"
    echo -e "${RED}Expected location: $PLUGINS_SOURCE${NC}"
    exit 1
fi

# Find Java
if [ -n "$JAVA_HOME" ]; then
    JAVAC="$JAVA_HOME/bin/javac"
    JAR="$JAVA_HOME/bin/jar"
else
    JAVAC="javac"
    JAR="jar"
fi

# Check Java
if ! command -v "$JAVAC" &> /dev/null; then
    echo -e "${RED}ERROR: Java compiler not found!${NC}"
    echo -e "${YELLOW}Please set JAVA_HOME or add Java to PATH${NC}"
    exit 1
fi

JAVA_VERSION=$("$JAVAC" -version 2>&1 | head -n 1)
echo -e "${GRAY}Using: $JAVA_VERSION${NC}"
echo ""

# Build core classes first
echo -e "${CYAN}Building core classes...${NC}"
cd "$JYLOS_DIR"
mvn compile -q
if [ $? -ne 0 ]; then
    echo -e "${RED}ERROR: Failed to compile core classes${NC}"
    exit 1
fi

# Get classpath using Maven
echo -e "${GRAY}Building classpath with Maven...${NC}"
cd "$JYLOS_DIR"

# Ask Maven to write the classpath to a file instead of parsing its console output:
# where Maven colours that output (GitHub's Linux runners, Docker) the "[INFO]
# Dependencies classpath:" line carries ANSI codes, the parse silently failed and
# every plugin then compiled without JavaFX.
MVN_CLASSPATH_FILE="$JYLOS_DIR/target/plugin-build-classpath.txt"
mkdir -p "$JYLOS_DIR/target"
MVN_CLASSPATH=""
if mvn -q dependency:build-classpath -DincludeScope=compile "-Dmdep.outputFile=$MVN_CLASSPATH_FILE" >/dev/null 2>&1; then
    MVN_CLASSPATH=$(tr -d '\r\n' < "$MVN_CLASSPATH_FILE")
fi

if [ -z "$MVN_CLASSPATH" ] || [ "$MVN_CLASSPATH" = "" ]; then
    echo -e "${YELLOW}WARNING: Could not get Maven classpath, using manual construction${NC}"
    CLASSPATH="$TARGET_DIR"
    
    # Detect platform for JavaFX
    OS_NAME=$(uname -s)
    ARCH=$(uname -m)
    
    case "$OS_NAME" in
        Darwin*)
            if [ "$ARCH" = "arm64" ]; then
                PLATFORM_SUFFIX="mac-aarch64"
            else
                PLATFORM_SUFFIX="mac"
            fi
            ;;
        Linux*)
            if [ "$ARCH" = "aarch64" ]; then
                PLATFORM_SUFFIX="linux-aarch64"
            else
                PLATFORM_SUFFIX="linux"
            fi
            ;;
        *)
            PLATFORM_SUFFIX=""
            ;;
    esac
    
    echo -e "${GRAY}Detected platform: $OS_NAME ($ARCH) -> JavaFX suffix: $PLATFORM_SUFFIX${NC}"
    
    # Add JavaFX modules from Maven repo
    M2_REPO="$HOME/.m2/repository"
    JAVAFX_VERSION=$(grep -m1 "<javafx.version>" "$JYLOS_DIR/pom.xml" | sed -E 's/.*<javafx.version>([^<]+)<.*/\1/')
    
    for module in javafx-base javafx-controls javafx-fxml javafx-graphics javafx-web javafx-media; do
        MODULE_PATH="$M2_REPO/org/openjfx/$module/$JAVAFX_VERSION"
        if [ -d "$MODULE_PATH" ]; then
            JAR_FILE=""
            
            # First try platform-specific JAR
            if [ -n "$PLATFORM_SUFFIX" ]; then
                JAR_FILE=$(find "$MODULE_PATH" -name "*${PLATFORM_SUFFIX}.jar" -not -name "*-sources.jar" -not -name "*-javadoc.jar" | head -n 1)
            fi
            
            # If not found, try generic JAR (without platform suffix)
            if [ -z "$JAR_FILE" ]; then
                JAR_FILE=$(find "$MODULE_PATH" -name "${module}-${JAVAFX_VERSION}.jar" -not -name "*-sources.jar" -not -name "*-javadoc.jar" | head -n 1)
            fi
            
            # If still not found, try any JAR (last resort)
            if [ -z "$JAR_FILE" ]; then
                JAR_FILE=$(find "$MODULE_PATH" -name "*.jar" -not -name "*-sources.jar" -not -name "*-javadoc.jar" | head -n 1)
            fi
            
            if [ -n "$JAR_FILE" ] && [ -f "$JAR_FILE" ]; then
                CLASSPATH="$CLASSPATH:$JAR_FILE"
                echo -e "${GRAY}  Added: $(basename "$JAR_FILE")${NC}"
            else
                echo -e "${YELLOW}  Warning: $module not found${NC}"
            fi
        else
            echo -e "${YELLOW}  Warning: $module directory not found at $MODULE_PATH${NC}"
        fi
    done
    
    # Add other dependencies
    for dep in "org/xerial/sqlite-jdbc" "org/commonmark/commonmark" "org/controlsfx/controlsfx" "org/yaml/snakeyaml"; do
        DEP_PATH="$M2_REPO/$dep"
        if [ -d "$DEP_PATH" ]; then
            JAR_FILE=$(find "$DEP_PATH" -name "*.jar" -not -name "*-sources.jar" -not -name "*-javadoc.jar" | head -n 1)
            if [ -n "$JAR_FILE" ] && [ -f "$JAR_FILE" ]; then
                CLASSPATH="$CLASSPATH:$JAR_FILE"
                echo -e "${GRAY}  Added: $(basename "$JAR_FILE")${NC}"
            fi
        fi
    done
else
    CLASSPATH="$TARGET_DIR:$MVN_CLASSPATH"
    echo -e "${GREEN}Classpath obtained from Maven${NC}"
fi

echo -e "${GRAY}Classpath configured${NC}"
echo ""

# Each JAR's card in its manifest: Plugin-Id, read from the plugin's source (a
# "String ID = ..." constant or "getId() { return ... }"), and Plugin-Min-Jylos, the
# version of Jylos these plugins are built with (jylos/pom.xml <revision>).
# The packaging scripts pass the installer's version as JYLOS_VERSION.
JYLOS_VERSION="${JYLOS_VERSION:-$(sed -n 's:.*<revision>\(.*\)</revision>.*:\1:p' "$JYLOS_DIR/pom.xml" | head -n 1 | tr -d ' \r')}"
plugin_id_of() {
    tr '\n' ' ' < "$1" \
        | grep -oE 'String (PLUGIN_)?ID *= *"[^"]+"|getId\(\) *\{ *return *"[^"]+"' \
        | head -n 1 | sed -E 's/.*"([^"]+)".*/\1/'
}
echo -e "${GRAY}Plugins built for Jylos ${JYLOS_VERSION}${NC}"

# Multi-file plugins: a directory holding a plugin.properties descriptor is one plugin
# built from every .java below it, instead of the default "one source file = one JAR".
# Needed by plugins too large for a single file (parser + evaluator + renderer), which
# would otherwise fail to compile because their siblings are not on the source path.
BUNDLE_DESCRIPTORS=$(find "$PLUGINS_SOURCE" -name "plugin.properties")
BUNDLE_DIRS=""
for descriptor in $BUNDLE_DESCRIPTORS; do
    BUNDLE_DIRS="$BUNDLE_DIRS $(dirname "$descriptor")"
done

# Single-file plugins are every remaining source outside a bundle directory.
PLUGIN_FILES=$(find "$PLUGINS_SOURCE" -name "*.java" -not -name "package-info.java")
for bundle_dir in $BUNDLE_DIRS; do
    PLUGIN_FILES=$(echo "$PLUGIN_FILES" | grep -v "^$bundle_dir/" || true)
done

if [ -z "$PLUGIN_FILES" ] && [ -z "$BUNDLE_DIRS" ]; then
    echo -e "${YELLOW}WARNING: No plugin source files found in $PLUGINS_SOURCE${NC}"
    exit 0
fi

PLUGIN_COUNT=$(echo "$PLUGIN_FILES" | grep -c . || true)
BUNDLE_COUNT=$(echo "$BUNDLE_DIRS" | wc -w | tr -d ' ')
echo -e "${CYAN}Found $PLUGIN_COUNT single-file plugin(s)${NC}"
echo ""

# Compile each plugin
COMPILED_PLUGINS=()

# --- Multi-file plugin bundles -------------------------------------------------
for bundle_dir in $BUNDLE_DIRS; do
    bundle_name=$(basename "$bundle_dir")
    echo -e "${CYAN}Building plugin bundle: $bundle_name...${NC}"

    # plugin.class is required: with several classes implementing Plugin in one
    # bundle, auto-detection would pick an arbitrary one.
    BUNDLE_CLASS=$(grep '^plugin.class=' "$bundle_dir/plugin.properties" | head -n 1 | cut -d'=' -f2- | tr -d '\r' | xargs)
    BUNDLE_JAR_NAME=$(grep '^plugin.jar=' "$bundle_dir/plugin.properties" | head -n 1 | cut -d'=' -f2- | tr -d '\r' | xargs)
    if [ -z "$BUNDLE_JAR_NAME" ]; then
        BUNDLE_JAR_NAME="$bundle_name"
    fi
    if [ -z "$BUNDLE_CLASS" ]; then
        echo -e "${RED}  ERROR: $bundle_dir/plugin.properties has no plugin.class entry${NC}"
        continue
    fi

    TEMP_DIR=$(mktemp -d -t jylos-bundle-XXXXXX)
    CLASSES_DIR="$TEMP_DIR/classes"
    mkdir -p "$CLASSES_DIR"
    BUNDLE_SOURCES=$(find "$bundle_dir" -name "*.java")

    # Third-party dependencies: a bundle may need packages the main app never uses
    # at runtime (e.g. mcp needs an embedded Jetty server + the MCP SDK), so they
    # cannot live in jylos/pom.xml without bloating the app's own uber-jar. A
    # bundle declares them instead in its own standalone pom.xml, resolved here
    # via real Maven dependency resolution (checksum-verified downloads into the
    # normal local ~/.m2 cache) — the same mechanism the rest of the project
    # already uses for every other dependency, not vendored JARs committed to git.
    # Every resolved JAR still gets unpacked and merged into the plugin JAR below:
    # a plugin is installed and removed as a single file — the manager's file
    # chooser and deletePluginJar() both assume exactly one JAR, so a JAR that
    # only exists on the local Maven classpath could never travel with it.
    LIB_JARS=""
    if [ -f "$bundle_dir/pom.xml" ]; then
        BUNDLE_CLASSPATH_FILE="$TEMP_DIR/bundle-classpath.txt"
        if ! mvn -q -f "$bundle_dir/pom.xml" dependency:build-classpath \
                -DincludeScope=compile "-Dmdep.outputFile=$BUNDLE_CLASSPATH_FILE"; then
            echo -e "${RED}  ERROR: Could not resolve dependencies from $bundle_dir/pom.xml${NC}"
            rm -rf "$TEMP_DIR"
            continue
        fi
        RESOLVED_CLASSPATH=$(cat "$BUNDLE_CLASSPATH_FILE" 2>/dev/null | tr -d '\r\n')
        LIB_JARS=$(echo "$RESOLVED_CLASSPATH" | tr ':' '\n' | grep -v '^$' || true)
    fi
    BUNDLE_CLASSPATH="$CLASSPATH"
    for lib in $LIB_JARS; do
        BUNDLE_CLASSPATH="$BUNDLE_CLASSPATH:$lib"
    done
    LIB_COUNT=$(echo "$LIB_JARS" | grep -c . || true)
    if [ "$LIB_COUNT" -gt 0 ]; then
        echo -e "${GRAY}  Bundling $LIB_COUNT dependency JAR(s) resolved from pom.xml${NC}"
    fi

    echo -e "${GRAY}  Compiling $(echo "$BUNDLE_SOURCES" | grep -c .) source file(s)...${NC}"
    if ! "$JAVAC" --release 21 -encoding UTF-8 -cp "$BUNDLE_CLASSPATH" -d "$CLASSES_DIR" $BUNDLE_SOURCES; then
        echo -e "${RED}  ERROR: Failed to compile bundle $bundle_name${NC}"
        rm -rf "$TEMP_DIR"
        continue
    fi

    # Merge each dependency's contents into the staging directory.
    LIB_FAILED=0
    for lib in $LIB_JARS; do
        UNPACK_DIR="$TEMP_DIR/unpack"
        rm -rf "$UNPACK_DIR"
        mkdir -p "$UNPACK_DIR"
        if ! (cd "$UNPACK_DIR" && "$JAR" xf "$lib"); then
            echo -e "${RED}  ERROR: Could not unpack $(basename "$lib")${NC}"
            LIB_FAILED=1
            break
        fi
        if [ -d "$UNPACK_DIR/META-INF" ]; then
            # A signed dependency keeps digests that no longer match once its classes
            # live in a different archive; leaving them in makes the JVM reject the whole
            # plugin JAR with "Invalid signature file digest" at load time.
            find "$UNPACK_DIR/META-INF" -maxdepth 1 -type f \
                \( -name '*.SF' -o -name '*.DSA' -o -name '*.RSA' -o -name '*.EC' \
                   -o -name 'INDEX.LIST' -o -name 'MANIFEST.MF' \) -delete
            # ServiceLoader registrations from different dependencies share file names,
            # so they are appended rather than overwritten — a plain copy would leave
            # only the last dependency's providers discoverable.
            if [ -d "$UNPACK_DIR/META-INF/services" ]; then
                mkdir -p "$CLASSES_DIR/META-INF/services"
                for service_file in "$UNPACK_DIR/META-INF/services"/*; do
                    [ -f "$service_file" ] || continue
                    cat "$service_file" >> "$CLASSES_DIR/META-INF/services/$(basename "$service_file")"
                    echo "" >> "$CLASSES_DIR/META-INF/services/$(basename "$service_file")"
                done
                rm -rf "$UNPACK_DIR/META-INF/services"
            fi
        fi
        # Each dependency's licence and notice files keep its own folder: they share
        # names (LICENSE, NOTICE...), so merged at the root only the last one would stay,
        # and the others' licences, which must travel with their code, would be lost.
        LIB_NOTICES="$CLASSES_DIR/META-INF/third-party/$(basename "$lib" .jar)"
        for candidate in "$UNPACK_DIR"/* "$UNPACK_DIR"/META-INF/*; do
            [ -f "$candidate" ] || continue
            case "$(basename "$candidate" | tr '[:upper:]' '[:lower:]')" in
                license*|notice*|*-license|*-license.*|*-notice|*-notice.*|copying*|about.html)
                    mkdir -p "$LIB_NOTICES"
                    mv "$candidate" "$LIB_NOTICES/"
                    ;;
            esac
        done
        # A dependency's module descriptor is meaningless on the classpath and would
        # collide with another dependency's.
        rm -f "$UNPACK_DIR/module-info.class"
        cp -R "$UNPACK_DIR/." "$CLASSES_DIR/"
        rm -rf "$UNPACK_DIR"
    done
    if [ "$LIB_FAILED" -eq 1 ]; then
        rm -rf "$TEMP_DIR"
        continue
    fi

    # Resource files (messages*.properties for plugin i18n, see PluginI18n) sitting
    # directly alongside the bundle's .java sources — javac only picks up .java, so
    # these need copying by hand into the same package path javac already gave the
    # compiled classes, or a plugin's own translations would compile clean locally
    # and then silently vanish (ResourceBundle returns null, every string falls
    # back to English) the moment it's actually loaded from the built JAR.
    BUNDLE_PACKAGE_DIR="${bundle_dir#"$PLUGINS_SOURCE"/}"
    BUNDLE_RESOURCES=$(find "$bundle_dir" -maxdepth 1 -name "*.properties" -not -name "plugin.properties")
    if [ -n "$BUNDLE_RESOURCES" ]; then
        mkdir -p "$CLASSES_DIR/$BUNDLE_PACKAGE_DIR"
        for resource in $BUNDLE_RESOURCES; do
            cp "$resource" "$CLASSES_DIR/$BUNDLE_PACKAGE_DIR/"
        done
        echo -e "${GRAY}  Bundled $(echo "$BUNDLE_RESOURCES" | grep -c .) resource file(s) (i18n messages)${NC}"
    fi

    echo -e "${GRAY}  Plugin class: $BUNDLE_CLASS${NC}"
    BUNDLE_ID=$(plugin_id_of "$PLUGINS_SOURCE/$(echo "$BUNDLE_CLASS" | tr '.' '/').java")
    MANIFEST_FILE="$TEMP_DIR/MANIFEST.MF"
    cat > "$MANIFEST_FILE" << EOF
Manifest-Version: 1.0
Plugin-Class: $BUNDLE_CLASS
Plugin-Id: $BUNDLE_ID
Plugin-Min-Jylos: $JYLOS_VERSION
Created-By: Jylos Plugin Builder

EOF

    JAR_PATH="$PLUGINS_OUTPUT/$BUNDLE_JAR_NAME.jar"
    # Packs the whole staging directory, not just com/: a dependency's packages
    # (org/, io/, …) must end up in the JAR too.
    if "$JAR" cfm "$JAR_PATH" "$MANIFEST_FILE" -C "$CLASSES_DIR" . 2>/dev/null && [ -f "$JAR_PATH" ]; then
        echo -e "${GREEN}  [OK] Created: $BUNDLE_JAR_NAME.jar${NC}"
        COMPILED_PLUGINS+=("$BUNDLE_JAR_NAME")
    else
        echo -e "${RED}  ERROR: Failed to create JAR for $bundle_name${NC}"
    fi
    rm -rf "$TEMP_DIR"
done


while IFS= read -r plugin_file; do
    # A here-string over an empty list still yields one empty line.
    if [ -z "$plugin_file" ]; then
        continue
    fi
    plugin_name=$(basename "$plugin_file" .java)

    # Skip package-info.java
    if [ "$plugin_name" = "package-info" ]; then
        continue
    fi
    
    echo -e "${CYAN}Building plugin: $plugin_name...${NC}"
    
    # Create temp directory for this plugin
    TEMP_DIR=$(mktemp -d -t jylos-plugin-XXXXXX)
    
    # Get package structure
    RELATIVE_PATH=$(echo "$plugin_file" | sed "s|$PLUGINS_SOURCE/||")
    PACKAGE_DIR=$(dirname "$RELATIVE_PATH")
    PLUGIN_PACKAGE_DIR="$TEMP_DIR/$PACKAGE_DIR"
    
    # Create package directory structure
    mkdir -p "$PLUGIN_PACKAGE_DIR"
    
    # Copy plugin source file
    cp "$plugin_file" "$PLUGIN_PACKAGE_DIR/"
    
    # Compile plugin
    echo -e "${GRAY}  Compiling...${NC}"
    "$JAVAC" --release 21 -encoding UTF-8 -cp "$CLASSPATH" -d "$TEMP_DIR" "$PLUGIN_PACKAGE_DIR/$plugin_name.java" 2>&1 | while IFS= read -r line; do
        if echo "$line" | grep -q "error:"; then
            echo -e "${RED}  ERROR: $line${NC}"
        elif echo "$line" | grep -q "warning:"; then
            echo -e "${YELLOW}  Warning: $line${NC}"
        fi
    done
    
    # Check if compilation succeeded
    CLASS_FILE=$(find "$TEMP_DIR" -name "$plugin_name.class" | head -n 1)
    if [ -z "$CLASS_FILE" ]; then
        echo -e "${RED}  ERROR: Failed to compile $plugin_name${NC}"
        rm -rf "$TEMP_DIR"
        continue
    fi
    
    # Get full class name
    RELATIVE_CLASS_PATH=$(echo "$CLASS_FILE" | sed "s|$TEMP_DIR/||")
    CLASS_NAME=$(echo "$RELATIVE_CLASS_PATH" | sed 's|/|.|g' | sed 's|\.class$||')
    
    echo -e "${GRAY}  Plugin class: $CLASS_NAME${NC}"
    
    # Create JAR
    JAR_NAME="$plugin_name.jar"
    JAR_PATH="$PLUGINS_OUTPUT/$JAR_NAME"
    
    echo -e "${GRAY}  Creating JAR: $JAR_NAME...${NC}"
    
    # Create manifest
    MANIFEST_FILE="$TEMP_DIR/MANIFEST.MF"
    cat > "$MANIFEST_FILE" << EOF
Manifest-Version: 1.0
Plugin-Class: $CLASS_NAME
Plugin-Id: $(plugin_id_of "$plugin_file")
Plugin-Min-Jylos: $JYLOS_VERSION
Created-By: Jylos Plugin Builder

EOF
    
    # Remove source files from temp dir
    find "$TEMP_DIR" -name "*.java" -delete

    # Resource files (messages*.properties for plugin i18n, see PluginI18n) — single-
    # file built-in plugins all share one source directory/package, so their
    # translations live in ONE shared messages*.properties there (see e.g. "Utilities"/
    # "Productivity" menu categories, already reused across several of these plugins)
    # rather than one per plugin; every single-file plugin's own JAR gets its own copy.
    PLUGIN_RESOURCES=$(find "$PLUGINS_SOURCE/$PACKAGE_DIR" -maxdepth 1 -name "*.properties")
    if [ -n "$PLUGIN_RESOURCES" ]; then
        for resource in $PLUGIN_RESOURCES; do
            cp "$resource" "$PLUGIN_PACKAGE_DIR/"
        done
    fi

    # Build JAR
    cd "$TEMP_DIR"
    "$JAR" cfm "$JAR_PATH" "$MANIFEST_FILE" com 2>/dev/null
    
    if [ $? -eq 0 ] && [ -f "$JAR_PATH" ]; then
        echo -e "${GREEN}  [OK] Created: $JAR_NAME${NC}"
        COMPILED_PLUGINS+=("$plugin_name")
    else
        echo -e "${RED}  ERROR: Failed to create JAR${NC}"
    fi
    
    # Cleanup
    cd "$PROJECT_ROOT"
    rm -rf "$TEMP_DIR"
done <<< "$PLUGIN_FILES"

echo ""
echo -e "${CYAN}========================================${NC}"
echo -e "${CYAN}Plugin Build Summary${NC}"
echo -e "${CYAN}========================================${NC}"
echo -e "${GREEN}Built: ${#COMPILED_PLUGINS[@]} plugin(s)${NC}"
for plugin in "${COMPILED_PLUGINS[@]}"; do
    echo -e "${GRAY}  - $plugin.jar${NC}"
done
echo ""
echo -e "${CYAN}Plugins location: $PLUGINS_OUTPUT${NC}"

# A plugin that fails to compile must fail the build: otherwise packages ship
# without it and nothing says so (the errors above scroll by unnoticed).
EXPECTED_COUNT=$((PLUGIN_COUNT + BUNDLE_COUNT))
if [ "${#COMPILED_PLUGINS[@]}" -lt "$EXPECTED_COUNT" ]; then
    echo -e "${RED}ERROR: built ${#COMPILED_PLUGINS[@]} of $EXPECTED_COUNT plugin(s); see the errors above.${NC}" >&2
    exit 1
fi
echo -e "${GREEN}Done!${NC}"