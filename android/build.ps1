$ErrorActionPreference = 'Continue'

$root = 'C:\Users\LIWEN\YueChenBuild'
$jdk  = Join-Path $root 'jdk\jdk-17.0.21.1+2'
$env:JAVA_HOME = $jdk
$env:PATH = (Join-Path $jdk 'bin') + ';' + $env:PATH
$sdk  = Join-Path $root 'sdk'
$bt   = Join-Path $sdk 'build-tools\34.0.0'
$jar  = Join-Path $sdk 'platforms\android-34\android.jar'
$app  = Join-Path $root 'app'
$out  = Join-Path $root 'out'
$ks   = Join-Path $root 'yuechen.jks'
$ksPass = 'YueChen2026'

Remove-Item -LiteralPath $out -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Path $out -Force | Out-Null
New-Item -ItemType Directory -Path (Join-Path $out 'gen') -Force | Out-Null
New-Item -ItemType Directory -Path (Join-Path $out 'classes') -Force | Out-Null
New-Item -ItemType Directory -Path (Join-Path $out 'dex') -Force | Out-Null

# 1) 编译资源
& "$bt\aapt2.exe" compile --dir (Join-Path $app 'res') -o (Join-Path $out 'res.zip')
if ($LASTEXITCODE -ne 0) { throw 'aapt2 compile failed' }

# 2) 链接资源 + 打包 assets，生成未签名的 base.apk 和 R.java
& "$bt\aapt2.exe" link -o (Join-Path $out 'base.apk') `
    -I $jar `
    --manifest (Join-Path $app 'AndroidManifest.xml') `
    -A (Join-Path $app 'assets') `
    --java (Join-Path $out 'gen') `
    --min-sdk-version 23 --target-sdk-version 34 `
    --version-code 2 --version-name 1.1 `
    (Join-Path $out 'res.zip')
if ($LASTEXITCODE -ne 0) { throw 'aapt2 link failed' }

# 3) 编译 Java
$srcs = @(Get-ChildItem -Path (Join-Path $app 'java') -Recurse -Filter *.java | ForEach-Object { $_.FullName })
$srcs += @(Get-ChildItem -Path (Join-Path $out 'gen') -Recurse -Filter *.java | ForEach-Object { $_.FullName })
& "$jdk\bin\javac.exe" -encoding UTF-8 -nowarn -source 8 -target 8 -bootclasspath $jar -d (Join-Path $out 'classes') $srcs 2>&1 | Out-String | Write-Output
if ($LASTEXITCODE -ne 0) { throw 'javac failed' }

# 4) dex
$classes = @(Get-ChildItem -Path (Join-Path $out 'classes') -Recurse -Filter *.class | ForEach-Object { $_.FullName })
& "$bt\d8.bat" --lib $jar --min-api 23 --output (Join-Path $out 'dex') $classes 2>&1 | Out-String | Write-Output
if (-not (Test-Path (Join-Path $out 'dex\classes.dex'))) { throw 'd8 failed' }

# 5) 把 classes.dex 塞进 apk
Add-Type -AssemblyName System.IO.Compression.FileSystem
$apkPath = Join-Path $out 'unsigned.apk'
Copy-Item -LiteralPath (Join-Path $out 'base.apk') -Destination $apkPath -Force
$zip = [System.IO.Compression.ZipFile]::Open($apkPath, 'Update')
$entry = $zip.GetEntry('classes.dex')
if ($entry) { $entry.Delete() }
$new = $zip.CreateEntry('classes.dex', [System.IO.Compression.CompressionLevel]::Optimal)
$in  = [System.IO.File]::OpenRead((Join-Path $out 'dex\classes.dex'))
$os  = $new.Open()
$in.CopyTo($os)
$os.Close(); $in.Close(); $zip.Dispose()

# 6) 对齐
& "$bt\zipalign.exe" -f -p 4 $apkPath (Join-Path $out 'aligned.apk')
if ($LASTEXITCODE -ne 0) { throw 'zipalign failed' }

# 7) 生成签名证书（仅首次）
if (-not (Test-Path -LiteralPath $ks)) {
    & "$jdk\bin\keytool.exe" -genkeypair -v -keystore $ks -alias yuechen `
        -keyalg RSA -keysize 2048 -validity 10950 `
        -storepass $ksPass -keypass $ksPass `
        -dname 'CN=YueChen Auto, OU=Training, O=YueChen, L=Chengde, ST=Hebei, C=CN' *> (Join-Path $out 'keytool.log')
    if ($LASTEXITCODE -ne 0) { throw 'keytool failed' }
}

# 8) 签名（v1 + v2）
$final = Join-Path $out 'YueChenQiXiu.apk'
& "$bt\apksigner.bat" sign --ks $ks --ks-key-alias yuechen `
    --ks-pass "pass:$ksPass" --key-pass "pass:$ksPass" `
    --v1-signing-enabled true --v2-signing-enabled true `
    --out $final (Join-Path $out 'aligned.apk') 2>&1 | Out-String | Write-Output
if ($LASTEXITCODE -ne 0) { throw 'apksigner failed' }

& "$bt\apksigner.bat" verify --print-certs $final 2>&1 | Out-String | Write-Output
& "$bt\aapt.exe" dump badging $final 2>&1 | Select-Object -First 6 | Out-String | Write-Output

Write-Output ('APK MB: ' + [math]::Round((Get-Item -LiteralPath $final).Length / 1MB, 2))
