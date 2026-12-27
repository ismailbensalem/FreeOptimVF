# FretOptim – Script de la vidéo de démonstration

Durée visée : **8 à 10 minutes**. Scénario du cahier (section 1.3) : 12 t de tomates d'Agadir à Casablanca, camion frigorifique de 20 t. Les trois rôles sont montrés (consigne 18.5).
La vidéo est **enregistrée et partagée par l'équipe** (Drive, accès accordé à l'enseignant, lien reporté dans la fiche du projet).

## Préparation (avant d'enregistrer)
1. `scripts\start-wildfly.ps1`, `scripts\deploy-backend.ps1`, `cd frontend; npm run dev`.
2. Navigateur sur http://localhost:5173, zoom 100 %, notifications du système coupées.
3. Avoir un chauffeur validé pour `ENSIASD@TRANSPORTEUR.com` (sinon le créer à l'étape 3 et le valider à l'étape 2).

## Déroulé

| # | Durée | Écran | À dire / à montrer |
|---|---|---|---|
| 1 | 0:30 | Accueil | Le problème (recherche de transporteur, trajets à vide) et la promesse : un espace unique entre chargeurs et transporteurs. Stack : React + Jakarta EE sur WildFly + PostgreSQL, sans Spring ni Docker. |
| 2 | 1:00 | Admin `ENSIASD@admin.com` | Tableau de bord ; « Entreprises » : examiner une entreprise, ses pièces, valider (motif obligatoire en cas de refus) ; « Référentiels » : catégorie « Marchandise périssable » → camion frigorifique ; « Audit ». |
| 3 | 1:30 | Transporteur `ENSIASD@TRANSPORTEUR.com` | « Camions » : ajouter un frigorifique de 20 000 kg à Agadir ; « Chauffeurs » : statut vérifié ; « Disponibilités » : Agadir, aujourd'hui → J+5. |
| 4 | 1:30 | Chargeur `ENSIASD@CHARGEUR.com` | « Nouvelle demande » en 3 étapes : tomates, 12 000 kg, frigorifique, Agadir → Casablanca, chargement à J+2. Montrer la date d'expiration (fin du jour de chargement, Casablanca). |
| 5 | 1:30 | Transporteur | « Demandes compatibles » : ouvrir le détail, lire les critères ✓ (type, capacité, ville, dates, camion libre, statut administratif) et un camion exclu avec son motif ; proposer 4 500 MAD. |
| 6 | 1:00 | Chargeur | « Mes demandes » → détail : comparer les offres (prix, note du transporteur) ; accepter → mission créée ; les autres offres passent « Non retenue » (RM4). |
| 7 | 1:30 | Transporteur | Mission : affecter le chauffeur, « chargée », « en transit » → **carte OpenStreetMap avec position simulée** (dire clairement : pas de GPS réel), « livrée » ; historique des statuts. |
| 8 | 0:45 | Chargeur | Évaluer 5/5 (une seule fois, après livraison – RM6), puis clôturer. |
| 9 | 0:45 | Admin | « Supervision » : la mission, l'évaluation, l'onglet « Notifications » (mode local : e-mails journalisés, non envoyés). |
| 10 | 0:30 | Terminal / rapport | Montrer `docs\RAPPORT_TESTS.md` : 73 tests unitaires, 89 d'intégration, 10 Playwright, dont deux acceptations simultanées pour le même camion → une seule réussit (409 pour l'autre). |

## Phrases clés à placer
- « Une entreprise non validée ne peut ni publier ni proposer d'offre (RM1). »
- « Le matching est fait par des règles explicites, sans IA, et chaque exclusion est expliquée. »
- « L'acceptation est atomique : verrous, contrôle des chevauchements et contrainte PostgreSQL ; un conflit renvoie 409. »
- « La position affichée est simulée à partir du statut ; l'application ne prétend pas faire de GPS. »
