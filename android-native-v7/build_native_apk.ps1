$ErrorActionPreference = "Continue"

$projDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$rootDir = Split-Path -Parent $projDir
$sdk     = Join-Path $rootDir "tools\android-sdk"
$jdk     = "C:\Program Files\Eclipse Adoptium\jdk-17.0.17.10-hotspot\bin"
$bt      = Join-Path $sdk "build-tools\34.0.0"
$androidJar = Join-Path $sdk "platforms\android-34\android.jar"

$aapt2     = Join-Path $bt "aapt2.exe"
$d8        = Join-Path $bt "d8.bat"
$zipalign  = Join-Path $bt "zipalign.exe"
$apksigner = Join-Path $bt "apksigner.bat"
$javac     = Join-Path $jdk "javac.exe"
$keytool   = Join-Path $jdk "keytool.exe"

foreach ($req in @($androidJar, $aapt2, $d8, $zipalign, $apksigner, $javac)) {
    if (!(Test-Path $req)) { throw "Missing build tool: $req" }
}

$env:JAVA_HOME = Split-Path -Parent $jdk
$env:PATH = "$jdk;$env:PATH"

$buildDir = Join-Path $projDir "apk_build"
if (Test-Path $buildDir) { Remove-Item $buildDir -Recurse -Force }
$resComp = Join-Path $buildDir "res_compiled"
$genDir  = Join-Path $buildDir "gen"
$objDir  = Join-Path $buildDir "obj"
$binDir  = Join-Path $buildDir "bin"
New-Item -ItemType Directory -Force -Path $resComp, $genDir, $objDir, $binDir | Out-Null

Write-Host "[1/6] Compiling Android resources (aapt2 compile)..."
$resZip = Join-Path $resComp "res.zip"
& $aapt2 compile --dir (Join-Path $projDir "res") -o $resZip
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile failed" }

Write-Host "[2/6] Linking resources, AndroidManifest & assets/fonts (aapt2 link)..."
$unalignedApk = Join-Path $binDir "unaligned.apk"
& $aapt2 link -I $androidJar `
    --manifest (Join-Path $projDir "AndroidManifest.xml") `
    -A (Join-Path $projDir "assets") `
    --java $genDir `
    -o $unalignedApk `
    $resZip
if ($LASTEXITCODE -ne 0) { throw "aapt2 link failed" }

Write-Host "[3/6] Compiling 100% Pure Native Java sources (javac)..."
$javaFiles = @(Get-ChildItem (Join-Path $projDir "src") -Recurse -Filter "*.java" | Where-Object { $_.Name -ne "R.java" } | Select-Object -ExpandProperty FullName)
$genR = Get-ChildItem $genDir -Recurse -Filter "R.java" | Select-Object -ExpandProperty FullName
$allJava = $javaFiles + $genR
$srcList = Join-Path $buildDir "sources.txt"
[IO.File]::WriteAllLines($srcList, $allJava)

& $javac -encoding UTF-8 -source 11 -target 11 -classpath $androidJar -d $objDir "@$srcList"
if ($LASTEXITCODE -ne 0) { throw "javac compilation failed" }

Write-Host "[4/6] Translating bytecode to Android DEX (d8 --min-api 26)..."
$jarTool = Join-Path (Split-Path $javac) "jar.exe"
$classesJar = Join-Path $binDir "classes.jar"
& $jarTool cf $classesJar -C $objDir .
if ($LASTEXITCODE -ne 0) { throw "jar packaging failed" }
& $d8 --min-api 26 --lib $androidJar --output $binDir $classesJar
if ($LASTEXITCODE -ne 0) { throw "d8 failed" }

Write-Host "[5/6] Packaging classes.dex & aligning APK (zipalign)..."
$dexPath = Join-Path $binDir "classes.dex"
python -c "
import zipfile, sys
with zipfile.ZipFile(sys.argv[1], 'a', compression=zipfile.ZIP_DEFLATED) as zf:
    zf.write(sys.argv[2], 'classes.dex')
" $unalignedApk $dexPath
if ($LASTEXITCODE -ne 0) { throw "Adding classes.dex failed" }

$alignedApk = Join-Path $binDir "aligned.apk"
& $zipalign -f -p 4 $unalignedApk $alignedApk
if ($LASTEXITCODE -ne 0) { throw "zipalign failed" }

Write-Host "[6/6] Signing & verifying installable APK (apksigner)..."
$ks = Join-Path $projDir "kineplot-v7.keystore"
if (!(Test-Path $ks)) {
    & $keytool -genkeypair -v -keystore $ks -storepass kineplot2026 -keypass kineplot2026 `
        -alias kineplot -keyalg RSA -keysize 2048 -validity 10000 `
        -dname "CN=KinePlot Studio, OU=Mobile, O=Favorite World, L=India, S=IN, C=IN" 2>&1 | Out-Null
}

$manifestTxt = Get-Content (Join-Path $projDir "AndroidManifest.xml") -Raw
$ver = if ($manifestTxt -match 'versionName="([^"]+)"') { $Matches[1] } else { "7.1.0" }
$finalApk = Join-Path $rootDir "KinePlot-Native-v$ver.apk"
& $apksigner sign --ks $ks --ks-key-alias kineplot --ks-pass pass:kineplot2026 --key-pass pass:kineplot2026 --out $finalApk $alignedApk
if ($LASTEXITCODE -ne 0) { throw "apksigner sign failed" }

& $apksigner verify --verbose $finalApk | Select-Object -First 8
$sz = [Math]::Round((Get-Item $finalApk).Length / 1KB, 1)
Write-Host ""
Write-Host "SUCCESS! Built 100% Pure Native Android APK: $finalApk ($sz KB)"
