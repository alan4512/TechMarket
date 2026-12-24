# Downloads the jars needed to build and run TechMarket with plain javac/java (no Maven).
# Usage:  powershell -ExecutionPolicy Bypass -File scripts\setup-libs.ps1
$ErrorActionPreference = 'Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)

$javafx = '27.0.1'
$sqlite = '3.51.2.0'
$central = 'https://repo.maven.apache.org/maven2'
$jars = @(
    "org/openjfx/javafx-base/$javafx/javafx-base-$javafx-win.jar",
    "org/openjfx/javafx-graphics/$javafx/javafx-graphics-$javafx-win.jar",
    "org/openjfx/javafx-controls/$javafx/javafx-controls-$javafx-win.jar",
    "org/openjfx/javafx-fxml/$javafx/javafx-fxml-$javafx-win.jar",
    "org/xerial/sqlite-jdbc/$sqlite/sqlite-jdbc-$sqlite.jar"
)

New-Item -ItemType Directory -Force lib | Out-Null
foreach ($path in $jars) {
    $target = Join-Path 'lib' (Split-Path $path -Leaf)
    if (Test-Path $target) { Write-Host "ok        $target"; continue }
    Write-Host "download  $target"
    Invoke-WebRequest "$central/$path" -OutFile $target -UseBasicParsing
}
Write-Host 'Libraries are ready in lib\'
