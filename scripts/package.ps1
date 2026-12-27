# Cree l'archive de remise FretOptim.zip (consignes ENSIASD 18.3 et 18.4) a la racine du projet :
# code source VERSIONNE (git archive) + fiche du projet (docs/FICHE_PROJET.md).
# Les fichiers non versionnes ne sont jamais inclus : node_modules, target, dist, .env, rapports de tests.
#   powershell -ExecutionPolicy Bypass -File scripts\package.ps1

$root = Resolve-Path (Join-Path $PSScriptRoot "..")
Set-Location $root

$modifs = git status --porcelain
if ($modifs) {
    Write-Host "ATTENTION : des modifications ne sont pas commitees ; elles ne seront PAS dans l'archive :" -ForegroundColor Yellow
    $modifs | ForEach-Object { Write-Host "   $_" }
}

$archive = Join-Path $root "FretOptim.zip"
if (Test-Path $archive) { Remove-Item $archive -Force }
git archive --format=zip --prefix=FretOptim/ -o $archive HEAD
if ($LASTEXITCODE -ne 0) { Write-Host "ERREUR : creation de l'archive impossible" -ForegroundColor Red; exit 1 }

# Controles (18.4) : contenu attendu present, contenu interdit absent.
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::OpenRead($archive)
$noms = $zip.Entries | ForEach-Object { $_.FullName }
$zip.Dispose()
$ok = $true
foreach ($attendu in @("FretOptim/README.md", "FretOptim/.env.example", "FretOptim/docs/FICHE_PROJET.md", "FretOptim/backend/pom.xml",
                       "FretOptim/frontend/package.json", "FretOptim/database/migrations/V001__socle.sql", "FretOptim/scripts/start-wildfly.ps1")) {
    if ($noms -notcontains $attendu) { Write-Host "MANQUANT : $attendu" -ForegroundColor Red; $ok = $false }
}
$interdits = $noms | Where-Object { $_ -match '(^|/)(node_modules|target|dist)/' -or $_ -match '(^|/)\.env$' }
if ($interdits) { Write-Host "INTERDIT dans l'archive :" -ForegroundColor Red; $interdits | Select-Object -First 5; $ok = $false }

$taille = [math]::Round((Get-Item $archive).Length / 1MB, 2)
if ($ok) {
    Write-Host "OK : $archive ($taille Mo, $($noms.Count) entrees) - sans node_modules, target, dist ni .env." -ForegroundColor Green
    Write-Host "Rappel 18.6 : la fiche (docs/FICHE_PROJET.md) doit etre completee et contenir le lien Drive de la video." -ForegroundColor Yellow
    exit 0
}
exit 1
