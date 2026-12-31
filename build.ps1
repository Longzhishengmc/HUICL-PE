$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $root

$sdk = 'C:\Program Files (x86)\Android\android-sdk'
$bt = Join-Path $sdk 'build-tools\36.0.0'
$androidJar = Join-Path $sdk 'platforms\android-35\android.jar'
$jdk = 'C:\Program Files\Android\openjdk\jdk-21.0.8\bin'
$python = 'C:\Users\mc524\AppData\Roaming\dsh-desktop\harness\dsh-runtimes\dsh-primary-runtime\dependencies\python\python.exe'

$build = Join-Path $root 'build'
if (Test-Path $build) { Remove-Item $build -Recurse -Force }
New-Item -ItemType Directory $build, "$build\gen", "$build\classes", "$build\dex" | Out-Null

& "$bt\aapt2.exe" compile --dir src\main\res -o "$build\res.zip"
if ($LASTEXITCODE -ne 0) { throw 'aapt2 compile failed' }

& "$bt\aapt2.exe" link -o "$build\base.apk" -I $androidJar --manifest src\main\AndroidManifest.xml -A src\main\assets "$build\res.zip" --java "$build\gen" --min-sdk-version 26 --target-sdk-version 34
if ($LASTEXITCODE -ne 0) { throw 'aapt2 link failed' }

$javaFiles = @()
$javaFiles += Get-ChildItem -Recurse "$build\gen" -Filter *.java | ForEach-Object { $_.FullName }
$javaFiles += Get-ChildItem -Recurse src\main\java -Filter *.java | ForEach-Object { $_.FullName }

& "$jdk\javac.exe" -encoding UTF-8 -source 8 -target 8 -nowarn -bootclasspath $androidJar -classpath $androidJar -d "$build\classes" @javaFiles
if ($LASTEXITCODE -ne 0) { throw 'javac failed' }

$classFiles = Get-ChildItem -Recurse "$build\classes" -Filter *.class | ForEach-Object { $_.FullName }
& "$bt\d8.bat" --release --min-api 26 --lib $androidJar --output "$build\dex" @classFiles
if ($LASTEXITCODE -ne 0) { throw 'd8 failed' }

& $python tools\PackDex.py "$build\base.apk" "$build\dex" "$build\withdex.apk" src\main\jniLibs
if ($LASTEXITCODE -ne 0) { throw 'pack dex failed' }

& "$bt\zipalign.exe" -f 4 "$build\withdex.apk" "$build\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw 'zipalign failed' }

if (-not (Test-Path 'keystore\huicl.jks')) {
    New-Item -ItemType Directory keystore | Out-Null
    & "$jdk\keytool.exe" -genkeypair -keystore keystore\huicl.jks -storepass huiclpe123 -keypass huiclpe123 -alias huicl -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=HUICL PE, OU=HUICL, O=Longzhisheng, L=CN, C=CN"
    if ($LASTEXITCODE -ne 0) { throw 'keytool failed' }
}

& "$bt\apksigner.bat" sign --ks keystore\huicl.jks --ks-pass pass:huiclpe123 --key-pass pass:huiclpe123 --ks-key-alias huicl --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true --out HUICL-PE.apk "$build\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw 'apksigner failed' }

& "$bt\apksigner.bat" verify --verbose HUICL-PE.apk
if ($LASTEXITCODE -ne 0) { throw 'apksigner verify failed' }

Get-Item HUICL-PE.apk | Select-Object Length, LastWriteTime | Format-List | Out-String
