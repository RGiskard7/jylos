# Build script for Jylos plugins
# Compiles and packages plugins as JAR files in the plugins/ directory

param(
    [switch]$Clean
)

$ErrorActionPreference = "Stop"

$ProjectRoot = Split-Path -Parent $PSScriptRoot
$PluginsSource = Join-Path $ProjectRoot "plugins-source"
$JylosDir = Join-Path $ProjectRoot "jylos"
$PluginsOutput = Join-Path $JylosDir "plugins"
$JylosSrc = Join-Path (Join-Path (Join-Path $JylosDir "src") "main") "java"
$TargetDir = Join-Path (Join-Path $JylosDir "target") "classes"
$PluginInterfacePath = Join-Path (Join-Path (Join-Path (Join-Path $JylosSrc "com") "example") "jylos") "plugin"

Write-Host "Building Jylos Plugins..." -ForegroundColor Cyan
Write-Host "Source: $PluginsSource" -ForegroundColor Gray
Write-Host "Output: $PluginsOutput" -ForegroundColor Gray

# Clean if requested
if ($Clean) {
    Write-Host "Cleaning plugins directory..." -ForegroundColor Yellow
    if (Test-Path $PluginsOutput) {
        Remove-Item -Path "$PluginsOutput\*.jar" -Force
        Write-Host "Cleaned plugins directory" -ForegroundColor Green
    }
}

# Ensure plugins directory exists
if (-not (Test-Path $PluginsOutput)) {
    New-Item -ItemType Directory -Path $PluginsOutput -Force | Out-Null
    Write-Host "Created plugins directory: $PluginsOutput" -ForegroundColor Green
}

# Check if plugins source exists
if (-not (Test-Path $PluginsSource)) {
    Write-Host "ERROR: plugins-source directory not found!" -ForegroundColor Red
    Write-Host "Expected location: $PluginsSource" -ForegroundColor Red
    exit 1
}

# Get Java compiler
$JavaHome = $env:JAVA_HOME
if (-not $JavaHome) {
    # Try common locations
    # Java 21 only: the plugins are compiled against the core, which targets Java 21.
    $CommonJavaPaths = @("C:\Program Files\Java\jdk-21") + @(
        Get-ChildItem 'C:\Program Files\Eclipse Adoptium\jdk-21*' -Directory -ErrorAction SilentlyContinue |
            ForEach-Object { $_.FullName })
    foreach ($path in $CommonJavaPaths) {
        if (Test-Path (Join-Path $path "bin\java.exe")) {
            $JavaHome = $path
            break
        }
    }
}

if ($JavaHome) {
    $Javac = Join-Path (Join-Path $JavaHome "bin") "javac.exe"
    $Java = Join-Path (Join-Path $JavaHome "bin") "java.exe"
    $Jar = Join-Path (Join-Path $JavaHome "bin") "jar.exe"
} else {
    $Javac = "javac"
    $Java = "java"
    $Jar = "jar"
}

# Check Java
if (Test-Path $Java) {
    $oldErrorAction = $ErrorActionPreference
    $ErrorActionPreference = "SilentlyContinue"
    $javaOutput = & $Java -version 2>&1
    $ErrorActionPreference = $oldErrorAction
    if ($javaOutput) {
        $javaVersion = ($javaOutput | Select-Object -First 1).ToString()
        Write-Host "Using: $javaVersion" -ForegroundColor Gray
    } else {
        Write-Host "WARNING: Could not get Java version, but Java executable exists" -ForegroundColor Yellow
    }
} else {
    Write-Host "ERROR: Java not found! Please set JAVA_HOME or add Java to PATH" -ForegroundColor Red
    Write-Host "Tried: $Java" -ForegroundColor Yellow
    exit 1
}

# Build core classes first (needed for plugin compilation)
Write-Host "`nBuilding core classes..." -ForegroundColor Cyan
Push-Location (Join-Path $ProjectRoot "jylos")
try {
    & mvn compile -q
    if ($LASTEXITCODE -ne 0) {
        Write-Host "ERROR: Failed to compile core classes" -ForegroundColor Red
        exit 1
    }
} finally {
    Pop-Location
}

# Get classpath using Maven dependency plugin
Write-Host "Building classpath with Maven..." -ForegroundColor Gray
Push-Location (Join-Path $ProjectRoot "jylos")
try {
    $classpathFile = Join-Path (Get-Location) "target\plugin-classpath.txt"
    & mvn dependency:build-classpath -q "-DincludeScope=compile" "-Dmdep.outputFile=$classpathFile"
    if ($LASTEXITCODE -ne 0) {
        Write-Host "WARNING: Maven classpath generation failed" -ForegroundColor Yellow
    }
    $mavenClasspath = if (Test-Path $classpathFile) {
        (Get-Content $classpathFile -Raw).Trim()
    } else {
        ""
    }
    
    if ($mavenClasspath) {
        $ClassPath = "$TargetDir;$mavenClasspath"
        Write-Host "Classpath built with Maven dependencies" -ForegroundColor Gray
    } else {
        # Fallback: manual classpath construction
        Write-Host "WARNING: Could not get Maven classpath, using manual construction" -ForegroundColor Yellow
        $ClassPath = $TargetDir
        $MavenRepo = Join-Path (Join-Path $env:USERPROFILE ".m2") "repository"
        
        # Add all JavaFX modules
        $JavaFXModules = @("javafx-base", "javafx-controls", "javafx-fxml", "javafx-graphics", "javafx-web")
        foreach ($module in $JavaFXModules) {
            $modulePath = Join-Path $MavenRepo "org\openjfx\$module\21"
            if (Test-Path $modulePath) {
                $jars = Get-ChildItem -Path $modulePath -Filter "*.jar" -Recurse | Select-Object -First 1
                if ($jars) {
                    $ClassPath += ";$($jars.FullName)"
                }
            }
        }
        
        # Add other dependencies
        $deps = @(
            "org\xerial\sqlite-jdbc",
            "org\commonmark\commonmark",
            "org\controlsfx\controlsfx",
            "org\yaml\snakeyaml"
        )
        foreach ($dep in $deps) {
            $depPath = Join-Path $MavenRepo $dep
            if (Test-Path $depPath) {
                $jars = Get-ChildItem -Path $depPath -Filter "*.jar" -Recurse | Select-Object -First 1
                if ($jars) {
                    $ClassPath += ";$($jars.FullName)"
                }
            }
        }
    }
} finally {
    Pop-Location
}

Write-Host "Classpath configured" -ForegroundColor Gray

# Each JAR's card in its manifest (as in build-plugins.sh): Plugin-Id, read from the
# plugin's source (a "String ID = ..." constant or "getId() { return ... }"), and
# Plugin-Min-Jylos, the version of Jylos these plugins are built with (pom.xml <revision>).
# The packaging script passes the installer's version as JYLOS_VERSION.
$JylosVersion = if ($env:JYLOS_VERSION) { $env:JYLOS_VERSION } else {
    ([regex]::Match((Get-Content (Join-Path $JylosDir "pom.xml") -Raw), '<revision>\s*([^<]+?)\s*</revision>')).Groups[1].Value
}
function Get-PluginId([string]$SourceFile) {
    $text = (Get-Content $SourceFile -Raw) -replace "`r?`n", " "
    $m = [regex]::Match($text, 'String (?:PLUGIN_)?ID *= *"([^"]+)"|getId\(\) *\{ *return *"([^"]+)"')
    if (-not $m.Success) { return "" }
    if ($m.Groups[1].Success) { return $m.Groups[1].Value }
    return $m.Groups[2].Value
}
Write-Host "Plugins built for Jylos $JylosVersion" -ForegroundColor Gray

# Multi-file plugins: a directory holding a plugin.properties descriptor is one plugin
# built from every .java below it, instead of the default "one source file = one JAR".
# Needed by plugins too large for a single file (parser + evaluator + renderer), which
# would otherwise fail to compile because their siblings are not on the source path.
$BundleDescriptors = @(Get-ChildItem -Path $PluginsSource -Filter "plugin.properties" -Recurse)
$BundleDirs = @($BundleDescriptors | ForEach-Object { $_.DirectoryName })

# Single-file plugins are every remaining source outside a bundle directory.
$PluginFiles = @(Get-ChildItem -Path $PluginsSource -Filter "*.java" -Recurse | Where-Object {
    $file = $_
    -not ($BundleDirs | Where-Object { $file.FullName.StartsWith($_ + [IO.Path]::DirectorySeparatorChar) })
})

if ($PluginFiles.Count -eq 0 -and $BundleDirs.Count -eq 0) {
    Write-Host "WARNING: No plugin source files found in $PluginsSource" -ForegroundColor Yellow
    exit 0
}

Write-Host "`nFound $($PluginFiles.Count) single-file plugin(s)" -ForegroundColor Cyan

# Compile each plugin
$CompiledPlugins = @()

# --- Multi-file plugin bundles -------------------------------------------------
foreach ($bundleDir in $BundleDirs) {
    $bundleName = Split-Path $bundleDir -Leaf
    Write-Host "`nBuilding plugin bundle: $bundleName..." -ForegroundColor Cyan

    $descriptor = Get-Content (Join-Path $bundleDir "plugin.properties")
    # plugin.class is required: with several classes implementing Plugin in one
    # bundle, auto-detection would pick an arbitrary one.
    $BundleClass = ($descriptor | Where-Object { $_ -match '^plugin\.class=' } |
        Select-Object -First 1) -replace '^plugin\.class=', ''
    $BundleJarName = ($descriptor | Where-Object { $_ -match '^plugin\.jar=' } |
        Select-Object -First 1) -replace '^plugin\.jar=', ''
    if ([string]::IsNullOrWhiteSpace($BundleJarName)) { $BundleJarName = $bundleName }
    if ([string]::IsNullOrWhiteSpace($BundleClass)) {
        Write-Host "  ERROR: $bundleDir\plugin.properties has no plugin.class entry" -ForegroundColor Red
        continue
    }
    $BundleClass = $BundleClass.Trim()
    $BundleJarName = $BundleJarName.Trim()

    $TempDir = Join-Path $env:TEMP "jylos-bundle-$bundleName"
    if (Test-Path $TempDir) { Remove-Item -Path $TempDir -Recurse -Force }
    New-Item -ItemType Directory -Path $TempDir -Force | Out-Null
    $ClassesDir = Join-Path $TempDir "classes"
    New-Item -ItemType Directory -Path $ClassesDir -Force | Out-Null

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
    $LibJars = @()
    $BundlePom = Join-Path $bundleDir "pom.xml"
    if (Test-Path $BundlePom) {
        $bundleClasspathFile = Join-Path $TempDir "bundle-classpath.txt"
        & mvn -q -f $BundlePom dependency:build-classpath "-DincludeScope=compile" "-Dmdep.outputFile=$bundleClasspathFile"
        if ($LASTEXITCODE -ne 0 -or -not (Test-Path $bundleClasspathFile)) {
            Write-Host "  ERROR: Could not resolve dependencies from $BundlePom" -ForegroundColor Red
            Remove-Item -Path $TempDir -Recurse -Force
            continue
        }
        $resolvedClasspath = (Get-Content $bundleClasspathFile -Raw).Trim()
        $LibJars = @($resolvedClasspath -split ';' | Where-Object { $_ })
    }
    $BundleClasspath = $Classpath
    foreach ($lib in $LibJars) { $BundleClasspath = "$BundleClasspath;$lib" }
    if ($LibJars.Count -gt 0) {
        Write-Host "  Bundling $($LibJars.Count) dependency JAR(s) resolved from pom.xml" -ForegroundColor Gray
    }

    $BundleSources = @(Get-ChildItem -Path $bundleDir -Filter "*.java" -Recurse |
        ForEach-Object { $_.FullName })
    Write-Host "  Compiling $($BundleSources.Count) source file(s)..." -ForegroundColor Gray

    # Args go through a javac @argfile, not the command line directly: a bundle's
    # lib/ dependencies (e.g. mcp's 19 JARs) can push -cp past Windows' command-line
    # length limit, which fails the whole process before javac even starts — no
    # compiler diagnostics printed, just a bare non-zero exit. @argfile (a real
    # javac feature, not a workaround) sidesteps that entirely: the shell only ever
    # sees "javac @path-to-file", regardless of how long the classpath inside it is.
    #
    # Every path below is normalized to forward slashes first: javac's @argfile
    # parser treats backslash as an escape character inside double-quoted tokens,
    # so a bare Windows path like C:\Users\...\Foo.java placed in quotes there can
    # come out corrupted (a first, backslash-quoted attempt broke compilation for
    # every bundle, not just the ones with a long classpath). Java's own file APIs
    # have always accepted "/" as a path separator on Windows, so this sidesteps
    # the escaping ambiguity entirely instead of trying to out-guess it.
    $ArgFile = Join-Path $TempDir "javac-args.txt"
    $ArgClasspath = ($BundleClasspath -split ';' | ForEach-Object { $_ -replace '\\', '/' }) -join ';'
    $ArgClassesDir = $ClassesDir -replace '\\', '/'
    $ArgFileLines = @(
        "--release 21",
        "-encoding UTF-8",
        "-cp `"$ArgClasspath`"",
        "-d `"$ArgClassesDir`""
    ) + ($BundleSources | ForEach-Object { "`"$($_ -replace '\\', '/')`"" })
    # Not -Encoding UTF8 (PowerShell adds a BOM — same class of bug as the manifest
    # fix above) and not ASCII either: unlike the manifest, these are real file
    # paths, which can contain non-ASCII characters (an accented Windows username,
    # say). UTF8Encoding($false) is UTF-8 with the BOM explicitly turned off — safe
    # for both cases, and works the same on Windows PowerShell 5.1 and PowerShell 7+.
    [System.IO.File]::WriteAllLines($ArgFile, $ArgFileLines, [System.Text.UTF8Encoding]::new($false))

    # Continue, not SilentlyContinue: SilentlyContinue doesn't just stop stderr
    # from becoming a terminating error, it also drops the error content itself
    # before it reaches the ForEach-Object below — real javac diagnostics (why a
    # bundle actually failed to compile) were silently discarded, both times this
    # is what hid mcp's (and briefly dataview's) real compiler errors. Continue is
    # PowerShell's own default non-terminating behavior: shows the error, doesn't
    # throw.
    $oldErrorAction = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    & $Javac "@$ArgFile" 2>&1 |
        ForEach-Object { Write-Host "  $_" -ForegroundColor Yellow }
    $ErrorActionPreference = $oldErrorAction

    if ($LASTEXITCODE -ne 0) {
        Write-Host "  ERROR: Failed to compile bundle $bundleName" -ForegroundColor Red
        Remove-Item -Path $TempDir -Recurse -Force
        continue
    }

    # Merge each dependency's contents into the staging directory.
    $LibFailed = $false
    foreach ($lib in $LibJars) {
        $UnpackDir = Join-Path $TempDir "unpack"
        if (Test-Path $UnpackDir) { Remove-Item -Path $UnpackDir -Recurse -Force }
        New-Item -ItemType Directory -Path $UnpackDir -Force | Out-Null

        Push-Location $UnpackDir
        $oldErrorAction = $ErrorActionPreference
        $ErrorActionPreference = "Continue"
        & $Jar xf $lib 2>&1 | Out-Null
        $ErrorActionPreference = $oldErrorAction
        $unpackExit = $LASTEXITCODE
        Pop-Location
        if ($unpackExit -ne 0) {
            Write-Host "  ERROR: Could not unpack $(Split-Path $lib -Leaf)" -ForegroundColor Red
            $LibFailed = $true
            break
        }

        $UnpackMetaInf = Join-Path $UnpackDir "META-INF"
        if (Test-Path $UnpackMetaInf) {
            # A signed dependency keeps digests that no longer match once its classes
            # live in a different archive; leaving them in makes the JVM reject the whole
            # plugin JAR with "Invalid signature file digest" at load time.
            Get-ChildItem -Path $UnpackMetaInf -File | Where-Object {
                $_.Name -match '\.(SF|DSA|RSA|EC)$' -or $_.Name -in @('INDEX.LIST', 'MANIFEST.MF')
            } | Remove-Item -Force

            # ServiceLoader registrations from different dependencies share file names,
            # so they are appended rather than overwritten — a plain copy would leave
            # only the last dependency's providers discoverable.
            $UnpackServices = Join-Path $UnpackMetaInf "services"
            if (Test-Path $UnpackServices) {
                $TargetServices = Join-Path $ClassesDir "META-INF\services"
                New-Item -ItemType Directory -Path $TargetServices -Force | Out-Null
                foreach ($serviceFile in Get-ChildItem -Path $UnpackServices -File) {
                    $target = Join-Path $TargetServices $serviceFile.Name
                    Add-Content -Path $target -Value (Get-Content $serviceFile.FullName)
                }
                Remove-Item -Path $UnpackServices -Recurse -Force
            }
        }
        # Each dependency's licence and notice files keep its own folder: they share
        # names (LICENSE, NOTICE...), so merged at the root only the last one would stay,
        # and the others' licences, which must travel with their code, would be lost.
        $LibNotices = Join-Path $ClassesDir ("META-INF\third-party\" + [System.IO.Path]::GetFileNameWithoutExtension($lib))
        $NoticeCandidates = @(Get-ChildItem -Path $UnpackDir -File)
        if (Test-Path $UnpackMetaInf) { $NoticeCandidates += @(Get-ChildItem -Path $UnpackMetaInf -File) }
        foreach ($candidate in $NoticeCandidates) {
            if ($candidate.Name -match '^(license|notice|copying)|-(license|notice)($|\.)|^about\.html$') {
                New-Item -ItemType Directory -Path $LibNotices -Force | Out-Null
                Move-Item -Path $candidate.FullName -Destination $LibNotices -Force
            }
        }
        # A dependency's module descriptor is meaningless on the classpath and would
        # collide with another dependency's.
        $ModuleInfo = Join-Path $UnpackDir "module-info.class"
        if (Test-Path $ModuleInfo) { Remove-Item -Path $ModuleInfo -Force }

        Copy-Item -Path (Join-Path $UnpackDir "*") -Destination $ClassesDir -Recurse -Force
        Remove-Item -Path $UnpackDir -Recurse -Force
    }
    if ($LibFailed) {
        Remove-Item -Path $TempDir -Recurse -Force
        continue
    }

    Write-Host "  Plugin class: $BundleClass" -ForegroundColor Gray
    $ManifestFile = Join-Path $TempDir "MANIFEST.MF"
    # ASCII, not UTF8: PowerShell's -Encoding UTF8 writes a BOM, and jar.exe cannot
    # parse a MANIFEST.MF that starts with one ("invalid header field name" — the
    # BOM bytes get read as part of the first header name). Manifest content here
    # is always plain ASCII (fixed keys + a Java class name), so ASCII is exact,
    # not just "close enough", and never carries a BOM.
    $BundleSource = Join-Path $PluginsSource (($BundleClass -replace '\.', [IO.Path]::DirectorySeparatorChar) + ".java")
    @(
        "Manifest-Version: 1.0",
        "Plugin-Class: $BundleClass",
        "Plugin-Id: $(Get-PluginId $BundleSource)",
        "Plugin-Min-Jylos: $JylosVersion",
        "Created-By: Jylos Plugin Builder",
        ""
    ) | Set-Content -Path $ManifestFile -Encoding ASCII

    $JarPath = Join-Path $PluginsOutput "$BundleJarName.jar"
    # Packs the whole staging directory, not just com/: a dependency's packages
    # (org/, io/, …) must end up in the JAR too.
    $oldErrorAction = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    & $Jar cfm $JarPath $ManifestFile -C $ClassesDir . 2>&1 | Out-Null
    $ErrorActionPreference = $oldErrorAction

    if (Test-Path $JarPath) {
        Write-Host "  [OK] Created: $BundleJarName.jar" -ForegroundColor Green
        $CompiledPlugins += $BundleJarName
    } else {
        Write-Host "  ERROR: Failed to create JAR for $bundleName" -ForegroundColor Red
    }
    Remove-Item -Path $TempDir -Recurse -Force
}

foreach ($pluginFile in $PluginFiles) {
    $pluginName = $pluginFile.BaseName
    
    # Skip package-info.java
    if ($pluginName -eq "package-info") {
        continue
    }
    
    Write-Host "`nBuilding plugin: $pluginName..." -ForegroundColor Cyan
    
    # Create temp directory for this plugin
    $TempDir = Join-Path $env:TEMP "jylos-plugin-$pluginName"
    if (Test-Path $TempDir) {
        Remove-Item -Path $TempDir -Recurse -Force
    }
    New-Item -ItemType Directory -Path $TempDir -Force | Out-Null
    
    # Copy ONLY this plugin's source file (preserve package structure)
    $SourcePackageDir = Join-Path $PluginsSource "com\example\jylos\plugin\builtin"
    $PluginPackageDir = Join-Path $TempDir "com\example\jylos\plugin\builtin"
    
    # Ensure destination directory exists
    if (-not (Test-Path $PluginPackageDir)) {
        New-Item -ItemType Directory -Path $PluginPackageDir -Force | Out-Null
    }
    
    $PluginSourceFile = $null
    if (Test-Path $SourcePackageDir) {
        # Copy from plugins-source/com/example/jylos/plugin/builtin
        $PluginSourceFile = Join-Path $SourcePackageDir "$pluginName.java"
    } else {
        # Fallback: copy from plugins-source root (old structure)
        $PluginSourceFile = Join-Path $PluginsSource "$pluginName.java"
    }
    
    if (-not (Test-Path $PluginSourceFile)) {
        Write-Host "  ERROR: Plugin source file not found: $PluginSourceFile" -ForegroundColor Red
        Remove-Item -Path $TempDir -Recurse -Force
        continue
    }
    
    # Copy the file (ensure destination directory exists)
    try {
        Copy-Item -Path $PluginSourceFile -Destination $PluginPackageDir -Force -ErrorAction Stop
    } catch {
        Write-Host "  ERROR: Failed to copy file: $_" -ForegroundColor Red
        Remove-Item -Path $TempDir -Recurse -Force
        continue
    }
    
    # Verify file was copied
    $CopiedFile = Join-Path $PluginPackageDir "$pluginName.java"
    if (-not (Test-Path $CopiedFile)) {
        Write-Host "  ERROR: Plugin source file not found after copy: $CopiedFile" -ForegroundColor Red
        Write-Host "  Source: $PluginSourceFile" -ForegroundColor Yellow
        Write-Host "  Destination: $PluginPackageDir" -ForegroundColor Yellow
        Remove-Item -Path $TempDir -Recurse -Force
        continue
    }
    
    # Compile ONLY this plugin file
    $SourcePaths = @($CopiedFile)
    
    Write-Host "  Compiling..." -ForegroundColor Gray
    # Use UTF-8 encoding to avoid character encoding issues
    # Temporarily ignore warnings (they're not fatal)
    $oldErrorAction = $ErrorActionPreference
    $ErrorActionPreference = "SilentlyContinue"
    $compileOutput = & $Javac --release 21 -encoding UTF-8 -cp $ClassPath -d $TempDir $SourcePaths 2>&1
    $ErrorActionPreference = $oldErrorAction
    
    $hasErrors = $false
    if ($compileOutput) {
        $compileOutput | ForEach-Object {
            $line = $_.ToString()
            if ($line -match "error:") {
                Write-Host "  ERROR: $line" -ForegroundColor Red
                $hasErrors = $true
            } elseif ($line -match "warning:") {
                # Ignore warnings (they're not fatal)
                Write-Host "  Warning: $line" -ForegroundColor Yellow
            }
        }
    }
    
    # Check if compilation succeeded by looking for the .class file
    $PluginClass = Get-ChildItem -Path $TempDir -Filter "$pluginName.class" -Recurse | Select-Object -First 1
    if ($hasErrors -or (-not $PluginClass)) {
        Write-Host "  ERROR: Failed to compile $pluginName" -ForegroundColor Red
        Remove-Item -Path $TempDir -Recurse -Force
        continue
    }
    
    # Plugin class already found during compilation check
    
    # Get full class name
    $RelativePath = $PluginClass.FullName.Substring($TempDir.Length + 1)
    $ClassName = $RelativePath -replace "\\", "." -replace "\.class$", ""
    
    Write-Host "  Plugin class: $ClassName" -ForegroundColor Gray
    
    # Create JAR
    $JarName = "$pluginName.jar"
    $JarPath = Join-Path $PluginsOutput $JarName
    
    Write-Host "  Creating JAR: $JarName..." -ForegroundColor Gray
    
    # Create manifest
    $ManifestFile = Join-Path $TempDir "MANIFEST.MF"
    $PluginId = Get-PluginId $pluginFile.FullName
    $ManifestContent = @"
Manifest-Version: 1.0
Plugin-Class: $ClassName
Plugin-Id: $PluginId
Plugin-Min-Jylos: $JylosVersion
Created-By: Jylos Plugin Builder

"@
    Set-Content -Path $ManifestFile -Value $ManifestContent
    
    # Verify compiled classes exist (including inner classes)
    $PluginClassDir = Join-Path $TempDir "com\example\jylos\plugin\builtin"
    $AllClassFiles = Get-ChildItem -Path $PluginClassDir -Filter "*.class" -ErrorAction SilentlyContinue
    if ($AllClassFiles) {
        $InnerClasses = @($AllClassFiles | Where-Object { $_.Name -match '\$' })
        if ($InnerClasses.Count -gt 0) {
            Write-Host "  Found inner classes: $($InnerClasses.Count)" -ForegroundColor Gray
        }
    }
    
    # Remove source files from temp dir (we only want .class files in JAR)
    Get-ChildItem -Path $TempDir -Filter "*.java" -Recurse | Remove-Item -Force
    
    # Build JAR (include only plugin classes, not dependencies)
    Push-Location $TempDir
    try {
        # Use -C to change directory and include only the 'com' package structure
        # This ensures we include only plugin classes, not any dependency classes
        & $Jar cfm $JarPath $ManifestFile -C $TempDir com
        if ($LASTEXITCODE -eq 0) {
            # Verify JAR contains the main class and inner classes
            $oldErrorAction = $ErrorActionPreference
            $ErrorActionPreference = "Continue"
            $jarContents = & $Jar tf $JarPath 2>&1 | Where-Object { $_ -match "\.class$" }
            $ErrorActionPreference = $oldErrorAction
            $pluginClasses = $jarContents | Where-Object { $_ -match "builtin.*\.class$" }
            $hasMainClass = $pluginClasses | Where-Object { $_ -match "$pluginName\.class$" }
            $hasInnerClasses = $pluginClasses | Where-Object { $_ -match '\$.*\.class$' }
            
            if ($hasMainClass) {
                Write-Host "  [OK] Created: $JarName" -ForegroundColor Green
                $innerCount = @($hasInnerClasses).Count
                if ($innerCount -gt 0) {
                    Write-Host "    (includes $innerCount inner class(es))" -ForegroundColor Gray
                }
                $CompiledPlugins += $pluginName
            } else {
                Write-Host "  ERROR: JAR created but main class not found" -ForegroundColor Red
                Write-Host "    JAR contents: $($pluginClasses -join ', ')" -ForegroundColor Yellow
            }
        } else {
            Write-Host "  ERROR: Failed to create JAR" -ForegroundColor Red
        }
    } finally {
        Pop-Location
        Remove-Item -Path $TempDir -Recurse -Force
    }
}

Write-Host "`n========================================" -ForegroundColor Cyan
Write-Host "Plugin Build Summary" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host "Built: $($CompiledPlugins.Count) plugin(s)" -ForegroundColor Green
foreach ($plugin in $CompiledPlugins) {
    Write-Host "  - $plugin.jar" -ForegroundColor Gray
}
Write-Host "`nPlugins location: $PluginsOutput" -ForegroundColor Cyan
Write-Host "Done!" -ForegroundColor Green
