param([string]$PostgresBin = $env:POSTGRES_BIN)

$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path -Parent $PSScriptRoot
if (-not $PostgresBin) { $PostgresBin = Join-Path $repoRoot 'backend/target/local-postgres/bin' }
$pgPort = if ($env:POSTGRES_PORT) { [int]$env:POSTGRES_PORT } else { 5432 }
$pgUser = if ($env:POSTGRES_USER) { $env:POSTGRES_USER } else { 'ai_user' }
$pgPassword = if ($env:POSTGRES_PASSWORD) { $env:POSTGRES_PASSWORD } else { 'ai_password' }
$pgDatabase = if ($env:POSTGRES_DB) { $env:POSTGRES_DB } else { 'ai_interview' }

if (-not (Test-Path -LiteralPath (Join-Path $PostgresBin 'pg_ctl.exe'))) {
    if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
        throw 'Install PostgreSQL or Docker, or provide the PostgreSQL binary directory via POSTGRES_BIN.'
    }
    docker compose -f (Join-Path $PSScriptRoot 'docker-compose.yml') up -d --wait
    if ($LASTEXITCODE -ne 0) { throw 'Could not start PostgreSQL via Docker Compose.' }
    return
}

if ($pgDatabase -notmatch '^[A-Za-z_][A-Za-z_0-9]{0,62}$' -or $pgPort -lt 1 -or $pgPort -gt 65535) {
    throw 'Provide a valid PostgreSQL database name and port.'
}

$pgData = Join-Path $repoRoot 'backend/data/postgres'
$pgLog = Join-Path $repoRoot 'backend/data/postgres.log'
$pgCtl = Join-Path $PostgresBin 'pg_ctl.exe'
if (Test-Path -LiteralPath (Join-Path $pgData 'PG_VERSION')) {
    & $pgCtl -D $pgData status
    if ($LASTEXITCODE -eq 0) { return }
} else {
    $pgPasswordFile = [IO.Path]::GetTempFileName()
    try {
        [IO.File]::WriteAllText($pgPasswordFile, $pgPassword + [Environment]::NewLine)
        & (Join-Path $PostgresBin 'initdb.exe') -D $pgData -U $pgUser "--pwfile=$pgPasswordFile" --auth=scram-sha-256 --encoding=UTF8 --no-locale
        if ($LASTEXITCODE -ne 0) { throw 'PostgreSQL initialization failed.' }
        if ($pgDatabase -ne 'postgres') {
            "CREATE DATABASE `"$pgDatabase`";" | & (Join-Path $PostgresBin 'postgres.exe') --single -D $pgData postgres
            if ($LASTEXITCODE -ne 0) { throw 'Could not create the application database.' }
        }
    } finally {
        Remove-Item -LiteralPath $pgPasswordFile -ErrorAction SilentlyContinue
    }
}

& $pgCtl -D $pgData -l $pgLog -o "-h 127.0.0.1 -p $pgPort" -w start
if ($LASTEXITCODE -ne 0) { throw "PostgreSQL startup failed. See $pgLog." }
