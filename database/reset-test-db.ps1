# Vide ENTIEREMENT la base de TEST (FRETOPTIM_DB_TEST_NAME) puis rejoue toutes les migrations.
# Refuse de s'executer sur une base dont le nom ne se termine pas par "_test" : la base principale est protegee.
#   powershell -ExecutionPolicy Bypass -File database\reset-test-db.ps1

. "$PSScriptRoot\..\scripts\env.ps1"
Assert-EnvVar "FRETOPTIM_DB_TEST_NAME"
$base = $env:FRETOPTIM_DB_TEST_NAME
if (-not $base.EndsWith("_test") -or $base -eq $env:FRETOPTIM_DB_NAME) {
    Write-Host "REFUS : '$base' n'est pas une base de test (le nom doit se terminer par _test)." -ForegroundColor Red
    exit 1
}

$psql = Join-Path $env:FRETOPTIM_PG_BIN "psql.exe"
$env:PGPASSWORD = $env:FRETOPTIM_DB_PASSWORD
try {
    & $psql -h $env:FRETOPTIM_DB_HOST -p $env:FRETOPTIM_DB_PORT -U $env:FRETOPTIM_DB_USER -d $base -v ON_ERROR_STOP=1 -q `
        -c "SET client_min_messages TO warning; DROP SCHEMA public CASCADE; CREATE SCHEMA public;"
    if ($LASTEXITCODE -ne 0) { Write-Host "ECHEC de la remise a zero de $base" -ForegroundColor Red; exit 1 }
    Write-Host "OK : base '$base' videe." -ForegroundColor Green
}
finally {
    Remove-Item Env:\PGPASSWORD -ErrorAction SilentlyContinue
}
powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot "migrate.ps1") -Test
exit $LASTEXITCODE
