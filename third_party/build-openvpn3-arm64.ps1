#requires -Version 5.1
<#
.SYNOPSIS
  Builds the pinned OpenVPN 3 Core ARM64 diagnostic library and its dependencies.

.DESCRIPTION
  Step 26B-3B-2. Acquires commit/tag-addressed source archives from official
  GitHub endpoints, verifies their SHA-256 hashes, builds lz4 and jsoncpp for
  arm64-v8a, then compiles OpenVPN 3 Core 3.11.8 with the already-built mbed TLS
  3.6.7 into libtahmidx_openvpn3.so.

  The library exposes only diagnostic JNI functions (version and offline
  eval_config). It contains no VpnService, TUN, route, DNS or connect logic and
  is not part of the Android app build.

  All sources, build trees and installs are git-ignored under
  android/third_party. Only this script, CMakeLists.txt, the JNI source,
  manifest.json, README.md and .gitignore are tracked.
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
$downloads = Join-Path $root 'downloads'
$srcRoot = Join-Path $root 'src'
$buildRoot = Join-Path $root 'build'
$installRoot = Join-Path $root 'install'

foreach ($dir in $downloads, $srcRoot, $buildRoot, $installRoot) {
    New-Item -ItemType Directory -Force -Path $dir | Out-Null
}

foreach ($tool in @($CmakePath, $NinjaPath)) {
    if (-not (Test-Path -LiteralPath $tool)) { throw "Required tool not found: $tool" }
}
$toolchain = Join-Path $NdkRoot 'build\cmake\android.toolchain.cmake'
if (-not (Test-Path -LiteralPath $toolchain)) { throw "NDK toolchain not found: $toolchain" }

function Get-PinnedArchive {
    param(
        [string]$Name,
        [string]$Url,
        [string]$Sha256,
        [string]$ExtractDir
    )

    $archive = Join-Path $downloads "$Name.tar.gz"
    if (-not (Test-Path -LiteralPath $archive)) {
        Write-Host "Downloading $Url"
        Invoke-WebRequest -Uri $Url -OutFile $archive -UseBasicParsing -TimeoutSec 300
    }

    $actual = (Get-FileHash -LiteralPath $archive -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($actual -ne $Sha256) {
        throw "SHA-256 mismatch for $Name. expected=$Sha256 actual=$actual"
    }
    Write-Host "SHA-256 verified: $Name ($actual)"

    if (-not (Test-Path -LiteralPath (Join-Path $srcRoot $ExtractDir))) {
        Push-Location $srcRoot
        try {
            & $CmakePath -E tar xzf $archive
            if ($LASTEXITCODE -ne 0) { throw "Extraction failed for $Name" }
        }
        finally {
            Pop-Location
        }
    }
}

# Pinned archives. OpenVPN and lz4/jsoncpp URLs are commit/tag-addressed;
# the asio hash matches the checksum published in OpenVPN's deps/lib-versions.
Get-PinnedArchive -Name 'openvpn3-4f3bdef' `
    -Url 'https://codeload.github.com/OpenVPN/openvpn3/tar.gz/4f3bdef73245d4ee9e8216c5d65baccc9568f6ef' `
    -Sha256 '522faf3f7485117423a9c398606062105c4453c11d4d5ebab45e7c209cc3a9ef' `
    -ExtractDir 'openvpn3-4f3bdef73245d4ee9e8216c5d65baccc9568f6ef'

Get-PinnedArchive -Name 'asio-1.24.0' `
    -Url 'https://codeload.github.com/chriskohlhoff/asio/tar.gz/asio-1-24-0' `
    -Sha256 'cbcaaba0f66722787b1a7c33afe1befb3a012b5af3ad7da7ff0f6b8c9b7a8a5b' `
    -ExtractDir 'asio-asio-1-24-0'

Get-PinnedArchive -Name 'lz4-1.10.0' `
    -Url 'https://codeload.github.com/lz4/lz4/tar.gz/v1.10.0' `
    -Sha256 '537512904744b35e232912055ccf8ec66d768639ff3abe5788d90d792ec5f48b' `
    -ExtractDir 'lz4-1.10.0'

Get-PinnedArchive -Name 'jsoncpp-1.9.8' `
    -Url 'https://codeload.github.com/open-source-parsers/jsoncpp/tar.gz/1.9.8' `
    -Sha256 '51828cf3574281d2b79ec2a1c56a9e4c20cc1103711321ea96384cffb8d2d904' `
    -ExtractDir 'jsoncpp-1.9.8'

# Apply tracked patches to the pinned upstream source. MPL-2.0 permits
# modification; each patch is documented in openvpn3/README.md. Patching is
# idempotent so incremental rebuilds on the same tree are safe.
$git = Get-Command git -ErrorAction SilentlyContinue
if (-not $git) { throw 'git is required to apply the tracked source patches' }
$patchDir = Join-Path $root 'openvpn3\patches'
$openvpnSource = Join-Path $srcRoot 'openvpn3-4f3bdef73245d4ee9e8216c5d65baccc9568f6ef'
foreach ($patch in Get-ChildItem -Path $patchDir -Filter *.patch -File -ErrorAction SilentlyContinue | Sort-Object Name) {
    Push-Location $openvpnSource
    try {
        & $git.Source -c core.autocrlf=false apply --check --reverse -p1 $patch.FullName 2>$null
        if ($LASTEXITCODE -eq 0) {
            Write-Host "Patch already applied: $($patch.Name)"
            continue
        }
        & $git.Source -c core.autocrlf=false apply --check -p1 $patch.FullName
        if ($LASTEXITCODE -ne 0) { throw "Patch does not apply cleanly: $($patch.Name)" }
        & $git.Source -c core.autocrlf=false apply -p1 $patch.FullName
        if ($LASTEXITCODE -ne 0) { throw "Failed to apply patch: $($patch.Name)" }
        Write-Host "Applied patch: $($patch.Name)"
    }
    finally {
        Pop-Location
    }
}

$mbedtlsPrefix = Join-Path $installRoot "mbedtls-3.6.7\$Abi"
if (-not (Test-Path -LiteralPath (Join-Path $mbedtlsPrefix 'lib\libmbedtls.a'))) {
    Write-Host 'mbed TLS 3.6.7 install missing; running build-mbedtls-arm64.ps1'
    & (Join-Path $root 'build-mbedtls-arm64.ps1') -NdkRoot $NdkRoot -CmakePath $CmakePath -NinjaPath $NinjaPath -Abi $Abi -AndroidPlatform $AndroidPlatform
    if ($LASTEXITCODE -ne 0) { throw 'mbed TLS build failed' }
}

function Invoke-CMakeBuild {
    param(
        [string]$SourceDir,
        [string]$BuildDir,
        [string]$InstallPrefix,
        [string[]]$ExtraArgs
    )

    & $CmakePath -S $SourceDir -B $BuildDir -G Ninja `
        "-DCMAKE_TOOLCHAIN_FILE=$toolchain" `
        "-DANDROID_ABI=$Abi" `
        "-DANDROID_PLATFORM=$AndroidPlatform" `
        "-DANDROID_STL=c++_static" `
        "-DCMAKE_BUILD_TYPE=Release" `
        "-DCMAKE_INSTALL_PREFIX=$InstallPrefix" `
        "-DCMAKE_MAKE_PROGRAM=$NinjaPath" `
        "-DCMAKE_C_FLAGS=-ffile-prefix-map=$(($root -replace '\\','/'))=/build" `
        "-DCMAKE_CXX_FLAGS=-ffile-prefix-map=$(($root -replace '\\','/'))=/build" `
        @ExtraArgs
    if ($LASTEXITCODE -ne 0) { throw "CMake configure failed: $SourceDir" }

    & $CmakePath --build $BuildDir --target install --parallel
    if ($LASTEXITCODE -ne 0) { throw "CMake build failed: $SourceDir" }
}

Invoke-CMakeBuild `
    -SourceDir (Join-Path $srcRoot 'lz4-1.10.0\build\cmake') `
    -BuildDir (Join-Path $buildRoot "lz4-1.10.0-$Abi") `
    -InstallPrefix (Join-Path $installRoot "lz4-1.10.0\$Abi") `
    -ExtraArgs @('-DBUILD_SHARED_LIBS=OFF', '-DLZ4_BUILD_CLI=OFF')

Invoke-CMakeBuild `
    -SourceDir (Join-Path $srcRoot 'jsoncpp-1.9.8') `
    -BuildDir (Join-Path $buildRoot "jsoncpp-1.9.8-$Abi") `
    -InstallPrefix (Join-Path $installRoot "jsoncpp-1.9.8\$Abi") `
    -ExtraArgs @(
        '-DBUILD_SHARED_LIBS=OFF',
        '-DJSONCPP_WITH_TESTS=OFF',
        '-DJSONCPP_WITH_POST_BUILD_UNITTEST=OFF'
    )

# OpenVPN project: configure once, then build in place.
& $CmakePath -S (Join-Path $root 'openvpn3') -B (Join-Path $buildRoot "openvpn3-$Abi") -G Ninja `
    "-DCMAKE_TOOLCHAIN_FILE=$toolchain" `
    "-DANDROID_ABI=$Abi" `
    "-DANDROID_PLATFORM=$AndroidPlatform" `
    "-DANDROID_STL=c++_static" `
    "-DCMAKE_BUILD_TYPE=Release" `
    "-DCMAKE_MAKE_PROGRAM=$NinjaPath"
if ($LASTEXITCODE -ne 0) { throw 'OpenVPN 3 Core configure failed' }

& $CmakePath --build (Join-Path $buildRoot "openvpn3-$Abi") --parallel
if ($LASTEXITCODE -ne 0) { throw 'OpenVPN 3 Core build failed' }

$library = Join-Path $buildRoot "openvpn3-$Abi\libtahmidx_openvpn3.so"
if (-not (Test-Path -LiteralPath $library)) { throw "Missing output: $library" }

Write-Host "OpenVPN 3 Core 3.11.8 built for $Abi"
Write-Host ("Library: {0} ({1:N0} bytes)" -f $library, (Get-Item $library).Length)
