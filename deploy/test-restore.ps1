# Restores the newest UMS backup (or -Zip) into a separate database and compares it with the live one.
# The live ums database is only read. Needs the MySQL root password in DB_PASSWORD.
#   powershell -ExecutionPolicy Bypass -File deploy\test-restore.ps1
param(
    [string]$Zip,
    [string]$BackupDir = (Join-Path $env:USERPROFILE 'ums-backups'),
    [string]$MySqlBin = 'C:\Program Files\MySQL\MySQL Server 8.0\bin',
    [switch]$Keep
)
$ErrorActionPreference = 'Stop'
$db = 'ums_restore_test'
$mysql = Join-Path $MySqlBin 'mysql.exe'
if (-not $Zip) { $Zip = (Get-ChildItem $BackupDir -Filter 'ums-*.sql.zip' | Sort-Object Name | Select-Object -Last 1).FullName }
if (-not $Zip) { throw "No backup in $BackupDir" }
$env:MYSQL_PWD = [Environment]::GetEnvironmentVariable('DB_PASSWORD', 'User')
if (-not $env:MYSQL_PWD) { throw 'DB_PASSWORD (MySQL root) is not set.' }
$tmp = Join-Path $env:TEMP ('ums-restore-' + [guid]::NewGuid())
function Invoke-Sql([string[]]$Arguments) {
    $out = & $mysql --user=root --host=localhost --default-character-set=utf8mb4 -N @Arguments
    if ($LASTEXITCODE -ne 0) { throw 'mysql failed' }
    $out
}
try {
    Expand-Archive $Zip $tmp
    $sql = (Get-ChildItem $tmp -Filter *.sql).FullName -replace '\\', '/'
    Invoke-Sql @('-e', "DROP DATABASE IF EXISTS $db; CREATE DATABASE $db CHARACTER SET utf8mb4")
    Invoke-Sql @($db, '-e', "source $sql")
    $bad = 0
    $tables = Invoke-Sql @('-e', "SELECT table_name FROM information_schema.tables WHERE table_schema='ums' AND table_type='BASE TABLE'")
    foreach ($t in $tables) {
        $live = Invoke-Sql @('-e', "CHECKSUM TABLE ums.``$t``, $db.``$t``") | ForEach-Object { ($_ -split "`t")[1] }
        if ($live[0] -ne $live[1]) { $bad++; Write-Output "DIFFERENT: $t" }
    }
    Write-Output "$Zip restored: $($tables.Count) tables, $bad different from live (changes made after the backup also show here)."
    if ($bad) { exit 1 }
} finally {
    if (-not $Keep) { & $mysql --user=root --host=localhost -e "DROP DATABASE IF EXISTS $db" }
    $env:MYSQL_PWD = $null
    if (Test-Path $tmp) { Remove-Item $tmp -Recurse -Force }
}
