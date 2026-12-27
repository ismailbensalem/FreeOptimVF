# Compile le backend (Maven) et deploie fretoptim.war sur WildFly (le serveur doit etre demarre).
#   powershell -ExecutionPolicy Bypass -File scripts\deploy-backend.ps1

. "$PSScriptRoot\env.ps1"
Assert-EnvVar "FRETOPTIM_WILDFLY_HOME"

$backend = Join-Path $script:ProjectRoot "backend"
Write-Host "-> Compilation Maven"
& mvn -q -f (Join-Path $backend "pom.xml") clean package
if ($LASTEXITCODE -ne 0) { Write-Host "ERREUR : compilation Maven echouee" -ForegroundColor Red; exit 1 }

$deployDir = Join-Path $env:FRETOPTIM_WILDFLY_HOME "standalone\deployments"
foreach ($marker in @("fretoptim.war.deployed", "fretoptim.war.failed", "fretoptim.war.undeployed")) {
    Remove-Item (Join-Path $deployDir $marker) -ErrorAction SilentlyContinue
}
Copy-Item (Join-Path $backend "target\fretoptim.war") $deployDir -Force
Write-Host "-> Deploiement de fretoptim.war..."

for ($i = 0; $i -lt 60; $i++) {
    Start-Sleep -Seconds 1
    if (Test-Path (Join-Path $deployDir "fretoptim.war.deployed")) {
        Write-Host "OK : deploye. Test : http://localhost:8080/fretoptim/api/health" -ForegroundColor Green; exit 0
    }
    if (Test-Path (Join-Path $deployDir "fretoptim.war.failed")) {
        Write-Host "ERREUR de deploiement :" -ForegroundColor Red
        Get-Content (Join-Path $deployDir "fretoptim.war.failed")
        exit 1
    }
}
Write-Host "ERREUR : pas de reponse du scanner de deploiement (WildFly est-il demarre ?)" -ForegroundColor Red
exit 1
