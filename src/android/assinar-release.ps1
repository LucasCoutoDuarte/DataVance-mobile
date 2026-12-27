# Signs the release APK. The first time, it also creates the key.
# The password is asked by keytool and apksigner; it is never written to a file.
param(
    [string]$Chave = "$env:USERPROFILE\DataVance-chave\datavance-release.jks",
    [string]$Saida = "",
    [string]$SenhaEnv = ""        # name of an environment variable with the password, for automated use
)
$ErrorActionPreference = "Stop"

$jbr = "C:\Program Files\Android\Android Studio\jbr"
if (-not $env:JAVA_HOME) { $env:JAVA_HOME = $jbr }
$keytool = Join-Path $env:JAVA_HOME "bin\keytool.exe"
if (-not (Test-Path $keytool)) { throw "Java nao encontrado em $env:JAVA_HOME." }

$sdk = $env:ANDROID_HOME
$props = Join-Path $PSScriptRoot "local.properties"
if (Test-Path $props) {
    $line = Get-Content $props | Where-Object { $_ -match '^sdk\.dir=' } | Select-Object -First 1
    if ($line) { $sdk = ($line -replace '^sdk\.dir=', '') -replace '\\:', ':' -replace '\\\\', '\' }
}
$tools = Get-ChildItem (Join-Path $sdk "build-tools") -Directory | Sort-Object { [version]($_.Name -replace '-.*', '') } | Select-Object -Last 1
$apksigner = Join-Path $tools.FullName "apksigner.bat"

$unsigned = Join-Path $PSScriptRoot "app\build\outputs\apk\release\app-release-unsigned.apk"
if (-not (Test-Path $unsigned)) { throw "Gere o APK antes: .\gradlew.bat assembleRelease" }

if (-not $Saida) {
    $version = (Select-String -Path (Join-Path $PSScriptRoot "app\build.gradle.kts") -Pattern 'versionName = "(.+?)"').Matches[0].Groups[1].Value
    $Saida = Join-Path $PSScriptRoot "..\..\bin\DataVance-Mobile-$version.apk"
}
$Saida = [IO.Path]::GetFullPath($Saida)

if (-not (Test-Path $Chave)) {
    New-Item -ItemType Directory -Force (Split-Path $Chave) | Out-Null
    Write-Host "Criando a chave em $Chave"
    Write-Host "Escolha uma senha com 6 caracteres ou mais. Ela nao aparece enquanto voce digita."
    $pass = @()
    if ($SenhaEnv) { $pass = @("-storepass:env", $SenhaEnv) }
    & $keytool -genkeypair -keystore $Chave -storetype PKCS12 -alias datavance -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=DataVance" @pass
    if ($LASTEXITCODE -ne 0) { throw "A chave nao foi criada." }
}

Write-Host "Assinando. Digite a senha da chave quando for pedida."
$pass = @()
if ($SenhaEnv) { $pass = @("--ks-pass", "env:$SenhaEnv") }
& $apksigner sign --ks $Chave --ks-key-alias datavance @pass --v4-signing-enabled false --out $Saida $unsigned
if ($LASTEXITCODE -ne 0) { throw "O APK nao foi assinado." }

$certs = & $apksigner verify --print-certs $Saida
if ($LASTEXITCODE -ne 0) { throw "A assinatura nao confere." }
$sha1 = ($certs | Select-String 'certificate SHA-1 digest: ([0-9a-f]{40})').Matches[0].Groups[1].Value
Write-Host ""
Write-Host "APK pronto: $Saida"
Write-Host ("SHA-1 para o Google Cloud: " + (($sha1.ToUpper() -replace '(..)(?!$)', '$1:')))
Write-Host "Guarde uma copia de $Chave e da senha: sem elas nao da para atualizar o app."
