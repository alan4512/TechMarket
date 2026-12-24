# Runs TechMarket with plain java (no Maven). Builds first if out\classes is missing.
# Optional: -Db <file> uses another database file instead of ~/.techmarket/techmarket.db
param([string]$Db)
$ErrorActionPreference = 'Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)

if (-not (Test-Path out\classes\module-info.class)) { & "$PSScriptRoot\build.ps1" }
$javaArgs = @('--module-path', 'out/classes;lib', '--enable-native-access=javafx.graphics,org.xerial.sqlitejdbc')
if ($Db) { $javaArgs += "-Dtechmarket.db=$Db" }
$javaArgs += @('-m', 'kg.ecla.techmarket/kg.ecla.techmarket.App')
java @javaArgs
