# FretOptim

Plateforme web qui met en relation des **chargeurs** (entreprises qui ont des marchandises à transporter) et des **transporteurs** (entreprises qui ont des camions).

Mini-projet Développement Web JEE — ENSIASD, filière IL, 2026–2027.

## Technologies
- **Backend** : Java, Jakarta EE 10 sur WildFly 41 (sans Spring)
- **Frontend** : React 19 (Vite)
- **Base de données** : PostgreSQL
- **Tests** : JUnit 5, tests d'intégration, Playwright

## Démo en ligne
- Frontend : Vercel
- Backend : Fly.io (image Docker, utilisée uniquement pour l'hébergement)
- Base de données : Neon (PostgreSQL)

Le premier chargement peut prendre environ 30 secondes : le serveur se met en veille quand il n'est pas utilisé.

## Comptes de test
Mot de passe commun : **`ENSIASD2026`**

| Rôle | Login |
|---|---|
| Administrateur | `ENSIASD@admin.com` |
| Chargeur | `ENSIASD@CHARGEUR.com` |
| Transporteur | `ENSIASD@TRANSPORTEUR.com` |

## Lancer le projet en local (sans Docker)
Prérequis : Java 21+, Maven 3.9, WildFly 41, PostgreSQL, Node.js 22.

Dans PowerShell, à la racine du projet :

1. Créer le fichier de configuration, puis le remplir (chemin de WildFly, mot de passe de la base, secret JWT) :
   ```powershell
   Copy-Item .env.example .env
   ```
2. Créer la base de données :
   ```powershell
   powershell -ExecutionPolicy Bypass -File database\create-database.ps1
   powershell -ExecutionPolicy Bypass -File database\migrate.ps1
   ```
3. Configurer WildFly :
   ```powershell
   powershell -ExecutionPolicy Bypass -File scripts\setup-wildfly.ps1
   ```
4. Démarrer l'application :
   ```powershell
   powershell -ExecutionPolicy Bypass -File scripts\start-wildfly.ps1
   powershell -ExecutionPolicy Bypass -File scripts\deploy-backend.ps1
   cd frontend; npm install; npm run dev
   ```
5. Ouvrir **http://localhost:5173**

## Structure
```
backend/    API Jakarta EE (fichier fretoptim.war)
frontend/   interface React
database/   scripts SQL de création et migrations
scripts/    scripts de configuration et de lancement
e2e/        tests dans le navigateur
```
