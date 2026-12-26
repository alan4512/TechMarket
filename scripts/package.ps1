<#
.SYNOPSIS
    Builds the Windows installer dist\TechMarket-<version>.exe with jpackage.
.DESCRIPTION
    The installer contains the application, its libraries and a Java runtime.
    Needs JDK 25, the libraries (setup-libs.ps1) and WiX (setup-wix.ps1).
    Name, version, description, module and main class are read from pom.xml.
.EXAMPLE
    powershell -ExecutionPolicy Bypass -File scripts\package.ps1
#>
[CmdletBinding()]
param(
    [string]$OutputDir,  # where the installer is put; default: dist
    [string]$JdkHome,    # JDK to use; default: JAVA_HOME, then the java on PATH
    [string]$WixDir,     # folder with the WiX programs; default: tools\wix314, then PATH
    [string]$WorkDir,    # parent folder for temporary files; default: the Windows temp folder
    [string]$Icon        # .ico file; default: the standard jpackage icon
)
$ErrorActionPreference = 'Stop'

# Windows recognises a newer TechMarket installer as an update by this id. Never change it.
$upgradeId = '77a5b094-2d40-4f9a-b3df-24aee8954fc1'
$vendor = 'alan4512'

function Resolve-UserPath([string]$path) { $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($path) }

# Paths given by the user are relative to the folder the script was called from.
if ($OutputDir) { $OutputDir = Resolve-UserPath $OutputDir }
if ($JdkHome) { $JdkHome = Resolve-UserPath $JdkHome }
if ($WixDir) { $WixDir = Resolve-UserPath $WixDir }
if ($Icon) { $Icon = Resolve-UserPath $Icon }
$WorkDir = if ($WorkDir) { Resolve-UserPath $WorkDir } else { [IO.Path]::GetTempPath() }
$project = Split-Path $PSScriptRoot -Parent
if (-not $OutputDir) { $OutputDir = Join-Path $project 'dist' }

if ($Icon -and -not (Test-Path -LiteralPath $Icon -PathType Leaf)) { throw "Icon not found: $Icon" }
# The Java tools cannot open paths with characters outside the Windows code page, so all of them work here.
if ($WorkDir -match '[^\x20-\x7E]') { throw "The temporary folder has non-Latin characters: $WorkDir. Choose another one with -WorkDir." }

# --- JDK ---
if (-not $JdkHome -and $env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\bin\jpackage.exe")) { $JdkHome = $env:JAVA_HOME }
if (-not $JdkHome) {
    $setting = cmd /c 'java -XshowSettings:properties -version 2>&1' | Select-String '^\s*java\.home = (.+)$'
    if (-not $setting) { throw 'Java was not found. Install JDK 25, or use -JdkHome <folder>.' }
    $JdkHome = $setting.Matches[0].Groups[1].Value.Trim()
}
$jpackage = Join-Path $JdkHome 'bin\jpackage.exe'
if (-not (Test-Path $jpackage)) { throw "jpackage.exe is missing in $JdkHome. A complete JDK 25 is needed." }
$jdkVersion = "$(& $jpackage --version)".Trim()
if ([int]($jdkVersion -split '\D')[0] -lt 25) { throw "JDK 25 is needed, but $JdkHome is version $jdkVersion." }

$oldPath = $env:PATH
$oldLocation = Get-Location
$work = Join-Path $WorkDir ('techmarket-package-' + [guid]::NewGuid().ToString('N').Substring(0, 8))
try {
    New-Item -ItemType Directory -Force "$work\lib" | Out-Null

    # --- WiX ---
    if (-not $WixDir -and (Test-Path "$project\tools\wix314\candle.exe")) {
        Copy-Item -Recurse "$project\tools\wix314" "$work\wix"
        $WixDir = "$work\wix"
    }
    $env:PATH = "$JdkHome\bin;$(if ($WixDir) { "$WixDir;" })$env:PATH"
    if (-not (Get-Command candle.exe, wix.exe -ErrorAction SilentlyContinue)) {
        throw 'WiX was not found. Run scripts\setup-wix.ps1 first, or use -WixDir <folder>.'
    }

    # --- Compile ---
    & "$PSScriptRoot\build.ps1"
    Copy-Item -Recurse "$project\out\classes" "$work\app"
    Get-ChildItem "$work\app" -Recurse -Force -Filter .gitkeep | Remove-Item -Force
    Copy-Item "$project\lib\*.jar" "$work\lib"

    # --- Package ---
    $pom = ([xml](Get-Content -Raw -Encoding UTF8 "$project\pom.xml")).project
    $properties = $pom.properties
    # sqlite-jdbc carries its native library for every system; only the Windows ones are kept.
    $exclude = 'Linux', 'Linux-Musl', 'Linux-Android', 'Mac', 'FreeBSD' |
        ForEach-Object { "/org.xerial.sqlitejdbc/org/sqlite/native/$_/**" }
    # Java's own names of months and formats of dates for the languages of the app. They are in the module
    # jdk.localedata, which nothing in the code refers to, so jlink would leave it out without a message.
    $locales = Get-ChildItem "$work\app" -Recurse -Filter 'messages_*.properties' | ForEach-Object { $_.BaseName.Substring(9) }
    if (-not $locales) { throw 'The texts of the languages (messages_*.properties) were not found.' }
    $jlinkOptions = '--strip-native-commands --strip-debug --no-man-pages --no-header-files ' +
        "--exclude-resources=$($exclude -join ',') --include-locales=$($locales -join ',')"
    # No --win-dir-chooser: uninstalling deletes the whole installation folder. A user who had chosen a
    # folder such as Documents would lose everything in it. The application always gets its own folder.
    $arguments = @(
        '--type', 'exe'
        '--name', $pom.name
        '--app-version', $pom.version
        '--description', $pom.description
        '--vendor', $vendor
        '--module-path', 'app;lib'
        '--module', "$($properties.'app.module')/$($properties.'app.mainClass')"
        '--add-modules', 'jdk.localedata'
        '--java-options', '--enable-native-access=javafx.graphics,org.xerial.sqlitejdbc'
        '--jlink-options', $jlinkOptions
        '--dest', 'installer'
        '--temp', 'temp'
        '--win-per-user-install'
        '--win-menu', '--win-menu-group', $pom.name
        '--win-shortcut', '--win-shortcut-prompt'
        '--win-upgrade-uuid', $upgradeId
    )
    if ($Icon) { Copy-Item -LiteralPath $Icon "$work\app.ico"; $arguments += '--icon', 'app.ico' }
    if ($VerbosePreference -ne 'SilentlyContinue') { $arguments += '--verbose' }

    Set-Location $work
    Write-Host "Packaging $($pom.name) $($pom.version) with JDK $jdkVersion. This takes about a minute."
    & $jpackage @arguments
    if ($LASTEXITCODE -ne 0) { throw "jpackage failed with exit code $LASTEXITCODE. Run the script again with -Verbose for details." }
    $built = Get-Item "$work\installer\*.exe"

    New-Item -ItemType Directory -Force $OutputDir | Out-Null
    $installer = Join-Path $OutputDir $built.Name
    Copy-Item -LiteralPath $built.FullName $installer -Force
    Write-Host ('Installer OK -> {0} ({1:N1} MB)' -f $installer, ($built.Length / 1MB))
}
finally {
    Set-Location $oldLocation
    $env:PATH = $oldPath
    if (Test-Path $work) { Remove-Item -Recurse -Force $work }
}
