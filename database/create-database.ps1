# Cree le role "fretoptim" et les bases "fretoptim" et "fretoptim_test".
# A lancer UNE fois. Demande le mot de passe du super-utilisateur PostgreSQL (il n'est jamais enregistre).
#   powershell -ExecutionPolicy Bypass -File database\create-database.ps1

. "$PSScriptRoot\..\scripts\env.ps1"
Assert-EnvVar "FRETOPTIM_PG_BIN"
Assert-EnvVar "FRETOPTIM_DB_USER"
Assert-EnvVar "FRETOPTIM_DB_PASSWORD"
Assert-EnvVar "FRETOPTIM_DB_NAME"
Assert-EnvVar "FRETOPTIM_DB_TEST_NAME"

$psql = Join-Path $env:FRETOPTIM_PG_BIN "psql.exe"
$adminUser = Read-Host "Super-utilisateur PostgreSQL [postgres]"
if ([string]::IsNullOrWhiteSpace($adminUser)) { $adminUser = "postgres" }
$secure = Read-Host "Mot de passe de $adminUser" -AsSecureString
$bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
$env:PGPASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr)
[Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)

try {
    & $psql -h $env:FRETOPTIM_DB_HOST -p $env:FRETOPTIM_DB_PORT -U $adminUser -d postgres -q `
        -v "db_user=$env:FRETOPTIM_DB_USER" `
        -v "db_password=$env:FRETOPTIM_DB_PASSWORD" `
        -v "db_name=$env:FRETOPTIM_DB_NAME" `
        -v "db_test_name=$env:FRETOPTIM_DB_TEST_NAME" `
        -f (Join-Path $PSScriptRoot "sql\create-database.sql")
    if ($LASTEXITCODE -ne 0) { Write-Host "ECHEC de la creation (code $LASTEXITCODE)" -ForegroundColor Red; exit 1 }
    Write-Host "OK : role '$env:FRETOPTIM_DB_USER', bases '$env:FRETOPTIM_DB_NAME' et '$env:FRETOPTIM_DB_TEST_NAME' prets." -ForegroundColor Green
    Write-Host "Etape suivante : powershell -ExecutionPolicy Bypass -File database\migrate.ps1"
}
finally {
    Remove-Item Env:\PGPASSWORD -ErrorAction SilentlyContinue
}
