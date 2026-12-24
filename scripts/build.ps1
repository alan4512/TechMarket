# Compiles TechMarket with javac into out\classes (no Maven). Run setup-libs.ps1 once first.
# Relative paths are used on purpose: they keep working when the project folder name is not ASCII.
$ErrorActionPreference = 'Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)

if (-not (Test-Path lib\javafx-controls-*.jar)) { throw 'lib\ is empty - run scripts\setup-libs.ps1 first' }
if (Test-Path out) { Remove-Item -Recurse -Force out }
New-Item -ItemType Directory -Force out\classes | Out-Null

$sources = Get-ChildItem -Recurse src\main\java -Filter *.java |
    ForEach-Object { Resolve-Path -Relative $_.FullName } | ForEach-Object { '"' + ($_ -replace '\\', '/') + '"' }
[IO.File]::WriteAllLines("$PWD\out\sources.txt", $sources)

javac -encoding UTF-8 --release 25 --module-path lib -d out/classes '@out/sources.txt'
if ($LASTEXITCODE -ne 0) { throw 'Compilation failed' }

# Resources (FXML, CSS, images) must sit inside the module output directory.
Copy-Item -Recurse src\main\resources\* out\classes\ -Force
Write-Host 'Build OK -> out\classes'
