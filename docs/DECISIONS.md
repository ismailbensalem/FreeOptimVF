# FretOptim – décisions validées pour la V1

Décisions prises par l'équipe le 2026-12-25. Elles complètent le cahier des charges et priment sur lui en cas de conflit.

## Décisions

| # | Sujet | Décision |
|---|---|---|
| D1 | Cartographie | **OpenStreetMap**. Google Maps n'est pas utilisé. |
| D2 | Paiement et SMS | **Reportés en V2**. Rien à implémenter en V1. |
| D3 | Suivi GPS | **Pas de suivi GPS réel**. Le suivi se fait par les statuts de mission, avec une simulation de position **clairement indiquée comme simulée**. |
| D4 | Chauffeur | **Fiche gérée par le transporteur**, sans compte utilisateur ni connexion. |
| D5 | Disponibilité | Ville de départ (obligatoire), destination souhaitée (**facultative**), dates, capacité disponible. |
| D6 | Expiration d'une demande | Sans offre acceptée, la demande expire **à la fin du jour de chargement**, fuseau **Africa/Casablanca**. |
| D7 | Annulation | **Par le chargeur uniquement**, et **seulement avant le statut CHARGÉE**. |
| D8 | Statuts de compte et de document | `EN_ATTENTE`, `VALIDE`, `REFUSE`. |
| D9 | Pièces justificatives | **Liste paramétrable** (référentiel géré par l'admin). Le contenu exact reste à confirmer. Aucune pièce légale ne doit être inventée. |
| D10 | Sinistre / incident | **Enregistrer l'incident**. La plateforme ne désigne jamais de responsable. |
| D11 | Langue | **Français** uniquement. |
| D12 | Comptes de test | Ceux de la section 18.2 : `ENSIASD@admin.com`, `ENSIASD@CHARGEUR.com`, `ENSIASD@TRANSPORTEUR.com`, mot de passe `ENSIASD2026`. |
| D13 | Environnement local | **WildFly 41.0.0.Final** (variante standard, Jakarta EE 11), déjà présent sur le poste ; **Java 22.0.2** (démarrage vérifié le 2026-12-25) ; Maven 3.9.16 ; Node.js 22.14.0 / npm 10.9.2 ; PostgreSQL 19.0 ; Git 2.49.0. Le code cible les API **Jakarta EE 10**, qui restent compatibles avec WildFly 41. Si Java 22 pose problème, passer au JDK 21 LTS. Ne jamais lancer en même temps que WildFly 42 Beta1 (mêmes ports 8080/9990). |

## À confirmer (règles absentes, comportement prudent appliqué)

- Pièces de cible MARCHANDISE : fournies par le chargeur ou par le transporteur ? (non utilisées dans le matching pour l'instant, LB-4)
- Un chauffeur peut-il être affecté à deux missions dont les dates se chevauchent ? (non contrôlé, LD-2)

## Reste à confirmer par l'enseignant

1. **Versions** : l'environnement retenu (WildFly 41 / Jakarta EE 11 comme serveur, code en Jakarta EE 10, Java 22) convient-il, ou une version est-elle imposée (D13) ?
2. **Liste des pièces justificatives** pour l'entreprise, le chauffeur (permis et catégorie), le camion et chaque catégorie de marchandise (D9).
3. **Données de test supplémentaires** : les tests de concurrence et d'accès entre entreprises peuvent-ils créer d'autres entreprises, en plus des comptes imposés (D12) ?
4. **Noms de rôle dans les logins** : `ENSIASD@CHARGEUR.com` et `ENSIASD@TRANSPORTEUR.com` conviennent-ils ?
5. **Modèle de la fiche du projet** (où le trouver) et **format de l'archive** (`FretOptim.zip` ?).
6. **Règles légales et d'assurance** applicables au Maroc en cas de sinistre, et informations obligatoires à enregistrer sur un incident (D10).

## Choix techniques faits pendant le lot 1 (absents du cahier, à refuser si besoin)

| # | Choix |
|---|---|
| L1-1 | Mot de passe : 8 à 128 caractères (accepte `ENSIASD2026`). |
| L1-2 | La déconnexion révoque le jeton côté serveur (table `jeton_revoque`) ; le rôle est relu en base à chaque requête. |
| L1-3 | L'inscription et la création des comptes de démonstration sont aussi tracées dans le journal d'audit. |
| L1-4 | La table `ville` et 6 villes de démonstration (Agadir, Casablanca, Rabat, Marrakech, Fès, Tanger) sont créées dès le lot 1, car l'inscription en a besoin. |
| L1-5 | Endpoint sans annotation de sécurité = refusé par défaut (401 ou 403). |
| L1-6 | Tests d'intégration exécutés sur la base `fretoptim_test` (script `scripts/run-integration-tests.ps1`). |

## Choix techniques faits pendant le lot 2 (à refuser si besoin)

| # | Choix |
|---|---|
| L2-1 | Pour l'instant, seules les pièces de cible ENTREPRISE peuvent être déposées ; les pièces CHAUFFEUR, CAMION et MARCHANDISE se déposeront depuis leur fiche (lots suivants). |
| L2-2 | Les pièces obligatoires sans document validé sont **affichées** à l'admin dans la fiche entreprise, mais **ne bloquent pas** la validation de l'entreprise (aucune règle du cahier ne l'impose). |
| L2-3 | Une entreprise ne supprime pas ses documents : une correction = un nouveau dépôt ; l'historique complet est conservé. |
| L2-4 | Le dépôt d'un document et la création / modification d'un type de pièce sont tracés dans le journal d'audit. |
| L2-5 | Un type de pièce n'est jamais supprimé : il est désactivé (son code et sa cible ne changent pas). |
| L2-6 | Le type de fichier est déterminé par son contenu (signature) ET son extension ; le type déclaré par le navigateur est ignoré. |

## Choix techniques faits pendant le lot 3 (à refuser si besoin)

| # | Choix |
|---|---|
| L3-1 | Aucun élément de référentiel n'est supprimé : il est désactivé et disparaît des listes publiques et des formulaires. |
| L3-2 | Une catégorie de marchandise doit avoir **au moins un type de camion compatible** (sinon aucune demande de cette catégorie ne pourrait trouver de camion). |
| L3-3 | Nom de ville et libellé de catégorie uniques sans tenir compte de la casse ; le code d'un type de camion ne change pas après création. |
| L3-4 | Données de démonstration limitées aux 3 exemples du tableau de la section 4 du cahier (tomates → frigorifique, verre → plateau « à valider », moutons → véhicule pour animaux). |
| L3-5 | Une pièce exigée par une catégorie doit être un type de pièce de cible MARCHANDISE. |

## Choix techniques faits pendant le lot 4 (à refuser si besoin)

| # | Choix |
|---|---|
| L4-1 | Immatriculation unique sur toute la plateforme, normalisée (majuscules, espaces autour des tirets retirés). Numéro de permis unique par entreprise. |
| L4-2 | Disponibilité : date de fin ≥ date de début, date de fin non passée, capacité disponible ≤ capacité du camion, camion à l'état ACTIF. Les disponibilités d'un même camion peuvent se chevaucher (aucune règle du cahier ne l'interdit). |
| L4-3 | Une disponibilité peut être supprimée par son transporteur ; un camion ne l'est jamais (il passe INDISPONIBLE). |
| L4-4 | Si l'identité ou le permis d'un chauffeur déjà vérifié sont modifiés, il repasse EN_ATTENTE (nouvelle vérification par l'admin). |
| L4-5 | Un permis expiré est signalé mais n'empêche pas l'enregistrement ; aucun contrôle automatique « catégorie de permis ↔ type de camion » tant que la règle n'est pas définie (H7). |
| L4-6 | La flotte peut être gérée avant la validation de l'entreprise (RM1 ne concerne que les demandes et les offres). |

## Choix techniques faits pendant le lot 5 (à refuser si besoin)

| # | Choix |
|---|---|
| L5-1 | La date de chargement ne peut pas être passée ; la date de livraison souhaitée est égale ou postérieure (H13). |
| L5-2 | Un type de camion exigé doit faire partie des types compatibles avec la catégorie (sinon aucun camion ne pourrait convenir, RM2). |
| L5-3 | Expiration enregistrée comme « minuit du jour suivant le chargement, heure de Casablanca » ; timer toutes les 15 min (H11) + bouton admin « Lancer l'expiration maintenant ». |
| L5-4 | Pour l'instant, seule une demande PUBLIEE peut être modifiée ou annulée ; la condition « sans offre » (H16) et l'annulation d'une mission ATTRIBUEE (H2) arrivent avec les offres et les missions. |
| L5-5 | Ville de départ et ville d'arrivée peuvent être identiques (transport dans la même ville) : aucune règle ne l'interdit. |

## Choix techniques faits pendant le lot B – matching

| # | Choix |
|---|---|
| LB-1 | Critères évalués : C1 type (catégorie + type exigé), C2 capacité (camion, disponibilité, volume si indiqué), C3 ville de départ et destination éventuelle, C4 dates (chargement dans la disponibilité, disponibilité non terminée), C5 camion actif et sans mission qui chevauche (RM3, bornes incluses), C6 entreprise validée et pièces obligatoires du camion validées. |
| LB-2 | Pour un camion qui a plusieurs disponibilités, la disponibilité retenue est celle qui satisfait le plus de critères. |
| LB-3 | Le transporteur ne voit le matching que pour ses camions et une demande encore ouverte aux offres ; l'admin voit tous les camions ; le chargeur ne voit pas les camions des transporteurs (il voit les offres). |
| LB-4 | Les pièces exigées par une catégorie (cible MARCHANDISE) ne sont pas prises en compte dans le matching : qui les fournit (chargeur ou transporteur) n'est pas défini → **à confirmer**. |

## Choix techniques faits pendant les lots C, D et E

| # | Choix |
|---|---|
| LC-1 | Acceptation d'une offre : verrou pessimiste sur la demande puis sur le camion, état relu après verrou, contrôle des missions qui chevauchent, puis contraintes PostgreSQL (index unique « une offre acceptée par demande », contrainte d'exclusion `btree_gist` sur les périodes du camion). Tout conflit → HTTP 409. |
| LC-2 | Les offres sont triées par prix croissant pour la comparaison ; la note moyenne du transporteur (évaluations reçues) est affichée. |
| LC-3 | Les offres en attente passent NON_RETENUE quand une autre offre est acceptée, quand la demande est annulée ou quand elle expire ; les transporteurs sont notifiés. |
| LD-1 | Changement de statut par le mauvais rôle → 403 ; transition absente de la machine à états → 409. |
| LD-2 | Affectation du chauffeur : chauffeur de l'entreprise, VALIDE et permis non expiré ; possible tant que la mission est ATTRIBUEE. Contrôle « un chauffeur sur deux missions en même temps » non fait (règle absente → **à confirmer**). |
| LD-3 | Incident : possible à tout statut sauf ANNULEE ; l'autre partie est notifiée. |
| LE-1 | Carte : Leaflet + tuiles OpenStreetMap ; trajet en ligne droite (pas d'itinéraire routier) ; position simulée : départ (ATTRIBUEE/CHARGEE), interpolée entre les dates prévues (EN_TRANSIT, bornée 10–90 %), arrivée (LIVREE/CLOTUREE), toujours marquée « simulée ». |
| LE-2 | E-mails : événement CDI traité après validation de la transaction (AFTER_SUCCESS), en arrière-plan (ManagedExecutorService), chaque envoi dans sa propre transaction ; mode `log` par défaut (aucun envoi réel, notification enregistrée dans la table `notification`, consultable par l'admin). |

## Choix techniques faits pendant les lots F et G

| # | Choix |
|---|---|
| LF-1 | Taux d'attribution = demandes attribuées ou clôturées ÷ demandes hors annulées. |
| LF-2 | L'admin peut désactiver / réactiver un compte (jamais le sien) ; un compte désactivé ne peut plus se connecter et ses jetons sont refusés. |
| LF-3 | Routes d'administration regroupées : `/api/admin/pilotage/*` (tableau de bord, utilisateurs) et `/api/admin/supervision/*` (offres, missions, incidents, évaluations, notifications). |
| LG-1 | Tableaux de bord chargeur / transporteur calculés à partir des API réelles (aucune donnée fictive) ; statistiques admin en tuiles et tableaux (pas de graphique coloré). |

## Choix techniques faits pendant le lot H – sécurité

| # | Choix |
|---|---|
| LH-1 | En-têtes sur toutes les réponses de l'API : `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`, `Content-Security-Policy: default-src 'none'`, `Cache-Control: no-store`. |
| LH-2 | Limite de connexion : 5 échecs pour un même e-mail en 15 minutes → 429 pendant le reste de la fenêtre (mémoire du serveur, remise à zéro par une connexion réussie). |
| LH-3 | Pas de CORS : en développement, Vite sert l'interface et relaie `/api` (même origine). En production, servir le frontend et l'API sur la même origine, en HTTPS. |
| LH-4 | Jeton conservé dans `sessionStorage` (perdu à la fermeture de l'onglet) ; protection XSS assurée par React (aucun HTML injecté) et la CSP de l'API. |
| LH-5 | `/api/health` reste public (nom et version de la base exposés) pour la démonstration ; à restreindre en déploiement réel. |

## Conception validée

Le 2026-12-25, l'équipe a validé `docs/CONCEPTION.md`, y compris les hypothèses **H1 à H20** (section 10). Elles tranchent les points ci-dessous et ont désormais valeur de décision. H20 (données de test multi-entreprises) reste aussi à confirmer par l'enseignant (point 3 ci-dessus).

## Points tranchés par la conception (pour mémoire)

1. **Machines à états complètes** des demandes, des offres et des missions, et qui déclenche chaque transition (le cycle de référence est PUBLIÉE → ATTRIBUÉE → CHARGÉE → EN_TRANSIT → LIVRÉE → CLÔTURÉE, avec EXPIRÉE et ANNULÉE comme fins alternatives). Faut-il un statut « brouillon » ?
2. **Annulation (D7)** : s'applique-t-elle à la demande seule, ou aussi à la mission déjà attribuée ? Que deviennent les offres et la réservation du camion ? Le transporteur ou l'admin peuvent-ils annuler ?
3. **Offres non choisies (RM4)** : un seul statut, `REFUSEE` ou `NON_RETENUE`.
4. **Objet validé par l'admin** : l'entreprise, l'utilisateur, ou les deux.
5. **Chauffeur (D4)** : est-il rattaché à un camion ou à une mission ? À quel moment est-il affecté ?
6. **Incidents (D10)** : qui les déclare (chargeur, transporteur, admin) et quels champs enregistrer ?
7. **OpenStreetMap (D1)** : se limiter à l'affichage de la carte (coordonnées des villes du référentiel), ou ajouter un service de géocodage ou d'itinéraire, et lequel ?
8. **Authentification** : jeton JWT ou session Jakarta Security.
