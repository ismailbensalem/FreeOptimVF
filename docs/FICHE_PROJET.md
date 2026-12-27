# Fiche du projet – FretOptim

> ⚠️ Le **modèle officiel** de la fiche du projet n'a pas été fourni (question 5 de `DECISIONS.md`).
> Cette fiche reprend les informations connues ; les champs marqués **[À COMPLÉTER]** doivent être remplis par l'équipe
> (et la fiche recopiée dans le modèle officiel s'il est imposé). Aucune information manquante n'a été inventée.

| Rubrique | Contenu |
|---|---|
| Établissement | ENSIASD — Filière IL, S3, année 2026–2027 |
| Module / cadre | Mini-projet Jakarta EE |
| Encadrant | Pr. Brahim Laassem |
| Auteurs (indiqués dans la présentation) | Ismail Bensalem, Samir El Alami — **[À COMPLÉTER : vérifier / compléter les membres de l'équipe]** |
| Titre | FretOptim — plateforme B2B de mise en relation et d'optimisation du transport routier |
| Problème traité | Les chargeurs perdent du temps à trouver un transporteur et à comparer les prix ; les transporteurs font des retours à vide ; disponibilités, prix, documents et suivi sont dispersés. |
| Solution | Application web : demandes de fret, matching par règles expliqué, offres, acceptation atomique, mission suivie par statuts, évaluation, administration et audit. |
| Technologies | React 19 (Vite), Jakarta EE 10 sur WildFly 41 (JAX-RS, CDI, EJB, JPA, JTA, Bean Validation, Jakarta Security, Jakarta Mail), PostgreSQL 19, Leaflet/OpenStreetMap ; tests JUnit 5 + Playwright. Sans Spring, sans Docker. |
| Fonctionnalités réalisées (V1) | voir `README.md`, section « Fonctionnalités » |
| Simulé / limites | position du camion simulée (pas de GPS) ; e-mails en mode local par défaut ; vérification des pièces déclarative ; V2 non réalisée (paiement, SMS, application mobile, groupage, tarification IA) |
| Résultats des tests | 73 tests unitaires, 89 tests d'intégration, 10 tests navigateur (Playwright) — tous réussis (`docs/RAPPORT_TESTS.md`) |
| Comptes de test (section 18.2) | `ENSIASD@admin.com`, `ENSIASD@CHARGEUR.com`, `ENSIASD@TRANSPORTEUR.com` — mot de passe `ENSIASD2026` |
| Installation et lancement | `README.md` (installation locale en 4 étapes, lancement en 3 commandes) |
| Archive | `FretOptim.zip` (créée par `scripts\package.ps1`) |
| **Lien de la vidéo de démonstration (Drive)** | **[À COMPLÉTER : lien Drive partagé avec l'enseignant, accès vérifié]** |
| Date de remise | **[À COMPLÉTER]** |
