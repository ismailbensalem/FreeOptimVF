# Charge le fichier .env de la racine du projet dans les variables d'environnement du processus.
# Utilisation (depuis un autre script) :  . "$PSScriptRoot\..\scripts\env.ps1"

$script:ProjectRoot = Resolve-Path (Join-Path $PSScriptRoot "..")
$envFile = Join-Path $script:ProjectRoot ".env"

if (-not (Test-Path $envFile)) {
    Write-Host "ERREUR : fichier .env introuvable. Copier .env.example en .env puis le remplir." -ForegroundColor Red
    exit 1
}

foreach ($line in Get-Content $envFile -Encoding UTF8) {
    $trimmed = $line.Trim()
    if ($trimmed -eq "" -or $trimmed.StartsWith("#")) { continue }
    $idx = $trimmed.IndexOf("=")
    if ($idx -lt 1) { continue }
    $name = $trimmed.Substring(0, $idx).Trim()
    $value = $trimmed.Substring($idx + 1).Trim()
    [Environment]::SetEnvironmentVariable($name, $value, "Process")
}

function Assert-EnvVar([string]$name) {
    $v = [Environment]::GetEnvironmentVariable($name, "Process")
    if ([string]::IsNullOrWhiteSpace($v) -or $v -eq "a_remplir") {
        Write-Host "ERREUR : la variable $name n'est pas renseignee dans .env" -ForegroundColor Red
        exit 1
    }
}
