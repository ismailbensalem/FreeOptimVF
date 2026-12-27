# FretOptim

Plateforme web B2B de mise en relation entre **chargeurs** (marchandises à transporter) et **transporteurs** (camions) :
demandes de fret, matching par règles, offres, acceptation, mission suivie jusqu'à la livraison, évaluation.
Mini-projet Jakarta EE – ENSIASD, filière IL, 2026–2027.

| Couche | Technologie |
|---|---|
| Backend | **Jakarta EE 10** (JAX-RS, JSON-B, CDI, EJB, JPA/Hibernate, JTA, Bean Validation, Jakarta Security, Jakarta Mail) sur **WildFly 41** — aucun Spring |
| Frontend | **React 19** (Vite 8), React Router, Leaflet + OpenStreetMap |
| Base | **PostgreSQL 19** (migrations SQL versionnées) |
| Tests | JUnit 5 (unitaires), tests d'intégration HTTP contre WildFly, **Playwright** (navigateur Edge) |
| Déploiement | **local, sans Docker** |

## Documentation
| Fichier | Contenu |
|---|---|
| Cahier des charges | Fourni par l'enseignant (source de vérité), non versionné dans ce dépôt |
| `docs/DECISIONS.md` | Décisions validées, choix techniques par lot, points **à confirmer** |
| `docs/CONCEPTION.md` | Conception (cas d'utilisation, classes, modèle relationnel, séquences, API) |
| `docs/AVANCEMENT.md` | Avancement lot par lot |
| `docs/RAPPORT_TESTS.md` | Rapport des tests réellement exécutés (attendu / réel / statut) |
| `docs/SCRIPT_VIDEO.md` | Script de la vidéo de démonstration |
| `docs/FICHE_PROJET.md` | Fiche du projet (à compléter par l'équipe) |

## Structure
```
backend/    projet Maven → fretoptim.war (Jakarta EE, déployé sur WildFly)
frontend/   application React (Vite)
database/   create-database.ps1, migrate.ps1, reset-test-db.ps1, migrations/V001…V007
scripts/    configuration WildFly, démarrage / arrêt, déploiement, tests, archive
e2e/        tests de bout en bout Playwright (navigateur Microsoft Edge installé)
docs/       documentation
```

## Prérequis (versions vérifiées)
| Outil | Version |
|---|---|
| Java (JDK) | 22 (code compilé pour Java 21 ; un JDK 21 LTS convient) |
| Maven | 3.9.x |
| WildFly | 41.0.0.Final |
| PostgreSQL | 19 (service démarré) |
| Node.js / npm | 22.x / 10.x |
| Microsoft Edge | installé (uniquement pour les tests Playwright) |

## Installation (une seule fois)
Toutes les commandes se lancent dans **PowerShell**, depuis la racine du projet.

1. **Configuration locale** — copier puis remplir (le fichier `.env` n'est jamais versionné) :
   ```powershell
   Copy-Item .env.example .env
   ```
   À renseigner : `FRETOPTIM_WILDFLY_HOME`, `FRETOPTIM_DB_PASSWORD` (au choix), `FRETOPTIM_JWT_SECRET` (≥ 32 caractères aléatoires), `FRETOPTIM_UPLOAD_DIR` (dossier hors du dépôt).
2. **Base de données** (demande le mot de passe du super-utilisateur `postgres`, jamais enregistré) :
   ```powershell
   powershell -ExecutionPolicy Bypass -File database\create-database.ps1
   powershell -ExecutionPolicy Bypass -File database\migrate.ps1
   powershell -ExecutionPolicy Bypass -File database\migrate.ps1 -Test
   ```
3. **WildFly** (serveur arrêté) : pilote PostgreSQL, datasource `java:jboss/datasources/FretOptimDS` (identifiants lus dans les variables d'environnement) et réglage Jakarta Security :
   ```powershell
   powershell -ExecutionPolicy Bypass -File scripts\setup-wildfly.ps1
   ```
4. **Frontend** et tests navigateur :
   ```powershell
   cd frontend; npm install; cd ..
   cd e2e; $env:PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD=1; npm install; cd ..
   ```

## Lancement
```powershell
powershell -ExecutionPolicy Bypass -File scripts\start-wildfly.ps1     # WildFly + variables de .env
powershell -ExecutionPolicy Bypass -File scripts\deploy-backend.ps1    # compile et déploie fretoptim.war
cd frontend; npm run dev                                               # interface : http://localhost:5173
```
- Interface : **http://localhost:5173** (Vite relaie `/api` vers WildFly : même origine, pas de CORS)
- API : http://localhost:8080/fretoptim/api/health

⚠️ Toujours démarrer WildFly avec `start-wildfly.ps1` (c'est lui qui transmet `.env`). Ne pas lancer un autre WildFly en même temps (ports 8080/9990).

## Arrêt
```powershell
powershell -ExecutionPolicy Bypass -File scripts\stop-wildfly.ps1
```
Le serveur Vite s'arrête avec `Ctrl+C`.

## Comptes de démonstration (consignes ENSIASD, section 18.2)
Créés automatiquement au démarrage si `FRETOPTIM_DEMO_ACCOUNTS=true` (sans doublon), **désactivés** si `false`. Mot de passe commun **`ENSIASD2026`**, stocké haché. Login insensible aux majuscules.

| Rôle | Login | Entreprise |
|---|---|---|
| ADMIN | `ENSIASD@admin.com` | — |
| CHARGEUR | `ENSIASD@CHARGEUR.com` | [DÉMO] Coopérative chargeur ENSIASD (validée) |
| TRANSPORTEUR | `ENSIASD@TRANSPORTEUR.com` | [DÉMO] Transports ENSIASD (validée) |

Ces comptes ne doivent **jamais** être actifs dans un déploiement réel.

## Tests
```powershell
cd backend; mvn package; cd ..                                                          # 73 tests unitaires
powershell -ExecutionPolicy Bypass -File scripts\run-integration-tests.ps1              # unitaires + 89 tests d'intégration
powershell -ExecutionPolicy Bypass -File scripts\run-integration-tests.ps1 -SmtpEnPanne -Classe NotificationEchecIT
powershell -ExecutionPolicy Bypass -File database\reset-test-db.ps1                     # repartir d'une base de test vide
```
Les tests d'intégration démarrent WildFly sur la base **`fretoptim_test`** (jamais sur la base principale), puis l'arrêtent.

**Tests navigateur (Playwright, Edge)** — WildFly démarré sur la base de test et `npm run dev` lancé :
```powershell
powershell -ExecutionPolicy Bypass -File scripts\start-wildfly.ps1 -Test
powershell -ExecutionPolicy Bypass -File scripts\deploy-backend.ps1
cd e2e; npx playwright test        # rapport HTML : e2e\rapport\index.html
```

## Fonctionnalités (V1)
- Inscription d'une entreprise (chargeur ou transporteur), validation ou refus motivé par l'admin, nouvelle soumission ; connexion / déconnexion (jeton révoqué), rôles.
- Pièces justificatives paramétrables (entreprise, camion, chauffeur), dépôt sécurisé (PDF/JPEG/PNG, 5 Mo), vérification par l'admin.
- Référentiels : villes, types de camion, catégories de marchandises (types compatibles, pièces exigées).
- Flotte : camions, chauffeurs vérifiés, disponibilités.
- Demandes de fret (formulaire en étapes), annulation avant chargement, **expiration automatique** à la fin du jour de chargement (Africa/Casablanca).
- **Matching par règles expliqué** (type, capacité, ville, dates, camion libre, statut administratif) — sans IA.
- Offres, comparaison, **acceptation atomique** (une seule offre, autres non retenues, mission créée, 409 en cas de conflit, protection contre la double réservation).
- Missions : ATTRIBUÉE → CHARGÉE → EN_TRANSIT → LIVRÉE → CLÔTURÉE avec historique, chauffeur, incidents, **évaluation 1–5 une seule fois après livraison**.
- Carte OpenStreetMap avec **position simulée** (clairement indiquée), notifications e-mail (mode local sans envoi réel).
- Administration : tableau de bord statistique, utilisateurs, supervision, journal d'audit.

## Ce qui est simulé ou limité
- **Position du camion simulée** (pas de GPS réel, décision D3) ; trajet affiché à vol d'oiseau, sans calcul d'itinéraire.
- **E-mails** : mode `log` par défaut (aucun envoi, notification enregistrée et consultable dans « Supervision → Notifications ») ; mode `smtp` disponible avec `FRETOPTIM_SMTP_*`.
- **Vérification des documents** : l'admin enregistre sa décision ; aucune authenticité officielle n'est contrôlée automatiquement.
- Hors V1 (V2) : paiement en ligne, SMS, application mobile chauffeur, groupage, tarification par IA.

## API (principaux points d'entrée, préfixe `/api`)
| Domaine | Routes |
|---|---|
| Comptes | `POST auth/register`, `POST auth/login`, `POST auth/logout`, `GET auth/me`, `POST companies/me/resubmit` |
| Référentiels (public) | `GET cities`, `GET truck-types`, `GET cargo-categories` |
| Documents | `GET document-types`, `POST documents` (multipart), `GET documents`, `GET documents/{id}/file` |
| Flotte (transporteur) | `trucks`, `drivers`, `availabilities` (GET/POST/PUT, DELETE pour les disponibilités) |
| Demandes (chargeur) | `POST/GET transport-requests`, `GET/PUT transport-requests/{id}`, `POST transport-requests/{id}/cancel` |
| Matching (transporteur) | `GET transport-requests/compatible`, `GET matching/requests/{id}` |
| Offres | `POST/GET transport-requests/{id}/offers`, `GET offers/mine`, `POST offers/{id}/accept` |
| Missions | `GET missions`, `GET missions/{id}`, `PUT missions/{id}/driver`, `POST missions/{id}/status`, `GET missions/{id}/history`, `GET/POST missions/{id}/incidents`, `POST missions/{id}/review`, `GET reviews/mine` |
| Administration | `admin/companies`, `admin/documents`, `admin/drivers`, `admin/document-types`, `admin/cities`, `admin/truck-types`, `admin/cargo-categories`, `admin/transport-requests`, `admin/pilotage/dashboard`, `admin/pilotage/users`, `admin/supervision/{missions,offers,incidents,reviews,notifications}`, `admin/audit` |

Authentification : `Authorization: Bearer <jeton>` (valable 8 h). Erreurs au format `{ "code", "message", "details" }` ; codes 200, 201, 204, 400, 401, 403, 404, 409, 429, 500.

## Archive de remise (section 18)
```powershell
powershell -ExecutionPolicy Bypass -File scripts\package.ps1      # crée FretOptim.zip à la racine
```
L'archive contient le code source versionné et la fiche du projet ; elle exclut `node_modules`, `target`, `dist` et `.env`.

## Dépannage
| Problème | Solution |
|---|---|
| `PKIX path building failed` (Maven) | `backend/.mvn/jvm.config` fait utiliser les certificats Windows ; lancer Maven depuis `backend/` ou avec `-f backend/pom.xml`. |
| `/api/health` → 503 | PostgreSQL arrêté, ou WildFly lancé sans `start-wildfly.ps1`. |
| Ports 8080/9990 occupés | Arrêter l'autre WildFly. |
| 401 malgré le jeton | Vérifier `integrated-jaspi=false` (appliqué par `setup-wildfly.ps1`). |
| 429 à la connexion | 5 échecs en 15 minutes pour cet e-mail : attendre ou redémarrer WildFly. |
| Aucune demande compatible | Vérifier camion ACTIF, disponibilité (ville, dates, capacité) et pièces obligatoires du camion validées. |
