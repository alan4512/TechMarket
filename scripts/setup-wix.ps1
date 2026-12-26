# Downloads WiX Toolset 3.14.1 into tools\wix314. jpackage needs it to create the Windows installer.
# Nothing is installed on the computer. Run it once before package.ps1.
# Usage:  powershell -ExecutionPolicy Bypass -File scripts\setup-wix.ps1
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue' # the progress bar slows the download down a lot
Set-Location (Split-Path $PSScriptRoot -Parent)

$url = 'https://github.com/wixtoolset/wix3/releases/download/wix3141rtm/wix314-binaries.zip'
$sha256 = '6ac824e1642d6f7277d0ed7ea09411a508f6116ba6fae0aa5f2c7daa2ff43d31'
$target = 'tools\wix314'
$zip = 'tools\wix314-binaries.zip'

if ((Test-Path $target\candle.exe) -and (Test-Path $target\light.exe)) { Write-Host "ok        $target"; exit 0 }

New-Item -ItemType Directory -Force $target | Out-Null
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
Write-Host "download  $url"
Invoke-WebRequest $url -OutFile $zip -UseBasicParsing
if ((Get-FileHash $zip -Algorithm SHA256).Hash -ne $sha256) {
    Remove-Item $zip
    throw 'The checksum of the WiX download is wrong. The file was deleted; try again.'
}
Expand-Archive $zip $target -Force
Remove-Item $zip
Write-Host "WiX is ready in $target"
