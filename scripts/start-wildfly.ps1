# Demarre WildFly avec les variables du fichier .env (dans une nouvelle fenetre).
#   powershell -ExecutionPolicy Bypass -File scripts\start-wildfly.ps1

#   ... -Test : utilise la base de test (FRETOPTIM_DB_TEST_NAME) au lieu de la base principale.

#   ... -SmtpEnPanne : mode e-mail SMTP vers un serveur injoignable (test : un echec d'e-mail ne bloque rien).

param([switch]$Test, [switch]$SmtpEnPanne)

. "$PSScriptRoot\env.ps1"
Assert-EnvVar "FRETOPTIM_WILDFLY_HOME"
Assert-EnvVar "FRETOPTIM_DB_URL"
Assert-EnvVar "FRETOPTIM_DB_PASSWORD"

if ($Test) {
    Assert-EnvVar "FRETOPTIM_DB_TEST_NAME"
    $env:FRETOPTIM_DB_URL = "jdbc:postgresql://$($env:FRETOPTIM_DB_HOST):$($env:FRETOPTIM_DB_PORT)/$($env:FRETOPTIM_DB_TEST_NAME)"
    Write-Host "-> Mode TEST : base $($env:FRETOPTIM_DB_TEST_NAME)" -ForegroundColor Yellow
}

if ($SmtpEnPanne) {
    $env:FRETOPTIM_MAIL_MODE = "smtp"
    $env:FRETOPTIM_SMTP_HOST = "127.0.0.1"
    $env:FRETOPTIM_SMTP_PORT = "9"
    Write-Host "-> E-mails : SMTP volontairement injoignable (127.0.0.1:9)" -ForegroundColor Yellow
}

$busy = Get-NetTCPConnection -State Listen -LocalPort 8080, 9990 -ErrorAction SilentlyContinue
if ($busy) {
    Write-Host "ERREUR : les ports 8080/9990 sont deja utilises (un autre WildFly tourne-t-il ? ex. WildFly 42)." -ForegroundColor Red
    exit 1
}

$wildfly = $env:FRETOPTIM_WILDFLY_HOME
$env:JBOSS_HOME = $wildfly
$env:NOPAUSE = "true"
$log = Join-Path $wildfly "standalone\log\server.log"
$startTime = Get-Date

Start-Process -FilePath "cmd.exe" -ArgumentList "/c", "`"$wildfly\bin\standalone.bat`"" -WorkingDirectory "$wildfly\bin" -WindowStyle Minimized
Write-Host "-> Demarrage de WildFly..."

for ($i = 0; $i -lt 90; $i++) {
    Start-Sleep -Seconds 2
    if ((Test-Path $log) -and (Get-Item $log).LastWriteTime -gt $startTime) {
        $tail = Get-Content $log -Tail 50 | Out-String
        if ($tail -match "WFLYSRV0025") { Write-Host "OK : WildFly demarre (http://localhost:8080)" -ForegroundColor Green; exit 0 }
        if ($tail -match "WFLYSRV0026") { Write-Host "ATTENTION : WildFly demarre AVEC ERREURS, voir $log" -ForegroundColor Yellow; exit 0 }
    }
}
Write-Host "ERREUR : WildFly n'a pas demarre en 3 minutes, voir $log" -ForegroundColor Red
exit 1
