# Lance les tests d'integration sur la base de TEST (hypothese H20) :
#  1. migre la base de test ;
#  2. arrete WildFly s'il tourne, puis le redemarre sur la base de test ;
#  3. deploie l'application et execute "mvn verify -Pintegration" (tests unitaires + *IT) ;
#  4. arrete WildFly (relancer ensuite normalement avec start-wildfly.ps1).
#   powershell -ExecutionPolicy Bypass -File scripts\run-integration-tests.ps1
#   ... -Classe DemandeIT   : seulement cette classe d'integration (pendant le developpement d'un lot)

#   ... -SmtpEnPanne        : WildFly avec un serveur SMTP injoignable (active NotificationEchecIT)

param([string]$Classe, [switch]$SmtpEnPanne)

. "$PSScriptRoot\env.ps1"
$root = $script:ProjectRoot

Write-Host "== 1. Migration de la base de test" -ForegroundColor Cyan
powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $root "database\migrate.ps1") -Test
if ($LASTEXITCODE -ne 0) { exit 1 }

Write-Host "== 2. WildFly sur la base de test" -ForegroundColor Cyan
if (Get-NetTCPConnection -State Listen -LocalPort 9990 -ErrorAction SilentlyContinue) {
    powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot "stop-wildfly.ps1") | Out-Null
    for ($i = 0; $i -lt 30 -and (Get-NetTCPConnection -State Listen -LocalPort 8080, 9990 -ErrorAction SilentlyContinue); $i++) { Start-Sleep 1 }
}
if ($SmtpEnPanne) {
    powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot "start-wildfly.ps1") -Test -SmtpEnPanne
    $env:FRETOPTIM_MAIL_MODE = "smtp"   # lu par NotificationEchecIT
} else {
    powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot "start-wildfly.ps1") -Test
}
if ($LASTEXITCODE -ne 0) { exit 1 }

$code = 1
try {
    Write-Host "== 3. Deploiement et tests" -ForegroundColor Cyan
    powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot "deploy-backend.ps1")
    if ($LASTEXITCODE -ne 0) { exit 1 }
    $options = @()
    if ($Classe) { $options = @("-Dit.test=$Classe", "-Dtest=NONE", "-Dsurefire.failIfNoSpecifiedTests=false") }
    & mvn -f (Join-Path $root "backend\pom.xml") verify -Pintegration @options
    $code = $LASTEXITCODE
}
finally {
    Write-Host "== 4. Arret de WildFly (mode test)" -ForegroundColor Cyan
    powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot "stop-wildfly.ps1") | Out-Null
}
if ($code -eq 0) { Write-Host "OK : tous les tests sont passes." -ForegroundColor Green } else { Write-Host "ECHEC : des tests ont echoue (voir ci-dessus)." -ForegroundColor Red }
exit $code
