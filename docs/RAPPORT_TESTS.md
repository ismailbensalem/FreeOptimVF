# FretOptim – Rapport des tests

Date de la campagne : 25/12/2026. Environnement : Windows 11, Java 22, WildFly 41.0.0.Final, PostgreSQL 19.0, Node 22.14, Microsoft Edge (Playwright 1.66).
Base utilisée : **`fretoptim_test`, remise à zéro** (`database\reset-test-db.ps1`, 7 migrations rejouées) avant la campagne. La base principale n'est jamais touchée par les tests.

## 1. Synthèse

| Suite | Commande | Résultat réel |
|---|---|---|
| Build frontend | `cd frontend; npm run build` | ✅ réussi |
| Tests unitaires (JUnit 5) | `mvn package` | ✅ **73 / 73** |
| Tests d'intégration (HTTP contre WildFly) | `scripts\run-integration-tests.ps1` | ✅ **89 / 89** (+ 1 ignoré : réservé au mode SMTP en panne) |
| Échec d'e-mail sans effet sur l'opération | `run-integration-tests.ps1 -SmtpEnPanne -Classe NotificationEchecIT` | ✅ **1 / 1** |
| Navigateur réel (Playwright, Edge) | `cd e2e; npx playwright test` | ✅ **10 / 10** |
| Erreurs de la console navigateur pendant les tests Playwright | contrôlées dans chaque test | ✅ **0** |
| Erreurs serveur (SEVERE / ERROR dans `server.log`) pendant les tests Playwright et après correction | analyse du journal | ✅ **0** |
| Vulnérabilités npm (frontend, e2e) | `npm audit` | ✅ **0** |
| Secrets dans l'historique Git | recherche du mot de passe et du secret JWT | ✅ **0** occurrence |

## 2. Règles métier RM1 à RM6

| Règle | Test | Résultat attendu | Résultat réel | Statut |
|---|---|---|---|---|
| **RM1** – seule une entreprise validée publie | `DemandeIT.rm1EntrepriseNonValideeNePeutPasPublier` | chargeur non validé → 403 `ENTREPRISE_NON_VALIDEE` | 403 `ENTREPRISE_NON_VALIDEE` | ✅ |
| **RM1** – seule une entreprise validée fait une offre | `OffreIT.rm1TransporteurNonValideNePeutPasOffrir` | transporteur non validé → 403 | 403 `ENTREPRISE_NON_VALIDEE` | ✅ |
| **RM1** – contrôle unitaire | `Rm1VerificateurTest` (4 cas) | EN_ATTENTE, REFUSE, admin → refusés ; VALIDE → accepté | conforme | ✅ |
| **RM1** – interface | Playwright `inscription` | message « Entreprise non validée », publication bloquée | conforme | ✅ |
| **RM2** – camion adapté (type, capacité) | `MoteurMatchingTest` (15 cas : capacité égale / insuffisante, mauvais type, volume…) | critères C1/C2 KO avec explication | conforme | ✅ |
| **RM2** – à l'envoi de l'offre | `OffreIT.rm2CamionIncompatibleRefuseAvecLesMotifs` | camion plateau pour des tomates → 409 + motif C1 | 409 `CAMION_INCOMPATIBLE`, détail C1 | ✅ |
| **RM3** – pas deux missions qui se chevauchent | `OffreIT.rm3CamionDejaReserveSurUnePeriodeQuiChevauche` | 2ᵉ acceptation sur des dates qui se touchent → 409 ; matching C5 KO | 409 `CAMION_DEJA_RESERVE`, C5 KO | ✅ |
| **RM3** – **deux acceptations simultanées pour le même camion** | `OffreIT.deuxAcceptationsSimultaneesPourLeMemeCamion` (3 essais, 2 chargeurs, 2 threads) | exactement une 201 et une 409 à chaque essai | 1 × 201 + 1 × 409 aux 3 essais | ✅ |
| **RM3** – chevauchement bornes incluses | `MoteurMatchingTest.datesQuiSeTouchentEtChevauchement` | dates qui se touchent = conflit ; jours consécutifs = libre | conforme | ✅ |
| **RM4** – une seule offre acceptée | `OffreIT.rm4AcceptationAtomique` | offre A ACCEPTEE, B NON_RETENUE, demande ATTRIBUEE, 2ᵉ acceptation → 409 | conforme | ✅ |
| **RM4** – double clic | `OffreIT.doubleClicSurLaMemeOffre` | une seule mission (1 × 201, 1 × 409) | conforme | ✅ |
| **RM5** – expiration sans offre acceptée | `DemandeIT.demandeExpireeApresLaFinDuJourDeChargement` | demande échue → EXPIREE, les autres restent PUBLIEE, annulation → 409 | conforme | ✅ |
| **RM5** – fin du jour, Africa/Casablanca | `ReglesDemandeTest.expirationAMinuitHeureDeCasablanca`, `DemandeIT.chargeurValidePublieUneDemande` | expiration = minuit du lendemain (Casablanca) | conforme | ✅ |
| **RM6** – évaluation après livraison seulement | `MissionIT.cycleCompletJusquALEvaluation` | avant livraison → 409 `EVALUATION_PREMATUREE` | conforme | ✅ |
| **RM6** – note de 1 à 5 | `ReglesMissionTest`, `MissionIT` | 0 et 6 → 400 ; 5 → 201 | conforme | ✅ |
| **RM6** – une seule fois | `MissionIT` | 2ᵉ évaluation → 409 `EVALUATION_DEJA_FAITE` | conforme | ✅ |

## 3. Scénario complet (navigateur)

| Étape (Playwright `scenario-complet`, comptes ENSIASD) | Résultat attendu | Résultat réel | Statut |
|---|---|---|---|
| Transporteur : camion frigorifique 20 t + disponibilité à Agadir | camion et disponibilité enregistrés | conforme | ✅ |
| Chargeur : 12 t de tomates Agadir → Casablanca (formulaire en 3 étapes) | demande publiée | conforme | ✅ |
| Transporteur : demandes compatibles, critères expliqués, offre à 4 500 MAD | camion « Compatible », offre envoyée | conforme | ✅ |
| Chargeur : comparaison et acceptation | mission créée | conforme | ✅ |
| Transporteur : chauffeur vérifié, CHARGÉE, EN_TRANSIT (carte, « position simulée »), LIVRÉE | statuts successifs, carte visible | conforme | ✅ |
| Chargeur : évaluation 5/5 puis clôture | évaluation enregistrée, mission CLÔTURÉE, historique de 5 étapes | conforme | ✅ |
| Console du navigateur et réponses 5xx | aucune erreur | 0 | ✅ |

## 4. Accès interdits

| Test | Résultat attendu | Résultat réel | Statut |
|---|---|---|---|
| `AdminEntrepriseIT`, `ReferentielIT`, `DocumentIT` | endpoints admin : chargeur/transporteur 403, visiteur 401 | conforme | ✅ |
| `FlotteIT.unTransporteurNeVoitNiNeModifieLaFlotteDUnAutre` | camion, chauffeur, disponibilité d'une autre entreprise → 404 | conforme | ✅ |
| `DocumentIT.seulsLeProprietaireEtLAdminPeuventTelecharger` | fichier d'une autre entreprise → 404, visiteur → 401 | conforme | ✅ |
| `DemandeIT.chacunNeVoitQueSesDemandes` | demande d'un autre chargeur → 404 (lecture, modification, annulation) | conforme | ✅ |
| `MatchingIT.droitsSurLeMatching` | chargeur 403 ; transporteur ne voit que ses camions | conforme | ✅ |
| `OffreIT.offresInterdites`, `rm4AcceptationAtomique` | camion d'un autre → 404 ; acceptation par un transporteur → 403, par un autre chargeur → 404 | conforme | ✅ |
| `MissionIT.accesEntreEntreprises` | mission d'une autre entreprise → 404 ; admin 200 | conforme | ✅ |
| Playwright `acces` (3 tests) | visiteur renvoyé vers la connexion ; « Accès interdit » hors de son espace ; serveur 403/401 sans passer par l'interface | conforme | ✅ |

## 5. Inscription, validation, comptes

| Test | Résultat attendu | Résultat réel | Statut |
|---|---|---|---|
| `AuthIT.connexionDesComptesImposes` (6 cas) | 3 comptes ENSIASD, casse et espaces indifférents | conforme | ✅ |
| `AuthIT.mauvaisMotDePasseRefuse`, `emailInconnuRefuseAvecLeMemeMessage` | 401, même message | conforme | ✅ |
| `AuthIT.deconnexionInvalideLeJeton` | jeton révoqué → 401 | conforme | ✅ |
| `AuthIT.inscriptionCommeAdminImpossible` | 400 | conforme | ✅ |
| `AdminEntrepriseIT.inscriptionPuisValidationParLAdministrateur` | EN_ATTENTE → VALIDE, audit, 2ᵉ décision 409 | conforme | ✅ |
| `AdminEntrepriseIT.refusSansMotifImpossible` | 400 `MOTIF_OBLIGATOIRE` (4 variantes) | conforme | ✅ |
| `DocumentIT.entrepriseRefuseePeutEtreSoumiseANouveau` | REFUSE → EN_ATTENTE (H15) | conforme | ✅ |
| `AdminPilotageIT` | statistiques ; compte désactivé → connexion 403, jetons 401 ; auto-désactivation 409 | conforme | ✅ |
| Playwright `inscription` | inscription dans l'interface puis validation par l'admin | conforme | ✅ |

## 6. Documents, flotte, demandes, missions

| Test | Résultat attendu | Résultat réel | Statut |
|---|---|---|---|
| `DetecteurTypeFichierTest` (11) | PDF/JPEG/PNG reconnus par contenu ; exécutable renommé, extension trompeuse, chemins `../` neutralisés | conforme | ✅ |
| `DocumentIT` (15) | 5 Mo + 1 octet → 400, 5 Mo → 201, mauvais type → 400, refus/validation tracés | conforme | ✅ |
| `ReglesFlotteTest` (10), `FlotteIT` (11) | immatriculation normalisée et unique, dates et capacité cohérentes, chauffeur vérifié, re-vérification si le permis change | conforme | ✅ |
| `DemandeIT` (8) | validations, type de camion compatible, modification puis annulation | conforme | ✅ |
| `OffreIT.envoiEtComparaisonDesOffres` | tri par prix, H14 (offre unique en attente), H16 (demande avec offres non modifiable) | conforme | ✅ |
| `MissionIT.annulationAvantChargementLibereLeCamion` | mission ATTRIBUEE annulée, camion réservable à nouveau | conforme | ✅ |
| `MissionIT.annulationImpossibleApresChargement` | 409 `ANNULATION_IMPOSSIBLE` | conforme | ✅ |
| `MissionIT.incidentsDeclaresSansResponsable` | incident enregistré, visible par les parties et l'admin, admin ne déclare pas | conforme | ✅ |

## 7. Notifications, sécurité, interface

| Test | Résultat attendu | Résultat réel | Statut |
|---|---|---|---|
| `OffreIT.notificationsJournaliseesEnModeLocal` | notification « nouvelle offre » enregistrée (JOURNALISEE), sans envoi réel | conforme | ✅ |
| `NotificationEchecIT` (SMTP injoignable) | offre enregistrée (201) ; notification en ECHEC | conforme | ✅ |
| `SecuriteIT.enTetesDeSecuriteSurLesReponses` | nosniff, DENY, no-store, CSP ; aucune trace technique | conforme | ✅ |
| `SecuriteIT.connexionBloqueeApresCinqEchecs` | 6ᵉ tentative → 429, autres comptes non touchés | conforme | ✅ |
| `SecuriteIT.entreesInvalidesRefuseesSansErreurServeur` | statuts invalides → 400, identifiants non numériques → 404, JSON invalide → 400, injection SQL sans effet | conforme | ✅ |
| `JwtCodecTest` (8) | jeton expiré, falsifié, autre secret, `alg: none` refusés | conforme | ✅ |
| Playwright `pages` (5 tests) | toutes les pages 9.1 des 3 rôles ouvertes sans erreur ; mobile 390 px sans débordement | conforme | ✅ |

## 8. Défauts trouvés par les tests et corrigés

| Défaut | Trouvé par | Correction |
|---|---|---|
| Refus sans corps → 415 au lieu de 400 | `AdminEntrepriseIT` | corps lu comme texte, motif vérifié |
| Message « déconnecté » perdu, redirection vers la page d'un autre rôle | scénario navigateur | message porté par le contexte, redirection limitée à l'espace du rôle |
| Liste des disponibilités en erreur 500 (alias de `JOIN FETCH`) | scénario navigateur | requête conforme au mode JPA strict |
| Route `/transport-requests/compatible` capturée par la ressource des chargeurs | `MatchingIT` | endpoint déplacé, identifiants limités aux chiffres |
| Menu qui déborde sur mobile | Playwright `pages` | menu défilable sur sa propre ligne |
| Demandes compatibles trop lentes sur gros volume | Playwright `scenario-complet` | chargement groupé (4 requêtes au lieu de plusieurs par paire) |
| Impossible de retrouver une entreprise parmi beaucoup | Playwright `inscription` | recherche par raison sociale / RC |
| 500 sur statut invalide (supervision) et sur JSON du mauvais type | `SecuriteIT` | 400 propre |
| Erreur technique journalisée lors d'un double clic d'acceptation | analyse du journal serveur | demande lue uniquement après le verrou |

## 9. Ce qui n'a pas été testé automatiquement
- Envoi réel d'e-mails par un vrai serveur SMTP (seuls le mode local et l'échec SMTP sont testés).
- Affichage des tuiles OpenStreetMap (dépend d'Internet) : le conteneur de carte et la mention « position simulée » sont vérifiés.
- Le passage de l'heure réelle à minuit pour l'expiration : simulé en avançant la date d'expiration en base de test.
