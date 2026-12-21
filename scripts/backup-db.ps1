# Daily PostgreSQL backup script for Docker Compose deployment (Windows PowerShell)
param(
    [string]$BackupDir = ".\backups",
    [string]$ContainerName = "quizgame-postgres",
    [string]$DbUser = $env:POSTGRES_USER,
    [string]$DbName = $env:POSTGRES_DB
)

if (-not $DbUser) { $DbUser = "quizgame_user" }
if (-not $DbName) { $DbName = "quizgame_db" }

New-Item -ItemType Directory -Path $BackupDir -Force | Out-Null
$timestamp = (Get-Date).ToUniversalTime().ToString("yyyyMMdd_HHmmss")
$outFile = Join-Path $BackupDir "quizgame_${timestamp}Z.sql"

docker exec $ContainerName pg_dump -U $DbUser -d $DbName --clean --if-exists > $outFile
if ($LASTEXITCODE -ne 0) {
    Write-Error "Database backup failed"
    exit 1
}

Write-Output "Backup created: $outFile"
