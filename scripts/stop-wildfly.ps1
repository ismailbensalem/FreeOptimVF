# Arrete proprement WildFly.
#   powershell -ExecutionPolicy Bypass -File scripts\stop-wildfly.ps1

. "$PSScriptRoot\env.ps1"
Assert-EnvVar "FRETOPTIM_WILDFLY_HOME"
$env:JBOSS_HOME = $env:FRETOPTIM_WILDFLY_HOME
$env:NOPAUSE = "true"
& (Join-Path $env:FRETOPTIM_WILDFLY_HOME "bin\jboss-cli.bat") --connect --command=":shutdown"
if ($LASTEXITCODE -ne 0) { Write-Host "WildFly ne repond pas (deja arrete ?)" -ForegroundColor Yellow; exit 1 }
Write-Host "OK : WildFly arrete." -ForegroundColor Green
