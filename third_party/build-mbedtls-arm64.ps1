#requires -Version 5.1
<#
.SYNOPSIS
  Acquires, verifies and cross-builds mbed TLS 3.6.7 for Android arm64-v8a.

.DESCRIPTION
  Step 26B-3B-1 dependency foundation. Downloads the official mbed TLS 3.6.7
  release archive, verifies its published SHA-256, extracts it with CMake's
  built-in archive support (Windows tar has no bzip2 backend), then configures
  and installs static libraries with the pinned NDK/CMake toolchain.

  Sources, build trees and installs are git-ignored. This script and
  manifest.json are the committed, reproducible definition.

.NOTES
  Requires: Android NDK 27.0.12077973, SDK CMake 3.22.1, Ninja 1.10.2.
  No Perl, MSYS2, pkg-config or Python is required.
#>
[CmdletBinding()]
param(
    [string]$NdkRoot = 'C:\Android\Sdk\ndk\27.0.12077973',
    [string]$CmakePath = 'C:\Android\Sdk\cmake\3.22.1\bin\cmake.exe',
    [string]$NinjaPath = 'C:\Android\Sdk\cmake\3.22.1\bin\ninja.exe',
    [string]$Abi = 'arm64-v8a',
    [string]$AndroidPlatform = 'android-26'
)

$ErrorActionPreference = 'Stop'

$root = $PSScriptRoot
$version = '3.6.7'
$expectedSha256 = 'a7e8bcbec0e6f761b4af24f25677626b35f762f68eef79c08677a363212d11f6'
$archiveUrl = "https://github.com/Mbed-TLS/mbedtls/releases/download/mbedtls-$version/mbedtls-$version.tar.bz2"

$archive = Join-Path $root "downloads\mbedtls-$version.tar.bz2"
$source = Join-Path $root "src\mbedtls-$version"
$build = Join-Path $root "build\mbedtls-$version-$Abi"
$install = Join-Path $root "install\mbedtls-$version\$Abi"

foreach ($dir in 'downloads', 'src', 'build', 'install') {
    New-Item -ItemType Directory -Force -Path (Join-Path $root $dir) | Out-Null
}

foreach ($tool in @($CmakePath, $NinjaPath)) {
    if (-not (Test-Path -LiteralPath $tool)) { throw "Required tool not found: $tool" }
}
$ndkToolchain = Join-Path $NdkRoot 'build\cmake\android.toolchain.cmake'
if (-not (Test-Path -LiteralPath $ndkToolchain)) { throw "NDK toolchain not found: $ndkToolchain" }

if (-not (Test-Path -LiteralPath $archive)) {
    Write-Host "Downloading $archiveUrl"
    Invoke-WebRequest -Uri $archiveUrl -OutFile $archive -UseBasicParsing -TimeoutSec 300
}

$actualSha256 = (Get-FileHash -LiteralPath $archive -Algorithm SHA256).Hash.ToLowerInvariant()
if ($actualSha256 -ne $expectedSha256) {
    throw "mbed TLS archive SHA-256 mismatch. expected=$expectedSha256 actual=$actualSha256"
}
Write-Host "SHA-256 verified: $actualSha256"

$versionHeader = Join-Path $source 'include\mbedtls\build_info.h'
if (-not (Test-Path -LiteralPath $versionHeader)) {
    Push-Location (Join-Path $root 'src')
    try {
        & $CmakePath -E tar xjf $archive
        if ($LASTEXITCODE -ne 0) { throw 'CMake archive extraction failed' }
    }
    finally {
        Pop-Location
    }
}

$headerText = Get-Content -LiteralPath $versionHeader -Raw
$versionPattern = 'MBEDTLS_VERSION_STRING\s+"' + [regex]::Escape($version) + '"'
if ($headerText -notmatch $versionPattern) {
    throw "Extracted source is not mbed TLS $version"
}

& $CmakePath -S $source -B $build -G Ninja `
    "-DCMAKE_TOOLCHAIN_FILE=$ndkToolchain" `
    "-DANDROID_ABI=$Abi" `
    "-DANDROID_PLATFORM=$AndroidPlatform" `
    "-DCMAKE_BUILD_TYPE=Release" `
    "-DENABLE_TESTING=Off" `
    "-DENABLE_PROGRAMS=Off" `
    "-DCMAKE_INSTALL_PREFIX=$install" `
    "-DCMAKE_MAKE_PROGRAM=$NinjaPath" `
    "-DCMAKE_C_FLAGS=-ffile-prefix-map=$(($root -replace '\\','/'))=/build"
if ($LASTEXITCODE -ne 0) { throw 'CMake configure failed' }

& $CmakePath --build $build --target install --parallel
if ($LASTEXITCODE -ne 0) { throw 'CMake build failed' }

foreach ($lib in 'libmbedcrypto.a', 'libmbedx509.a', 'libmbedtls.a') {
    $path = Join-Path $install "lib\$lib"
    if (-not (Test-Path -LiteralPath $path)) { throw "Missing build output: $path" }
}

Write-Host "mbed TLS $version built for $Abi"
Write-Host "Install prefix: $install"
