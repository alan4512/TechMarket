# Prints docs\guide-src\user-guide.html to docs\TechMarket_User_Guide.pdf with Google Chrome.
# Usage, in the project folder:  powershell -ExecutionPolicy Bypass -File docs\guide-src\build-guide.ps1
# The existing PDF is replaced only if the new one passes all checks. No other project file is changed.
param([string]$Chrome) # path of chrome.exe; default: the usual installation folders
$ErrorActionPreference = 'Stop'

$html = Join-Path $PSScriptRoot 'user-guide.html'
$pdf = Join-Path (Split-Path $PSScriptRoot -Parent) 'TechMarket_User_Guide.pdf'
if (-not (Test-Path -LiteralPath $html)) { throw "Not found: $html" }

if (-not $Chrome) {
    $Chrome = $env:ProgramFiles, ${env:ProgramFiles(x86)}, $env:LOCALAPPDATA | Where-Object { $_ } |
        ForEach-Object { "$_\Google\Chrome\Application\chrome.exe" } | Where-Object { Test-Path $_ } | Select-Object -First 1
}
if (-not $Chrome -or -not (Test-Path -LiteralPath $Chrome -PathType Leaf)) {
    throw 'Google Chrome was not found. Install it, or use -Chrome <path of chrome.exe>.'
}

$work = Join-Path ([IO.Path]::GetTempPath()) ('techmarket-guide-' + [guid]::NewGuid().ToString('N').Substring(0, 8))
New-Item -ItemType Directory $work | Out-Null

# Runs Chrome without a window and with its own empty profile, so the user's Chrome is not touched.
function Invoke-Chrome([string]$address, [string[]]$options) {
    $list = @('--headless=new', '--disable-gpu', '--no-first-run', "--user-data-dir=$work\profile") + $options + $address |
        ForEach-Object { "`"$_`"" }
    $process = Start-Process $Chrome $list -PassThru -WindowStyle Hidden `
        -RedirectStandardOutput "$work\out.txt" -RedirectStandardError "$work\err.txt"
    $null = $process.Handle # keeps the exit code readable
    if (-not $process.WaitForExit(60000)) { $process.Kill(); throw 'Chrome did not finish within 60 seconds.' }
    if ($process.ExitCode -ne 0) { throw "Chrome failed with exit code $($process.ExitCode)." }
    Get-Content "$work\out.txt" -Encoding UTF8
}

try {
    $address = ([Uri]$html).AbsoluteUri

    # 1. Layout: nothing may be cut off, and every picture must load.
    $report = @(Invoke-Chrome "$address#check" '--dump-dom' | Select-String 'page \d+: free .*missing images \d+' |
        ForEach-Object { $_.Matches[0].Value })
    if (-not $report) { throw 'The layout check gave no result.' }
    $report | Write-Host
    $faults = @($report | Where-Object { $_ -notmatch 'free \d+ mm, too wide 0, missing images 0$' })
    if ($faults) { throw "Text is cut off or a picture is missing:`n$($faults -join "`n")" }

    # 2. Print to a temporary file and check it.
    $new = "$work\guide.pdf"
    Invoke-Chrome $address '--no-pdf-header-footer', '--generate-pdf-document-outline', "--print-to-pdf=$new" | Out-Null
    if (-not (Test-Path $new) -or (Get-Item $new).Length -eq 0) { throw 'Chrome did not create a PDF.' }
    $content = [Text.Encoding]::GetEncoding(28591).GetString([IO.File]::ReadAllBytes($new))
    $pages = [regex]::Matches($content, '/Type\s*/Page\b').Count
    if (-not $content.StartsWith('%PDF-') -or $pages -ne $report.Count) {
        throw "The PDF is not valid: $pages pages instead of $($report.Count)."
    }

    # 3. Only now replace the guide.
    Copy-Item -LiteralPath $new $pdf -Force
    Write-Host "Guide OK -> $pdf ($pages pages, $([math]::Round((Get-Item $pdf).Length / 1KB)) KB)"
}
finally {
    Remove-Item -Recurse -Force $work -ErrorAction SilentlyContinue
}
