$ErrorActionPreference = 'Stop'

$root = $PSScriptRoot
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { $env:ANDROID_SDK_ROOT }
if (-not $sdk) { throw 'ANDROID_HOME or ANDROID_SDK_ROOT must point to an Android SDK.' }

$buildTools = Join-Path $sdk 'build-tools\34.0.0'
$androidJar = Join-Path $sdk 'platforms\android-31\android.jar'
$out = Join-Path $root 'build'
$classes = Join-Path $out 'classes'
$dex = Join-Path $out 'dex'
$unsigned = Join-Path $out 'probe-unsigned.apk'
$aligned = Join-Path $out 'probe-aligned.apk'
$final = Join-Path $root 'CrownProbe.apk'
$keystore = Join-Path $env:USERPROFILE '.android\debug.keystore'

Remove-Item -LiteralPath $out -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $classes, $dex | Out-Null

& javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options `
    -classpath $androidJar -d $classes `
    (Join-Path $root 'src\local\crown\probe\MainActivity.java')
if ($LASTEXITCODE -ne 0) { throw 'javac failed' }

& (Join-Path $buildTools 'd8.bat') --debug --min-api 30 --lib $androidJar `
    --output $dex (Get-ChildItem -LiteralPath $classes -Filter '*.class' -Recurse |
        ForEach-Object { $_.FullName })
if ($LASTEXITCODE -ne 0) { throw 'd8 failed' }

& (Join-Path $buildTools 'aapt2.exe') link -o $unsigned `
    -I $androidJar --manifest (Join-Path $root 'AndroidManifest.xml')
if ($LASTEXITCODE -ne 0) { throw 'aapt2 link failed' }

Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::Open($unsigned, 'Update')
try {
    [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
        $zip, (Join-Path $dex 'classes.dex'), 'classes.dex') | Out-Null
} finally {
    $zip.Dispose()
}

& (Join-Path $buildTools 'zipalign.exe') -f 4 $unsigned $aligned
if ($LASTEXITCODE -ne 0) { throw 'zipalign failed' }

& (Join-Path $buildTools 'apksigner.bat') sign `
    --ks $keystore --ks-key-alias androiddebugkey `
    --ks-pass pass:android --key-pass pass:android `
    --out $final $aligned
if ($LASTEXITCODE -ne 0) { throw 'apksigner failed' }

& (Join-Path $buildTools 'apksigner.bat') verify --verbose $final
if ($LASTEXITCODE -ne 0) { throw 'apksigner verify failed' }
Get-Item -LiteralPath $final | Select-Object FullName, Length
