# Hydrates the git-ignored native inference payload used by release builds.
#
# The bundled backend comes from the yukkuri-Dev DiT-maintained fork test build
# v3.0.0-alpha.9-anima-dit-test19 (ABI v6 core + libdit_engine with the DiT
# memory/graph fixes). The safety checker still comes from the upstream
# v3.0.0-alpha.8 filter APK. This script downloads both pinned APKs, verifies
# their SHA-256 digests, and extracts the backend executables, QNN/DiT runtime
# assets and licenses into the ignored paths expected by Gradle. Nothing in
# app/src/main/jniLibs or assets/qnnlibs / assets/ditlibs /
# assets/safety_checker.mnn is committed to git.
#
# Usage (Windows PowerShell 5.1+ or PowerShell 7+):
#   powershell -NoProfile -ExecutionPolicy Bypass -File scripts/fetch-native-payload.ps1
#   pwsh -File scripts/fetch-native-payload.ps1 -ForceDownload
#
# Downloads can be slow on some networks: GitHub release assets are fetched in
# parallel ranges. Already-present archives with a matching SHA-256 are reused.

param(
    [string]$WorkDir = "build/upstream",
    [int]$ChunkBytes = 2097152,
    [int]$Parallel = 16,
    [switch]$ForceDownload
)

$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.IO.Compression.FileSystem

$root = Split-Path -Parent $PSScriptRoot
if (-not (Test-Path (Join-Path $root "app"))) {
    throw "Cannot locate repository root from script path: $PSScriptRoot"
}

$basicName = "LocalDream_armv8a_3.0.0-alpha.9.apk"
$filterName = "LocalDream_armv8a_3.0.0-alpha.8_with_filter.apk"
$pinned = @{
    $basicName = @{ Size = 106370805L; Sha256 = "cb6aae1c6e6d4e0f227347ae9eb72b6878bc99ef6c8afe3691f9c13c1d6e772a" }
    $filterName = @{ Size = 116896756L; Sha256 = "3162092fd6d84085fd87e5186a9c55173c1938942fa3a39727aaa9c90f2a443e" }
}
$releaseUrls = @{
    $basicName = "https://github.com/yukkuri-Dev/local-dream/releases/download/v3.0.0-alpha.9-anima-dit-test19/$basicName"
    $filterName = "https://github.com/xororz/local-dream/releases/download/v3.0.0-alpha.8/$filterName"
}
$workFull = [System.IO.Path]::GetFullPath((Join-Path $root $WorkDir))
New-Item -ItemType Directory -Force -Path $workFull | Out-Null

function Get-Sha256([string]$Path) {
    return (Get-FileHash -Algorithm SHA256 -LiteralPath $Path).Hash.ToLowerInvariant()
}

function Test-Archive([string]$Name) {
    $path = Join-Path $workFull $Name
    if (-not (Test-Path -LiteralPath $path)) { return $false }
    $info = (Get-Item -LiteralPath $path)
    return ($info.Length -eq $pinned[$Name].Size) -and ((Get-Sha256 $path) -eq $pinned[$Name].Sha256)
}

function Get-PartPath([string]$Name, [int]$Index) {
    $partsDir = Join-Path $workFull "$Name.parts"
    return (Join-Path $partsDir ("part-{0:D4}.bin" -f $Index))
}

function Get-ExpectedPartSize([long]$Total, [int]$Index) {
    $start = [long]$Index * $ChunkBytes
    $remaining = $Total - $start
    if ($remaining -gt $ChunkBytes) { return [long]$ChunkBytes }
    return $remaining
}

function Get-Archive([string]$Name) {
    if (-not $ForceDownload -and (Test-Archive $Name)) {
        Write-Output "[payload] cached $Name"
        return
    }
    $outFull = Join-Path $workFull $Name
    $total = $pinned[$Name].Size
    $expectedSha = $pinned[$Name].Sha256
    $partsDir = Join-Path $workFull "$Name.parts"
    New-Item -ItemType Directory -Force -Path $partsDir | Out-Null
    $chunkCount = [int][Math]::Ceiling($total / [double]$ChunkBytes)
    $url = $releaseUrls[$Name]

    for ($attempt = 1; $attempt -le 8; $attempt++) {
        $bad = @()
        for ($i = 0; $i -lt $chunkCount; $i++) {
            $part = Get-PartPath $Name $i
            $expected = Get-ExpectedPartSize $total $i
            $ok = (Test-Path -LiteralPath $part) -and ((Get-Item -LiteralPath $part).Length -eq $expected)
            if (-not $ok) { $bad += $i }
        }
        if ($bad.Count -eq 0) { break }
        Write-Output "[payload] $Name attempt=$attempt downloading=$($bad.Count)/$chunkCount parts"
        # --next starts a separate transfer; without it curl treats -r/-o as
        # global options and every URL would receive the last range.
        $curlArgs = @("-s", "--parallel", "--parallel-max", "$Parallel")
        foreach ($i in $bad) {
            $start = [long]$i * $ChunkBytes
            $end = $start + (Get-ExpectedPartSize $total $i) - 1
            $part = Get-PartPath $Name $i
            if (Test-Path -LiteralPath $part) { Remove-Item -LiteralPath $part -Force -ErrorAction SilentlyContinue }
            if ($curlArgs.Count -gt 4) { $curlArgs += "--next" }
            $curlArgs += @("-s", "-L", "--retry", "2", "--connect-timeout", "15", "--max-time", "240", "-r", "$start-$end", "-o", $part, "--url", $url)
        }
        & curl.exe @curlArgs
    }

    for ($i = 0; $i -lt $chunkCount; $i++) {
        $part = Get-PartPath $Name $i
        $expected = Get-ExpectedPartSize $total $i
        if (-not ((Test-Path -LiteralPath $part) -and ((Get-Item -LiteralPath $part).Length -eq $expected))) {
            throw "Download incomplete for $Name (part $i missing or wrong size). Re-run the script to resume."
        }
    }
    $assembling = "$outFull.assembling"
    $stream = [System.IO.File]::Create($assembling)
    try {
        for ($i = 0; $i -lt $chunkCount; $i++) {
            $bytes = [System.IO.File]::ReadAllBytes((Get-PartPath $Name $i))
            $stream.Write($bytes, 0, $bytes.Length)
        }
    } finally {
        $stream.Dispose()
    }
    if ((Get-Item -LiteralPath $assembling).Length -ne $total) {
        Remove-Item -LiteralPath $assembling -Force
        throw "Assembled size mismatch for $Name"
    }
    $actualSha = Get-Sha256 $assembling
    if ($actualSha -ne $expectedSha) {
        Remove-Item -LiteralPath $assembling -Force
        Remove-Item -LiteralPath $partsDir -Recurse -Force -ErrorAction SilentlyContinue
        throw "SHA-256 mismatch for $Name`: expected $expectedSha, got $actualSha"
    }
    Move-Item -LiteralPath $assembling -Destination $outFull -Force
    Remove-Item -LiteralPath $partsDir -Recurse -Force -ErrorAction SilentlyContinue
    Write-Output "[payload] verified $Name ($total bytes) sha256=$actualSha"
}

function Extract-Entry([string]$Archive, [System.IO.Compression.ZipArchiveEntry]$Entry, [string]$Destination, [ref]$Count) {
    $parent = Split-Path -Parent $Destination
    if (-not (Test-Path -LiteralPath $parent)) { New-Item -ItemType Directory -Force -Path $parent | Out-Null }
    $source = $Entry.Open()
    try {
        $output = [System.IO.File]::Create($Destination)
        try { $source.CopyTo($output) } finally { $output.Dispose() }
    } finally {
        $source.Dispose()
    }
    $actual = (Get-Item -LiteralPath $Destination).Length
    if ($actual -ne $Entry.Length) { throw "Extracted size mismatch: $Destination ($actual != $($Entry.Length))" }
    $Count.Value = $Count.Value + 1
}

$basicPath = Join-Path $workFull $basicName
$filterPath = Join-Path $workFull $filterName
Get-Archive $basicName
Get-Archive $filterName

$jniDir = Join-Path $root "app\src\main\jniLibs\arm64-v8a"
$assetsDir = Join-Path $root "app\src\main\assets"
New-Item -ItemType Directory -Force -Path $jniDir, $assetsDir | Out-Null

$count = 0
$zip = [System.IO.Compression.ZipFile]::OpenRead($basicPath)
try {
    $entries = $zip.Entries | Where-Object {
        $_.FullName -match "^lib/arm64-v8a/(libstable_diffusion_core|libdit_engine)\.so$" -or
        $_.FullName -match "^assets/(qnnlibs|ditlibs|licenses/qnn-2\.51\.0\.260929)/"
    }
    foreach ($entry in $entries) {
        if ($entry.FullName.StartsWith("lib/arm64-v8a/")) {
            $destination = Join-Path $jniDir ([System.IO.Path]::GetFileName($entry.FullName))
        } else {
            $relative = $entry.FullName.Substring("assets/".Length).Replace("/", "\")
            $destination = Join-Path $assetsDir $relative
        }
        Extract-Entry $basicPath $entry $destination ([ref]$count)
    }
} finally {
    $zip.Dispose()
}

$zip = [System.IO.Compression.ZipFile]::OpenRead($filterPath)
try {
    $checker = $zip.Entries | Where-Object { $_.FullName -eq "assets/safety_checker.mnn" }
    if (-not $checker) { throw "assets/safety_checker.mnn missing from $filterName" }
    Extract-Entry $filterPath $checker (Join-Path $assetsDir "safety_checker.mnn") ([ref]$count)
} finally {
    $zip.Dispose()
}

$qnnCount = (Get-ChildItem -LiteralPath (Join-Path $assetsDir "qnnlibs") -Filter "*.so" -File | Measure-Object).Count
$ditCount = (Get-ChildItem -LiteralPath (Join-Path $assetsDir "ditlibs") -Filter "*.so" -File | Measure-Object).Count
$jniCount = (Get-ChildItem -LiteralPath $jniDir -Filter "*.so" -File | Measure-Object).Count
Write-Output "[payload] hydrated $count files: jniLibs=$jniCount qnnlibs=$qnnCount ditlibs=$ditCount safety_checker.mnn + QNN licenses"
Write-Output "[payload] these paths are git-ignored; never commit the binaries. Build with: ./gradlew assembleBasicRelease assembleFilterRelease"
