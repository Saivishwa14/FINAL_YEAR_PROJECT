param(
    [string]$H2File,
    [switch]$RepairOnly
)

$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot
if (-not $H2File) { $H2File = Join-Path $repo 'data/interviewiq.mv.db' }
$java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin/java.exe' } else { 'java.exe' }
$mavenCache = if ($env:MAVEN_REPO_LOCAL) { $env:MAVEN_REPO_LOCAL } else { Join-Path $env:USERPROFILE '.m2/repository' }

function Get-JdbcDriver([string]$group, [string]$name) {
    Get-ChildItem -LiteralPath (Join-Path $mavenCache "$group/$name") -Recurse -Filter "$name-*.jar" |
        Where-Object { $_.Name -notmatch 'sources|javadoc' } |
        Sort-Object LastWriteTime -Descending | Select-Object -First 1
}

$h2 = Get-JdbcDriver 'com/h2database' 'h2'
$postgres = Get-JdbcDriver 'org/postgresql' 'postgresql'
if (-not $h2 -or -not $postgres) { throw 'Run the backend Maven compile to resolve JDBC drivers first.' }

$source = '--repair-only'
if (-not $RepairOnly) {
    $resolved = (Resolve-Path -LiteralPath $H2File).Path
    if (-not $resolved.EndsWith('.mv.db')) { throw 'Provide the path to an H2 .mv.db file.' }
    $source = $resolved.Substring(0, $resolved.Length - '.mv.db'.Length)
}
& $java -cp "$($h2.FullName);$($postgres.FullName)" (Join-Path $PSScriptRoot 'ImportH2.java') $source
if ($LASTEXITCODE -ne 0) { throw 'Database import or repair failed and was rolled back.' }
