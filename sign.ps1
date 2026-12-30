# Run after assembleRelease, from the project root.
$ErrorActionPreference='Stop'
$tools=Join-Path $PSScriptRoot '.tools'
$sdk=if($env:ANDROID_HOME){$env:ANDROID_HOME}else{Join-Path $tools 'sdk'}
$bin=Join-Path $sdk 'build-tools\35.0.0'
$key=Join-Path $tools 'jiwen.jks'
$secret=Join-Path $tools 'jiwen.pass'
$unsigned=Join-Path $PSScriptRoot 'app\build\outputs\apk\release\app-release-unsigned.apk'
if(!(Test-Path -LiteralPath $unsigned)){ throw 'Build assembleRelease first.' }
New-Item -ItemType Directory -Force -Path $tools | Out-Null
if(!(Test-Path -LiteralPath $key)){
    if(Test-Path -LiteralPath $secret){throw 'Signing key missing. Restore key before continuing.'}
    $random=New-Object byte[] 32
    $rng=[System.Security.Cryptography.RandomNumberGenerator]::Create()
    $rng.GetBytes($random)
    $rng.Dispose()
    [IO.File]::WriteAllText($secret,[Convert]::ToBase64String($random),[Text.Encoding]::ASCII)
    & keytool.exe -genkeypair -keystore $key -storetype PKCS12 -storepass:file $secret -alias jiwen -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=Jiwen Android'
    if($LASTEXITCODE -ne 0){throw 'Key generation failed'}
}
$apk=Join-Path $PSScriptRoot 'Jiwen-1.1.0.apk'
& "$bin\apksigner.bat" sign --ks $key --ks-key-alias jiwen --ks-pass "file:$secret" --out $apk $unsigned
if($LASTEXITCODE -ne 0){throw 'Signing failed'}
& "$bin\apksigner.bat" verify --verbose --print-certs $apk
if($LASTEXITCODE -ne 0){throw 'Signature invalid'}
& "$bin\zipalign.exe" -c -P 16 4 $apk
if($LASTEXITCODE -ne 0){throw 'Alignment invalid'}
Get-FileHash -Algorithm SHA256 $apk | Format-List
