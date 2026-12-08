# Daily backup of the UMS database. Uses the limited ums_app account (UMS_DB_PASSWORD).
#   powershell -ExecutionPolicy Bypass -File deploy\backup-db.ps1
# Keep -BackupDir outside OneDrive and the repository: the dump holds personnel data.
param(
    [string]$BackupDir = (Join-Path $env:USERPROFILE 'ums-backups'),
    [int]$KeepDays = 30,
    [string]$MySqlBin = 'C:\Program Files\MySQL\MySQL Server 8.0\bin'
)
$ErrorActionPreference = 'Stop'
$log = Join-Path $BackupDir 'backup.log'
New-Item -ItemType Directory -Force $BackupDir | Out-Null
try {
    $pw = [Environment]::GetEnvironmentVariable('UMS_DB_PASSWORD', 'User')
    if (-not $pw) { $pw = $env:UMS_DB_PASSWORD }
    if (-not $pw) { throw 'UMS_DB_PASSWORD is not set.' }
    $env:MYSQL_PWD = $pw

    $name = 'ums-' + (Get-Date -Format 'yyyyMMdd-HHmmss')
    $sql = Join-Path $BackupDir "$name.sql"
    & (Join-Path $MySqlBin 'mysqldump.exe') --user=ums_app --host=localhost --single-transaction --triggers `
        --no-tablespaces --set-gtid-purged=OFF --default-character-set=utf8mb4 --hex-blob "--result-file=$sql" ums
    if ($LASTEXITCODE -ne 0) { throw "mysqldump failed with exit code $LASTEXITCODE" }
    # mysqldump writes this line last, so a cut-off dump is caught here
    if (-not (Get-Content $sql -Tail 3 | Select-String 'Dump completed' -Quiet)) { throw 'The dump is incomplete.' }

    Compress-Archive -Path $sql -DestinationPath "$sql.zip"
    Remove-Item $sql
    # old backups go only after a new one has succeeded
    Get-ChildItem $BackupDir -Filter 'ums-*.sql.zip' |
        Where-Object { $_.LastWriteTime -lt (Get-Date).AddDays(-$KeepDays) } | Remove-Item
    "$(Get-Date -Format s) OK $sql.zip" | Out-File $log -Append -Encoding utf8
    Write-Output "$sql.zip"
} catch {
    if ($sql -and (Test-Path $sql)) { Remove-Item $sql }
    "$(Get-Date -Format s) FAILED $_" | Out-File $log -Append -Encoding utf8
    Write-Error $_ -ErrorAction Continue
    exit 1
} finally { $env:MYSQL_PWD = $null }
