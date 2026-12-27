# Applique dans l'ordre les migrations database\migrations\V###__description.sql non encore appliquees.
# Chaque migration s'execute dans une transaction ; elle est enregistree dans la table schema_version.
#   powershell -ExecutionPolicy Bypass -File database\migrate.ps1            (base principale)
#   powershell -ExecutionPolicy Bypass -File database\migrate.ps1 -Test      (base de test)

param([switch]$Test)

. "$PSScriptRoot\..\scripts\env.ps1"
Assert-EnvVar "FRETOPTIM_PG_BIN"
Assert-EnvVar "FRETOPTIM_DB_USER"
Assert-EnvVar "FRETOPTIM_DB_PASSWORD"

$dbName = $env:FRETOPTIM_DB_NAME
if ($Test) { $dbName = $env:FRETOPTIM_DB_TEST_NAME }
$psql = Join-Path $env:FRETOPTIM_PG_BIN "psql.exe"
$env:PGPASSWORD = $env:FRETOPTIM_DB_PASSWORD
$env:PGCLIENTENCODING = "UTF8"   # les fichiers de migration sont en UTF-8
$common = @("-h", $env:FRETOPTIM_DB_HOST, "-p", $env:FRETOPTIM_DB_PORT, "-U", $env:FRETOPTIM_DB_USER, "-d", $dbName, "-v", "ON_ERROR_STOP=1", "-q")

try {
    & $psql @common -c "SET client_min_messages TO warning; CREATE TABLE IF NOT EXISTS schema_version (version INTEGER PRIMARY KEY, description TEXT NOT NULL, date_application TIMESTAMPTZ NOT NULL DEFAULT now());"
    if ($LASTEXITCODE -ne 0) { Write-Host "ECHEC : connexion a la base $dbName impossible" -ForegroundColor Red; exit 1 }

    $applied = (& $psql @common -t -A -c "SELECT version FROM schema_version;") | Where-Object { $_ -ne "" } | ForEach-Object { [int]$_ }

    $files = Get-ChildItem (Join-Path $PSScriptRoot "migrations") -Filter "V*__*.sql" | Sort-Object Name
    $count = 0
    foreach ($f in $files) {
        if ($f.Name -notmatch '^V(\d+)__(.+)\.sql$') { continue }
        $version = [int]$Matches[1]
        $description = $Matches[2].Replace("_", " ").Replace("'", "''")
        if ($applied -contains $version) { continue }

        Write-Host "-> Migration V$version : $($f.Name)"
        & $psql @common --single-transaction -f $f.FullName `
            -c "INSERT INTO schema_version (version, description) VALUES ($version, '$description');"
        if ($LASTEXITCODE -ne 0) { Write-Host "ECHEC de la migration V$version (annulee)" -ForegroundColor Red; exit 1 }
        $count++
    }

    $current = & $psql @common -t -A -c "SELECT COALESCE(MAX(version),0) FROM schema_version;"
    Write-Host "OK : $count migration(s) appliquee(s) sur '$dbName'. Version actuelle du schema : $current" -ForegroundColor Green
}
finally {
    Remove-Item Env:\PGPASSWORD -ErrorAction SilentlyContinue
}
