# Configure WildFly pour FretOptim (a lancer une fois, serveur ARRETE) :
#  1. telecharge le pilote JDBC PostgreSQL avec Maven ;
#  2. l'installe comme module WildFly (org.postgresql) ;
#  3. cree la datasource java:jboss/datasources/FretOptimDS.
# La datasource lit l'URL, l'utilisateur et le mot de passe dans les variables d'environnement
# (${env.FRETOPTIM_DB_...}) : aucun secret n'est ecrit dans standalone.xml.
#   powershell -ExecutionPolicy Bypass -File scripts\setup-wildfly.ps1

. "$PSScriptRoot\env.ps1"
Assert-EnvVar "FRETOPTIM_WILDFLY_HOME"

$wildfly = $env:FRETOPTIM_WILDFLY_HOME
$cli = Join-Path $wildfly "bin\jboss-cli.bat"
if (-not (Test-Path $cli)) { Write-Host "ERREUR : WildFly introuvable dans $wildfly" -ForegroundColor Red; exit 1 }

# Version du pilote : lue dans backend/pom.xml (propriete postgresql.version)
[xml]$pom = Get-Content (Join-Path $script:ProjectRoot "backend\pom.xml")
$pgVersion = $pom.project.properties.'postgresql.version'
$cacheDir = Join-Path $script:ProjectRoot "scripts\.cache"
$driverJar = Join-Path $cacheDir "postgresql-$pgVersion.jar"

if (-not (Test-Path $driverJar)) {
    Write-Host "-> Telechargement du pilote PostgreSQL $pgVersion (Maven)"
    New-Item -ItemType Directory -Force $cacheDir | Out-Null
    & mvn -q dependency:copy "-Dartifact=org.postgresql:postgresql:$pgVersion" "-DoutputDirectory=$cacheDir"
    if ($LASTEXITCODE -ne 0 -or -not (Test-Path $driverJar)) {
        # Repli : curl.exe (certificats Windows) depuis Maven Central, avec verification SHA-1.
        Write-Host "-> Maven a echoue, nouvel essai avec curl.exe" -ForegroundColor Yellow
        $url = "https://repo.maven.apache.org/maven2/org/postgresql/postgresql/$pgVersion/postgresql-$pgVersion.jar"
        & curl.exe -sSf --max-time 120 -o $driverJar $url
        $expected = (& curl.exe -sSf --max-time 30 "$url.sha1")
        if ($LASTEXITCODE -ne 0 -or -not (Test-Path $driverJar)) { Write-Host "ERREUR : telechargement du pilote impossible" -ForegroundColor Red; exit 1 }
        $actual = (Get-FileHash $driverJar -Algorithm SHA1).Hash.ToLower()
        if ($actual -ne "$expected".Trim().ToLower()) {
            Remove-Item $driverJar -ErrorAction SilentlyContinue
            Write-Host "ERREUR : empreinte SHA-1 du pilote invalide, fichier supprime" -ForegroundColor Red; exit 1
        }
        Write-Host "   SHA-1 verifiee : $actual"
    }
}

$template = Get-Content (Join-Path $PSScriptRoot "wildfly-setup.cli") -Raw
$cliFile = Join-Path $cacheDir "wildfly-setup.generated.cli"
$template.Replace("__DRIVER_JAR__", $driverJar.Replace("\", "/")) | Set-Content -Path $cliFile -Encoding ASCII

Write-Host "-> Configuration de WildFly (mode hors ligne)"
$env:JBOSS_HOME = $wildfly
$env:NOPAUSE = "true"
& $cli "--file=$cliFile"
if ($LASTEXITCODE -ne 0) { Write-Host "ERREUR : configuration WildFly echouee" -ForegroundColor Red; exit 1 }
Write-Host "OK : pilote PostgreSQL et datasource FretOptimDS configures." -ForegroundColor Green
