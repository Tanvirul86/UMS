# Starts UMS for live use over HTTPS: https://<HostName>:8443/ums
#   powershell -ExecutionPolicy Bypass -File deploy\start-prod.ps1 -HostName ums.local -Build
# The first run makes a self-signed certificate. For a real one, put its PKCS12 file at UMS_SSL_KEYSTORE
# and its password in UMS_SSL_PASSWORD (user environment variables).
param([string]$HostName = $env:COMPUTERNAME, [switch]$Build)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot
function Get-UserVar([string]$Name) { [Environment]::GetEnvironmentVariable($Name, 'User') }

if (-not (Get-UserVar 'UMS_SSL_KEYSTORE')) {
    $dir = Join-Path $env:USERPROFILE 'ums-ssl'
    New-Item -ItemType Directory -Force $dir | Out-Null
    $store = Join-Path $dir 'ums.p12'
    if (Test-Path $store) { throw "$store exists but UMS_SSL_KEYSTORE is not set." }
    $pw = [guid]::NewGuid().ToString('N')
    $ip = @(Get-NetIPAddress -AddressFamily IPv4 | Where-Object { $_.IPAddress -notlike '169.254.*' } | ForEach-Object { "ip:$($_.IPAddress)" })
    $san = (@("dns:$HostName", 'dns:localhost') + $ip | Select-Object -Unique) -join ','
    $ErrorActionPreference = 'Continue'
    keytool -genkeypair -alias ums -keyalg RSA -keysize 2048 -validity 825 -storetype PKCS12 -keystore $store -storepass $pw -dname "CN=$HostName" -ext "SAN=$san"
    if ($LASTEXITCODE -ne 0) { throw 'keytool failed' }
    $ErrorActionPreference = 'Stop'
    [Environment]::SetEnvironmentVariable('UMS_SSL_PASSWORD', $pw, 'User')
    [Environment]::SetEnvironmentVariable('UMS_SSL_KEYSTORE', $store, 'User')
}
foreach ($n in 'UMS_DB_PASSWORD', 'UMS_SSL_KEYSTORE', 'UMS_SSL_PASSWORD') { Set-Item "env:$n" (Get-UserVar $n) }
$env:SPRING_PROFILES_ACTIVE = 'prod'

$war = Join-Path $root 'target\ums.war'
if ($Build -or -not (Test-Path $war)) {
    mvn -B -q -f (Join-Path $root 'pom.xml') package
    if ($LASTEXITCODE -ne 0) { throw 'Build failed' }
}
Write-Output "https://${HostName}:8443/ums"
java -jar $war
