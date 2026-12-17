# Encrypted PostgreSQL backup helper for KOMS (run manually outside Git repo).
# Requires PostgreSQL client tools (pg_dump) and OpenSSL.
param(
    [Parameter(Mandatory = $true)][string]$DirectDatabaseUrl,
    [string]$OutputDir = "$env:USERPROFILE\koms-backups"
)

$ErrorActionPreference = "Stop"
if (-not (Test-Path $OutputDir)) {
    New-Item -ItemType Directory -Path $OutputDir -Force | Out-Null
}

$timestamp = Get-Date -Format "yyyyMMdd-HHmmss"
$plainDump = Join-Path $OutputDir "koms-db-$timestamp.dump"
$encryptedDump = "$plainDump.enc"

pg_dump --format=custom --no-owner --no-acl --dbname="$DirectDatabaseUrl" --file="$plainDump"
if ($LASTEXITCODE -ne 0) { throw "pg_dump failed with exit code $LASTEXITCODE" }

Write-Host "Encrypting backup with AES-256-CBC (you will be prompted for a strong passphrase)..."
openssl enc -aes-256-cbc -pbkdf2 -salt -in "$plainDump" -out "$encryptedDump"
if ($LASTEXITCODE -ne 0) { throw "openssl encryption failed" }

Remove-Item -Path "$plainDump" -Force
Write-Host "Encrypted backup written to: $encryptedDump"
