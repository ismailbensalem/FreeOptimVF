# FretOptim – Conception détaillée V1

> **Statut : proposition, en attente de validation.** Aucun code applicatif n'est écrit.
> Sources : cahier des charges (fourni par l'enseignant, non versionné) et décisions D1 à D13 (`docs/DECISIONS.md`).
> Les choix qui ne viennent **ni** du cahier **ni** de DECISIONS.md sont marqués **[H1]**, **[H2]**… : ce sont des **hypothèses à valider**. Elles sont toutes rassemblées à la section 10.

---

## Sommaire
1. Architecture
2. Cas d'utilisation
3. Diagramme de classes
4. Modèle relationnel PostgreSQL
5. Droits par rôle
6. Statuts et transitions
7. Diagrammes de séquence
8. Endpoints REST
9. Éviter la double réservation d'un camion
10. Hypothèses à valider
11. Découpage en lots

---

## 1. Architecture

### 1.1 Vue d'ensemble

```mermaid
flowchart LR
  subgraph Navigateur
    R["React SPA (Vite)<br/>pages par rôle, Leaflet + OSM"]
  end
  subgraph WildFly41["WildFly 41 (local)"]
    API["Ressources JAX-RS<br/>DTO + Bean Validation"]
    SEC["Jakarta Security<br/>filtre JWT + rôles"]
    EJB["Services EJB stateless<br/>règles métier + JTA"]
    JPA["JPA / EntityManager"]
    MAIL["Service e-mail<br/>(Jakarta Mail, après commit)"]
    TIMER["Timer EJB<br/>expiration des demandes"]
  end
  DB[("PostgreSQL 19<br/>base fretoptim")]
  FS[("Dossier de fichiers<br/>hors du WAR")]
  SMTP["Serveur SMTP<br/>(ou mode journal en dev)"]
  OSM["Tuiles OpenStreetMap"]

  R -- "REST JSON + jeton" --> SEC --> API --> EJB --> JPA --> DB
  EJB --> FS
  EJB -. événement CDI .-> MAIL --> SMTP
  TIMER --> EJB
  R --> OSM
```

### 1.2 Rôle de chaque couche

| Couche | Technologie | Responsabilité |
|---|---|---|
| Vue | React + React Router + Leaflet | Pages, formulaires, tableaux de bord, carte. Ce n'est **jamais** une barrière de sécurité. |
| Contrôleur | JAX-RS + JSON-B | Recevoir et renvoyer des DTO, valider les entrées (Bean Validation), traduire les erreurs en codes HTTP. |
| Sécurité | Jakarta Security (`HttpAuthenticationMechanism`) + `@RolesAllowed` | Lire le jeton et contrôler le rôle. Le contrôle de **propriété** (« est-ce bien ma demande ? ») est fait dans les services. |
| Métier | EJB `@Stateless`, CDI, JTA | Règles RM1 à RM6, machines à états, matching, transactions. |
| Persistance | JPA (Hibernate fourni par WildFly) | Entités, requêtes JPQL, verrous. |
| Base | PostgreSQL | Contraintes d'intégrité, dernière protection contre la double réservation (section 9). |
| Intégrations | Interfaces `EmailService`, `StockageFichiers` | Isolées et remplaçables. Configurées par variables d'environnement. |

### 1.3 Choix techniques proposés

| Sujet | Choix | Raison simple |
|---|---|---|
| API Jakarta | `jakarta.jakartaee-api` **10.0.0** (scope `provided`) | C'est la cible du cahier. Elle tourne sur WildFly 41 (D13). |
| Authentification **[H8]** | **Jeton JWT** signé (HMAC-SHA256), envoyé dans l'en-tête `Authorization: Bearer …`. Il est vérifié par un `HttpAuthenticationMechanism` Jakarta Security. | Adapté à une application React séparée. Pas de cookie, donc pas de risque CSRF. Rien de propre à Spring. |
| Mots de passe | `Pbkdf2PasswordHash` (fourni par Jakarta Security) | Hachage robuste, sans bibliothèque externe. |
| Durée du jeton **[H9]** | 8 heures, pas de renouvellement en V1 | Simple, et suffisant pour une démonstration. |
| Migrations **[H10]** | Scripts SQL numérotés (`database/migrations/V001__schema.sql`, …), appliqués par un script PowerShell via `psql`, avec une table `schema_version` | Versionné et sans dépendance supplémentaire. Évite un risque de compatibilité entre un outil de migration et PostgreSQL 19, qui est très récent. |
| Expiration | Timer EJB `@Schedule` toutes les 15 min **[H11]** + vérification au moment d'accepter une offre | La règle D6 est respectée même si le timer est en retard. |
| Notifications | Événement CDI observé `AFTER_SUCCESS` (après le commit), puis envoi asynchrone | Un e-mail qui échoue n'annule jamais l'opération métier. |
| Frontend | React + Vite, React Router, `react-leaflet` | Léger et standard. Leaflet affiche les tuiles OSM (D1). |
| Tests | JUnit 5 + Mockito (unitaires) ; REST-assured sur WildFly local + base `fretoptim_test` (intégration) | Pas de Docker. Les tests d'intégration utilisent le vrai serveur et la vraie base. |

### 1.4 Structure du dépôt

```
FretOptim/
├── CLAUDE.md, README.md, .env.example
├── docs/            cahier des charges, DECISIONS.md, CONCEPTION.md
├── database/        migrations/, seed/ (référentiels + comptes ENSIASD), scripts PowerShell
├── backend/         projet Maven → fretoptim.war
├── frontend/        projet React (Vite)
└── scripts/         configuration de WildFly (CLI), démarrage et arrêt local
```
> ⚠️ Aujourd'hui, `README.md` est un **dossier vide**. Il sera remplacé par un fichier au lot 0, avec ton accord.

### 1.5 Variables d'environnement (jamais dans Git)

`FRETOPTIM_DB_URL`, `FRETOPTIM_DB_USER`, `FRETOPTIM_DB_PASSWORD`, `FRETOPTIM_JWT_SECRET`, `FRETOPTIM_UPLOAD_DIR`, `FRETOPTIM_MAIL_MODE` (`log` ou `smtp`), `FRETOPTIM_SMTP_HOST`, `FRETOPTIM_SMTP_PORT`, `FRETOPTIM_SMTP_USER`, `FRETOPTIM_SMTP_PASSWORD`, `FRETOPTIM_MAIL_FROM`, `FRETOPTIM_CORS_ORIGIN`, `FRETOPTIM_DEMO_ACCOUNTS` (`true`/`false`).

---

## 2. Cas d'utilisation

```mermaid
flowchart LR
  V(["👤 Visiteur"])
  C(["👤 Chargeur"])
  T(["👤 Transporteur"])
  A(["👤 Admin"])
  S(["⏱ Système (timer)"])

  subgraph FretOptim
    UC1["S'inscrire (entreprise + utilisateur)"]
    UC2["Se connecter / se déconnecter"]
    UC3["Déposer des pièces justificatives"]
    UC4["Publier une demande de transport"]
    UC5["Consulter et comparer les offres"]
    UC6["Accepter une offre"]
    UC7["Annuler une demande / mission (avant CHARGÉE)"]
    UC8["Suivre une mission et son historique"]
    UC9["Évaluer le transporteur (1 à 5)"]
    UC10["Gérer camions et chauffeurs"]
    UC11["Publier des disponibilités"]
    UC12["Consulter les demandes compatibles"]
    UC13["Envoyer une offre"]
    UC14["Mettre à jour le statut d'une mission"]
    UC15["Déclarer un incident"]
    UC16["Valider / refuser entreprises, documents, chauffeurs"]
    UC17["Gérer les référentiels"]
    UC18["Superviser demandes, offres, missions, incidents"]
    UC19["Statistiques et journal d'audit"]
    UC20["Faire expirer les demandes"]
  end

  V --> UC1
  C --> UC2 & UC3 & UC4 & UC5 & UC6 & UC7 & UC8 & UC9 & UC15
  T --> UC2 & UC3 & UC10 & UC11 & UC12 & UC13 & UC14 & UC8 & UC15
  A --> UC2 & UC16 & UC17 & UC18 & UC19
  S --> UC20
```

Le chauffeur n'est **pas** un acteur : c'est une fiche gérée par le transporteur (D4).

---

## 3. Diagramme de classes (métier)

```mermaid
classDiagram
  direction LR

  class Entreprise {
    Long id
    String raisonSociale
    String numeroRC
    String telephone
    String email
    String adresse
    TypeEntreprise type
    StatutValidation statut
    String motifRefus
    Instant dateDecision
  }
  class Utilisateur {
    Long id
    String email
    String motDePasseHash
    String nomComplet
    Role role
    boolean actif
  }
  class Chauffeur {
    Long id
    String nom
    String prenom
    String numeroIdentite
    String numeroPermis
    String categoriePermis
    LocalDate expirationPermis
    StatutValidation statut
  }
  class Camion {
    Long id
    String immatriculation
    BigDecimal capaciteKg
    BigDecimal volumeM3
    EtatCamion etat
    long version
  }
  class Disponibilite {
    Long id
    LocalDate dateDebut
    LocalDate dateFin
    BigDecimal capaciteDisponibleKg
  }
  class Ville {
    Long id
    String nom
    BigDecimal latitude
    BigDecimal longitude
  }
  class TypeCamion {
    Long id
    String code
    String libelle
  }
  class CategorieMarchandise {
    Long id
    String libelle
    String contraintes
  }
  class TypeDocument {
    Long id
    String code
    String libelle
    CibleDocument cible
    boolean obligatoire
  }
  class Document {
    Long id
    String nomOriginal
    String nomStockage
    String typeMime
    long tailleOctets
    StatutValidation statut
    Instant dateDepot
    String motif
  }
  class DemandeTransport {
    Long id
    String descriptionMarchandise
    BigDecimal poidsKg
    BigDecimal volumeM3
    LocalDate dateChargement
    LocalDate dateLivraisonSouhaitee
    String contraintes
    StatutDemande statut
    Instant dateExpiration
    long version
  }
  class Offre {
    Long id
    BigDecimal prix
    String commentaire
    Instant dateProposition
    StatutOffre statut
    long version
  }
  class Mission {
    Long id
    StatutMission statut
    LocalDate dateDebut
    LocalDate dateFin
    long version
  }
  class HistoriqueStatut {
    Long id
    StatutMission statutAvant
    StatutMission statutApres
    Instant dateHeure
    String commentaire
  }
  class Evaluation {
    Long id
    int note
    String commentaire
    Instant date
  }
  class Incident {
    Long id
    String description
    Instant dateHeureIncident
    Instant dateDeclaration
  }
  class JournalAudit {
    Long id
    Instant dateHeure
    String action
    String typeObjet
    Long objetId
    String details
  }

  Entreprise "1" -- "1..*" Utilisateur : emploie
  Entreprise "1" -- "0..*" Camion : possède
  Entreprise "1" -- "0..*" Chauffeur : gère
  Entreprise "1" -- "0..*" Document : dépose
  Camion "1" -- "0..*" Disponibilite
  Camion "*" -- "1" TypeCamion
  Camion "*" -- "1" Ville : villeActuelle
  Disponibilite "*" -- "1" Ville : départ
  Disponibilite "*" -- "0..1" Ville : destination
  CategorieMarchandise "*" -- "*" TypeCamion : compatible
  CategorieMarchandise "*" -- "*" TypeDocument : exige
  Document "*" -- "1" TypeDocument
  Document "*" -- "0..1" Camion
  Document "*" -- "0..1" Chauffeur
  Entreprise "1" -- "0..*" DemandeTransport : chargeur
  DemandeTransport "*" -- "1" CategorieMarchandise
  DemandeTransport "*" -- "0..1" TypeCamion : requis
  DemandeTransport "*" -- "2" Ville : départ/arrivée
  DemandeTransport "1" -- "0..*" Offre
  Offre "*" -- "1" Entreprise : transporteur
  Offre "*" -- "1" Camion : proposé
  Offre "1" -- "0..1" Mission : acceptée
  Mission "*" -- "1" Camion
  Mission "*" -- "0..1" Chauffeur
  Mission "1" -- "1..*" HistoriqueStatut
  Mission "1" -- "0..1" Evaluation
  Mission "1" -- "0..*" Incident
  JournalAudit "*" -- "0..1" Utilisateur : auteur
```

**Choix expliqués**
- **On distingue l'utilisateur de l'entreprise** (cahier, section 6). C'est l'**entreprise** qui est validée, et ses utilisateurs en héritent **[H4]**. Le champ `actif` de l'utilisateur sert seulement à désactiver une personne, par exemple les comptes ENSIASD hors démonstration (section 18.2). Un ADMIN n'est rattaché à aucune entreprise.
- Les **pièces justificatives sont paramétrables** (D9). La table `TypeDocument` dit si une pièce concerne l'entreprise, le chauffeur, le camion ou la marchandise. La liste réelle sera saisie par l'admin. **Aucune pièce n'est inventée** : la base démarre avec une liste vide.
- Le **groupage est en V2**. Une mission réserve donc **tout le camion** pour sa période. La capacité de la disponibilité n'est pas « consommée » partiellement.
- La **position simulée** (D3) n'est pas stockée. Le frontend la calcule à partir du statut de la mission et des coordonnées des villes, et l'affiche avec la mention « Position simulée ».

---

## 4. Modèle relationnel PostgreSQL

Conventions :
- noms en `snake_case` ;
- clés `BIGINT GENERATED ALWAYS AS IDENTITY` ;
- montants en `NUMERIC(12,2)`, poids en `NUMERIC(10,2)` ;
- dates métier en `DATE` ; horodatages en `TIMESTAMPTZ` ;
- fuseau métier `Africa/Casablanca`, appliqué dans le code.

```mermaid
erDiagram
  entreprise ||--o{ utilisateur : "emploie"
  entreprise ||--o{ camion : "possède"
  entreprise ||--o{ chauffeur : "gère"
  entreprise ||--o{ document : "dépose"
  type_document ||--o{ document : "type"
  camion ||--o{ document : "concerne"
  chauffeur ||--o{ document : "concerne"
  type_camion ||--o{ camion : "type"
  ville ||--o{ camion : "ville actuelle"
  camion ||--o{ disponibilite : "a"
  ville ||--o{ disponibilite : "départ / destination"
  categorie_marchandise ||--o{ categorie_type_camion : ""
  type_camion ||--o{ categorie_type_camion : ""
  categorie_marchandise ||--o{ categorie_type_document : ""
  type_document ||--o{ categorie_type_document : ""
  entreprise ||--o{ demande_transport : "publie"
  categorie_marchandise ||--o{ demande_transport : ""
  demande_transport ||--o{ offre : "reçoit"
  camion ||--o{ offre : "proposé"
  offre ||--o| mission : "devient"
  demande_transport ||--o{ mission : ""
  camion ||--o{ mission : "réservé"
  chauffeur ||--o{ mission : "affecté"
  mission ||--|{ historique_statut : ""
  mission ||--o| evaluation : ""
  mission ||--o{ incident : ""
  utilisateur ||--o{ journal_audit : "auteur"
```

### 4.1 Tables

| Table | Colonnes principales | Contraintes importantes |
|---|---|---|
| `entreprise` | id, raison_sociale, numero_rc, telephone, email, adresse, ville_id → ville, type (`CHARGEUR`/`TRANSPORTEUR`), statut (`EN_ATTENTE`/`VALIDE`/`REFUSE`), motif_refus, date_decision, validateur_id → utilisateur, date_creation, version | `numero_rc` UNIQUE ; motif obligatoire si `REFUSE` (CHECK) |
| `utilisateur` | id, email, mot_de_passe_hash, nom_complet, role (`CHARGEUR`/`TRANSPORTEUR`/`ADMIN`), entreprise_id → entreprise (NULL pour ADMIN), actif, date_creation | UNIQUE sur `lower(email)` (login insensible à la casse, section 18.2) ; CHECK : `entreprise_id` NULL ⇔ role = ADMIN |
| `ville` | id, nom, latitude, longitude | `nom` UNIQUE |
| `type_camion` | id, code, libelle, actif | `code` UNIQUE |
| `categorie_marchandise` | id, libelle, contraintes (texte), actif | `libelle` UNIQUE |
| `categorie_type_camion` | categorie_id, type_camion_id | clé primaire composée |
| `type_document` | id, code, libelle, cible (`ENTREPRISE`/`CHAUFFEUR`/`CAMION`/`MARCHANDISE`), obligatoire, actif | `code` UNIQUE ; **table vide au départ** (D9) |
| `categorie_type_document` | categorie_id, type_document_id | clé primaire composée |
| `document` | id, type_document_id, entreprise_id, camion_id NULL, chauffeur_id NULL, nom_original, nom_stockage (UUID), type_mime, taille_octets, statut, date_depot, validateur_id, date_decision, motif | `nom_stockage` UNIQUE ; motif obligatoire si `REFUSE` |
| `chauffeur` | id, entreprise_id, nom, prenom, numero_identite, numero_permis, categorie_permis, expiration_permis, statut, motif, date_creation | UNIQUE (entreprise_id, numero_permis) |
| `camion` | id, entreprise_id, immatriculation, type_camion_id, capacite_kg, volume_m3, ville_actuelle_id, etat (`ACTIF`/`INDISPONIBLE`) **[H12]**, version | `immatriculation` UNIQUE ; capacite_kg > 0 ; volume_m3 > 0 |
| `disponibilite` | id, camion_id, ville_depart_id, ville_destination_id NULL, date_debut, date_fin, capacite_disponible_kg, date_creation | date_fin ≥ date_debut ; capacité > 0 |
| `demande_transport` | id, entreprise_id (chargeur), auteur_id, categorie_id, description_marchandise, poids_kg, volume_m3 NULL, ville_depart_id, adresse_depart, ville_arrivee_id, adresse_arrivee, date_chargement, date_livraison_souhaitee **[H13]**, type_camion_requis_id NULL, contraintes, statut, date_publication, date_expiration (TIMESTAMPTZ), version | poids > 0 ; date_livraison ≥ date_chargement |
| `offre` | id, demande_id, entreprise_id (transporteur), camion_id, prix, commentaire, date_proposition, statut, version | prix > 0 ; **index UNIQUE partiel** : une seule offre `ACCEPTEE` par demande (RM4) ; UNIQUE partiel (demande_id, entreprise_id) WHERE statut = 'EN_ATTENTE' **[H14]** |
| `mission` | id, demande_id, offre_id, camion_id, chauffeur_id NULL, statut, date_debut, date_fin, date_creation, version | `offre_id` UNIQUE ; **contrainte d'exclusion** contre le chevauchement (section 9) |
| `historique_statut` | id, mission_id, statut_avant NULL, statut_apres, date_heure, commentaire, auteur_id NULL (NULL = système) | — |
| `evaluation` | id, mission_id, auteur_id, note, commentaire, date | `mission_id` UNIQUE (une seule fois, RM6) ; note entre 1 et 5 |
| `incident` | id, mission_id, auteur_id, description, date_heure_incident, date_declaration | — (aucune colonne « responsable », D10) |
| `journal_audit` | id, date_heure, utilisateur_id NULL, action, type_objet, objet_id, details | lignes jamais modifiées ni supprimées par l'application |
| `schema_version` | version, description, date_application | gérée par le script de migration |

### 4.2 Données initiales (seed)
- **Comptes ENSIASD** (D12) : 1 ADMIN ; 1 CHARGEUR rattaché à une entreprise de démonstration **déjà VALIDE** ; 1 TRANSPORTEUR rattaché à une entreprise de démonstration **déjà VALIDE**. Mot de passe haché. Ils sont créés seulement si `FRETOPTIM_DEMO_ACCOUNTS=true`.
- **Référentiels minimaux pour la démonstration**, clairement identifiés comme des exemples :
  - villes : Agadir, Casablanca et quelques autres, avec leurs coordonnées ;
  - types de camion : frigorifique, plateau, bétaillère… ;
  - catégories : produits périssables, marchandise fragile, animaux vivants, avec leurs types de camion compatibles.
  Tout est modifiable par l'admin.
- **Données du scénario** Agadir → Casablanca : un camion frigorifique de 20 t et sa disponibilité. Elles sont marquées comme données de démonstration.

---

## 5. Droits par rôle

Légende : ✅ autorisé · 🔒 seulement sur **ses propres** données (celles de son entreprise) · ❌ interdit.
« Validée » = l'entreprise a le statut `VALIDE` (RM1).

| Action | Visiteur | Chargeur | Transporteur | Admin |
|---|:-:|:-:|:-:|:-:|
| S'inscrire | ✅ | – | – | – |
| Voir / modifier le profil de son entreprise | ❌ | 🔒 | 🔒 | ✅ (voir) |
| Déposer / voir des pièces justificatives | ❌ | 🔒 | 🔒 | ✅ (voir) |
| Valider / refuser entreprise, document, chauffeur (motif obligatoire si refus) | ❌ | ❌ | ❌ | ✅ |
| Gérer les référentiels | ❌ | ❌ | ❌ | ✅ |
| Lire les référentiels (villes, types, catégories) | ✅ | ✅ | ✅ | ✅ |
| Créer / modifier une demande | ❌ | 🔒 + validée | ❌ | ❌ |
| Annuler une demande ou une mission (avant CHARGÉE, D7) | ❌ | 🔒 | ❌ | ❌ |
| Voir les offres d'une demande | ❌ | 🔒 | ❌ (seulement les siennes) | ✅ |
| Accepter une offre | ❌ | 🔒 + validée | ❌ | ❌ |
| Gérer camions, chauffeurs, disponibilités | ❌ | ❌ | 🔒 | ✅ (voir) |
| Voir les demandes compatibles (matching) | ❌ | ❌ | 🔒 (ses camions) | ✅ |
| Envoyer une offre | ❌ | ❌ | 🔒 + validée | ❌ |
| Affecter un chauffeur, changer le statut d'une mission | ❌ | ❌ | 🔒 | ❌ |
| Clôturer une mission livrée **[H3]** | ❌ | 🔒 | ❌ | ❌ |
| Voir une mission et son historique | ❌ | 🔒 | 🔒 | ✅ |
| Déclarer un incident **[H6]** | ❌ | 🔒 | 🔒 | ❌ |
| Évaluer le transporteur (1 fois, après livraison) | ❌ | 🔒 | ❌ | ❌ |
| Statistiques, journal d'audit, utilisateurs | ❌ | ❌ | ❌ | ✅ |

Règles appliquées partout côté serveur :
- l'accès à une ressource d'une autre entreprise renvoie **404**, pour ne pas révéler qu'elle existe ;
- une entreprise non validée qui tente de publier une demande ou une offre reçoit **403** avec le message « entreprise non validée ».

---

## 6. Statuts et transitions

### 6.1 Entreprise, document, chauffeur (D8)

```mermaid
stateDiagram-v2
  [*] --> EN_ATTENTE : inscription / dépôt
  EN_ATTENTE --> VALIDE : admin valide
  EN_ATTENTE --> REFUSE : admin refuse (motif obligatoire)
  REFUSE --> EN_ATTENTE : nouvelle soumission [H15]
```

### 6.2 Demande de transport **[H1]**

```mermaid
stateDiagram-v2
  [*] --> PUBLIEE : chargeur validé publie
  PUBLIEE --> ATTRIBUEE : chargeur accepte une offre
  PUBLIEE --> EXPIREE : système, fin du jour de chargement (D6)
  PUBLIEE --> ANNULEE : chargeur annule (D7)
  ATTRIBUEE --> ANNULEE : chargeur annule, mission encore ATTRIBUEE (D7) [H2]
  ATTRIBUEE --> CLOTUREE : mission clôturée
  EXPIREE --> [*]
  ANNULEE --> [*]
  CLOTUREE --> [*]
```
- **Pas de statut « brouillon » en V1** **[H1]**. Le cahier écrit « brouillon éventuel » ; ce statut pourra être ajouté plus tard.
- Une fois la demande ATTRIBUEE, l'avancement (CHARGÉE, EN_TRANSIT, LIVRÉE) est porté par la **mission**. Le tableau de bord du chargeur affiche le statut de la mission. C'est ce qui résout la contradiction n°4 relevée sur les statuts mélangés.
- **Modification** d'une demande : seulement si elle est PUBLIEE et n'a reçu **aucune offre** **[H16]**.

### 6.3 Offre (RM4) **[H5]**

```mermaid
stateDiagram-v2
  [*] --> EN_ATTENTE : transporteur validé propose
  EN_ATTENTE --> ACCEPTEE : chargeur accepte
  EN_ATTENTE --> NON_RETENUE : une autre offre est acceptée
  EN_ATTENTE --> NON_RETENUE : demande expirée ou annulée
  ACCEPTEE --> NON_RETENUE : demande annulée avant CHARGÉE [H2]
```
- Un seul statut pour les offres écartées : **`NON_RETENUE`** **[H5]**.
- Retirer ou modifier une offre n'est **pas prévu** par le cahier, donc ce n'est pas fait en V1.

### 6.4 Mission

```mermaid
stateDiagram-v2
  [*] --> ATTRIBUEE : créée lors de l'acceptation
  ATTRIBUEE --> CHARGEE : transporteur (chauffeur affecté requis) [H7]
  CHARGEE --> EN_TRANSIT : transporteur
  EN_TRANSIT --> LIVREE : transporteur
  LIVREE --> CLOTUREE : chargeur confirme [H3]
  ATTRIBUEE --> ANNULEE : chargeur annule (D7)
  CLOTUREE --> [*]
  ANNULEE --> [*]
```

| Transition | Qui | Conditions vérifiées côté serveur | Effets |
|---|---|---|---|
| (création) → ATTRIBUEE | système, lors de l'acceptation | voir section 9 | historique n°1, e-mails |
| ATTRIBUEE → CHARGEE | transporteur propriétaire | un chauffeur est affecté **[H7]** | historique, e-mail au chargeur |
| CHARGEE → EN_TRANSIT | transporteur propriétaire | — | historique, e-mail |
| EN_TRANSIT → LIVREE | transporteur propriétaire | — | historique, e-mail ; l'évaluation devient possible |
| LIVREE → CLOTUREE | chargeur propriétaire **[H3]** | — | historique ; la demande passe à CLOTUREE |
| ATTRIBUEE → ANNULEE | chargeur propriétaire (D7) | statut actuel = ATTRIBUEE | historique ; demande → ANNULEE ; offre → NON_RETENUE ; **camion libéré** ; audit ; e-mail |

- Toute autre transition est refusée avec **409** (« transition interdite »). On ne peut ni sauter une étape ni revenir en arrière.
- Chaque changement est enregistré dans `historique_statut` (date, auteur, commentaire) et dans `journal_audit`.
- L'évaluation est autorisée si la mission est **LIVREE ou CLOTUREE**, une seule fois (RM6).

---

## 7. Diagrammes de séquence

### 7.1 Inscription et validation par l'admin

```mermaid
sequenceDiagram
  actor U as Visiteur
  participant F as React
  participant R as AuthResource
  participant S as InscriptionService (EJB)
  participant DB as PostgreSQL
  participant M as EmailService
  actor A as Admin

  U->>F: remplit le formulaire (entreprise + utilisateur)
  F->>R: POST /api/auth/register
  R->>R: Bean Validation (400 si invalide)
  R->>S: inscrire(dto)
  S->>DB: INSERT entreprise (EN_ATTENTE) + utilisateur (mot de passe haché)
  S-->>R: 201 Created
  U->>F: dépose ses pièces
  F->>R: POST /api/documents (multipart)
  Note over R,S: contrôle de la taille, du type MIME et de l'extension ; nom aléatoire ; stockage hors du WAR
  A->>F: ouvre « Comptes en attente »
  F->>R: POST /api/admin/companies/{id}/validate
  R->>S: valider(id, admin)
  S->>DB: UPDATE entreprise → VALIDE + INSERT journal_audit
  S-->>M: événement (après commit)
  M-->>U: e-mail « compte validé »
```

### 7.2 Publication d'une demande et matching

```mermaid
sequenceDiagram
  actor C as Chargeur
  participant R as DemandeResource
  participant S as DemandeService (EJB)
  participant MT as MatchingService
  participant DB as PostgreSQL
  participant M as EmailService

  C->>R: POST /api/transport-requests
  R->>S: publier(dto, utilisateur)
  S->>S: RM1 : entreprise VALIDE ? sinon 403
  S->>DB: INSERT demande (PUBLIEE, date_expiration = fin du jour de chargement, Africa/Casablanca)
  S->>MT: camionsCompatibles(demande)
  MT->>DB: disponibilités + camions + missions qui chevauchent
  MT-->>S: liste (camion, critères OK / KO)
  S-->>M: événement « nouvelle demande compatible » (après commit)
  M-->>M: e-mail aux transporteurs concernés
  S-->>R: 201 Created
```

### 7.3 Envoi d'une offre

```mermaid
sequenceDiagram
  actor T as Transporteur
  participant R as OffreResource
  participant S as OffreService (EJB)
  participant MT as MatchingService
  participant DB as PostgreSQL

  T->>R: POST /api/transport-requests/{id}/offers {camionId, prix, commentaire}
  R->>S: proposer(...)
  S->>S: RM1 : entreprise VALIDE ? (403) ; camion de mon entreprise ? (404)
  S->>DB: demande PUBLIEE ? (sinon 409)
  S->>MT: evaluer(demande, camion)
  MT-->>S: compatible ? (sinon 409 + motifs)
  S->>DB: INSERT offre (EN_ATTENTE)
  S-->>R: 201 Created
  Note over S: e-mail « nouvelle offre » au chargeur, après commit
```

### 7.4 Acceptation d'une offre (transaction unique)

```mermaid
sequenceDiagram
  actor C as Chargeur
  participant R as OffreResource
  participant S as AcceptationService (EJB, REQUIRED)
  participant DB as PostgreSQL
  participant M as EmailService

  C->>R: POST /api/offers/{id}/accept
  R->>S: accepter(offreId, utilisateur)
  activate S
  S->>DB: lire offre + demande (version JPA)
  S->>S: chargeur propriétaire ? entreprise VALIDE ? demande PUBLIEE et non expirée ? offre EN_ATTENTE ?
  S->>DB: SELECT camion ... FOR UPDATE (verrou pessimiste)
  S->>DB: chevauchement avec une mission non annulée du camion ?
  alt conflit
    S-->>R: ConflitException → 409
  else libre
    S->>DB: offre → ACCEPTEE ; autres offres → NON_RETENUE
    S->>DB: demande → ATTRIBUEE (version +1)
    S->>DB: INSERT mission (ATTRIBUEE, date_debut, date_fin)
    S->>DB: INSERT historique_statut + journal_audit
    S-->>R: 201 Created (mission)
  end
  deactivate S
  Note over S,DB: COMMIT. La contrainte d'exclusion PostgreSQL est le dernier filet de sécurité.
  S-->>M: événements après commit : acceptée / non retenue
```

### 7.5 Mise à jour d'une mission

```mermaid
sequenceDiagram
  actor T as Transporteur
  participant R as MissionResource
  participant S as MissionService (EJB)
  participant SM as MachineEtatsMission
  participant DB as PostgreSQL

  T->>R: POST /api/missions/{id}/status {statut: CHARGEE, commentaire}
  R->>S: changerStatut(...)
  S->>DB: lire mission (+ version)
  S->>S: mission de mon entreprise ? (sinon 404)
  S->>SM: transitionAutorisee(ATTRIBUEE → CHARGEE, TRANSPORTEUR) ?
  SM-->>S: oui, si un chauffeur est affecté
  S->>DB: UPDATE mission + INSERT historique_statut + journal_audit
  S-->>R: 200 OK
  Note over S: e-mail « changement de statut » au chargeur, après commit
```

---

## 8. Endpoints REST

**Règles communes**
- Préfixe `/api`, format JSON. **Seuls des DTO** sont exposés, jamais les entités JPA.
- Pagination des listes : `?page=0&size=20`. Réponse : `{ items, total, page, size }`.
- Format des erreurs : `{ "code": "ENTREPRISE_NON_VALIDEE", "message": "…", "details": [ { "champ": "poidsKg", "message": "…" } ] }`.
- Codes HTTP :

| Code | Utilisé quand |
|---|---|
| 200 | lecture ou modification réussie |
| 201 | création réussie |
| 204 | succès sans contenu à renvoyer |
| 400 | données invalides (Bean Validation) |
| 401 | pas de jeton, ou jeton expiré |
| 403 | mauvais rôle, ou entreprise non validée (RM1) |
| 404 | ressource introuvable, **ou** appartenant à une autre entreprise |
| 409 | conflit : transition interdite, double réservation, offre déjà acceptée, évaluation déjà faite |
| 500 | erreur interne, avec un message générique et sans détail technique |

Le code **422 n'est pas utilisé** : 400 et 409 suffisent.

### 8.1 Authentification et compte
| Méthode | Route | Rôle | Description | Codes |
|---|---|---|---|---|
| GET | `/api/health` | public | État du serveur et de la base | 200, 503 |
| POST | `/api/auth/register` | public | Inscription entreprise + premier utilisateur | 201, 400, 409 (email ou RC déjà utilisé) |
| POST | `/api/auth/login` | public | Renvoie le jeton et le profil (email insensible à la casse) | 200, 401 |
| GET | `/api/auth/me` | connecté | Profil, rôle, statut de l'entreprise | 200, 401 |

La déconnexion se fait côté client, en supprimant le jeton : le serveur ne garde pas de session.

### 8.2 Entreprise, documents, référentiels publics
| Méthode | Route | Rôle | Description |
|---|---|---|---|
| GET / PUT | `/api/companies/me` | CHARGEUR, TRANSPORTEUR | Voir / modifier son entreprise |
| GET | `/api/document-types?cible=` | connecté | Types de pièces paramétrés |
| POST | `/api/documents` | CHARGEUR, TRANSPORTEUR | Dépôt multipart (`typeDocumentId`, `camionId?`, `chauffeurId?`, fichier) → 201, 400, 404 |
| GET | `/api/documents` | CHARGEUR, TRANSPORTEUR | Mes documents et leur statut |
| GET | `/api/documents/{id}/file` | propriétaire, ADMIN | Télécharger le fichier |
| GET | `/api/cities`, `/api/truck-types`, `/api/cargo-categories` | public | Référentiels (utiles dès l'inscription) |

### 8.3 Flotte (transporteur)
| Méthode | Route | Description |
|---|---|---|
| GET / POST | `/api/trucks` | Lister / ajouter mes camions |
| GET / PUT | `/api/trucks/{id}` | Détail / modifier |
| GET / POST | `/api/drivers` | Lister / ajouter mes chauffeurs |
| GET / PUT | `/api/drivers/{id}` | Détail / modifier |
| GET / POST | `/api/availabilities` | Lister / publier mes disponibilités |
| PUT / DELETE | `/api/availabilities/{id}` | Modifier / supprimer |

### 8.4 Demandes, matching, offres
| Méthode | Route | Rôle | Description | Codes |
|---|---|---|---|---|
| POST | `/api/transport-requests` | CHARGEUR validé | Publier | 201, 400, 403 |
| GET | `/api/transport-requests?statut=` | CHARGEUR | Mes demandes | 200 |
| GET | `/api/transport-requests/{id}` | CHARGEUR propriétaire, ADMIN, TRANSPORTEUR si compatible ou s'il a fait une offre | Détail | 200, 404 |
| PUT | `/api/transport-requests/{id}` | CHARGEUR propriétaire | Modifier (PUBLIEE et sans offre) **[H16]** | 200, 409 |
| POST | `/api/transport-requests/{id}/cancel` | CHARGEUR propriétaire | Annuler (D7) ; annule aussi la mission si elle est ATTRIBUEE | 200, 409 |
| GET | `/api/transport-requests/compatible?ville=&date=&typeCamion=&capaciteMin=` | TRANSPORTEUR | Demandes compatibles avec mes camions | 200 |
| GET | `/api/matching/requests/{id}` | TRANSPORTEUR (ses camions), ADMIN (tous) | Résultat expliqué : critères OK / KO par camion | 200, 404 |
| POST | `/api/transport-requests/{id}/offers` | TRANSPORTEUR validé | Envoyer une offre | 201, 403, 409 |
| GET | `/api/transport-requests/{id}/offers` | CHARGEUR propriétaire, ADMIN | Offres reçues (transporteur, camion, prix, date, commentaire) | 200 |
| GET | `/api/offers/mine` | TRANSPORTEUR | Mes offres envoyées | 200 |
| POST | `/api/offers/{id}/accept` | CHARGEUR propriétaire validé | Acceptation atomique, crée la mission | 201, 403, 404, **409** |

### 8.5 Missions, incidents, évaluations
| Méthode | Route | Rôle | Description | Codes |
|---|---|---|---|---|
| GET | `/api/missions?statut=` | CHARGEUR, TRANSPORTEUR | Mes missions | 200 |
| GET | `/api/missions/{id}` | parties de la mission, ADMIN | Détail | 200, 404 |
| PUT | `/api/missions/{id}/driver` | TRANSPORTEUR | Affecter un chauffeur de mon entreprise **[H7]** | 200, 404, 409 |
| POST | `/api/missions/{id}/status` | TRANSPORTEUR, ou CHARGEUR pour CLOTUREE | Changer le statut | 200, 409 |
| GET | `/api/missions/{id}/history` | parties, ADMIN | Historique des statuts | 200 |
| POST / GET | `/api/missions/{id}/incidents` | parties de la mission (GET aussi ADMIN) | Déclarer / lister les incidents **[H6]** | 201, 200 |
| POST | `/api/missions/{id}/review` | CHARGEUR propriétaire | Évaluer (1 à 5, une seule fois, mission LIVREE ou CLOTUREE) | 201, 409 |
| GET | `/api/reviews/mine` | CHARGEUR (données), TRANSPORTEUR (reçues) | Mes évaluations | 200 |

### 8.6 Administration (rôle ADMIN)
| Méthode | Route | Description |
|---|---|---|
| GET | `/api/admin/companies?statut=EN_ATTENTE` | Comptes en attente |
| GET | `/api/admin/companies/{id}` | Détail, avec documents, utilisateurs et chauffeurs |
| POST | `/api/admin/companies/{id}/validate` · `/reject` `{motif}` | Valider / refuser (audit) |
| POST | `/api/admin/documents/{id}/validate` · `/reject` `{motif}` | Idem pour un document |
| POST | `/api/admin/drivers/{id}/validate` · `/reject` `{motif}` | Idem pour un chauffeur (permis) |
| GET / PATCH | `/api/admin/users` · `/api/admin/users/{id}` `{actif}` | Lister / activer ou désactiver un utilisateur |
| POST / PUT / DELETE | `/api/admin/cities`, `/api/admin/truck-types`, `/api/admin/cargo-categories`, `/api/admin/document-types` (+ `/{id}`) | Référentiels. Un élément déjà utilisé est **désactivé** et non supprimé. |
| GET | `/api/admin/transport-requests`, `/api/admin/offers`, `/api/admin/missions`, `/api/admin/reviews`, `/api/admin/incidents` | Supervision (filtres + pagination) |
| GET | `/api/admin/dashboard` | Statistiques : demandes par statut, missions, taux d'attribution, offres, comptes validés |
| GET | `/api/admin/audit?action=&du=&au=` | Journal d'audit |

---

## 9. Éviter la double réservation d'un camion

**Le problème.** Deux chargeurs acceptent au même moment deux offres qui proposent **le même camion** sur des dates qui se chevauchent. Sans protection, les deux missions seraient créées (RM3 violée).

**La solution, en 4 protections successives :**

1. **Une seule transaction JTA.** `AcceptationService.accepter()` est une méthode d'EJB (transaction `REQUIRED`). Toutes les étapes de la séquence 7.4 réussissent ensemble ou échouent ensemble : on ne peut jamais avoir une offre acceptée sans mission, ni l'inverse.

2. **Verrou pessimiste sur le camion.**
   `em.find(Camion.class, id, LockModeType.PESSIMISTIC_WRITE)` se traduit par `SELECT … FOR UPDATE`.
   La deuxième acceptation qui concerne ce camion **attend** que la première soit terminée. Elle relit ensuite les missions, voit le chevauchement et répond **409**.
   Ce verrou bloque seulement ce camion, pas toute la table.

3. **Verrou optimiste (`@Version`) sur `demande_transport` et `offre`.** Si deux offres de la **même demande** sont acceptées en même temps (deux onglets, double clic), la deuxième échoue avec `OptimisticLockException`, traduite en **409** (RM4).

4. **Filet de sécurité dans PostgreSQL.** Même si le code avait un défaut, la base refuserait les données incohérentes :
   ```sql
   CREATE EXTENSION IF NOT EXISTS btree_gist;   -- fournie avec PostgreSQL
   ALTER TABLE mission ADD CONSTRAINT mission_sans_chevauchement
     EXCLUDE USING gist (camion_id WITH =, daterange(date_debut, date_fin, '[]') WITH &&)
     WHERE (statut <> 'ANNULEE');
   CREATE UNIQUE INDEX offre_une_acceptee_par_demande
     ON offre (demande_id) WHERE statut = 'ACCEPTEE';
   ```
   La violation de l'une de ces contraintes est aussi traduite en **409**.

**Période réservée** : de `date_chargement` à `date_livraison_souhaitee` de la demande, **bornes incluses** **[H13]**. Une mission qui livre le jour J et une autre qui charge le même jour J **se chevauchent**. C'est un choix prudent **[H13]**, et c'est le cas « dates qui se touchent » à tester.

Une mission **ANNULEE** libère le camion : elle est exclue de la contrainte et des vérifications.

**Tests prévus** :
- test unitaire de la détection de chevauchement : bornes égales, dates qui se touchent, périodes disjointes ;
- test d'intégration de concurrence : 2 threads acceptent en même temps 2 offres pour le même camion → exactement 1 mission créée, l'autre reçoit 409 ;
- test du double clic : 2 acceptations de la même offre → 1 mission.

### 9.1 Règles du matching (rappel, cahier 3.5 et RM2)
Pour une demande donnée, un camion est **compatible** si **tous** les critères sont vrais. Chaque critère est renvoyé avec OK ou KO, pour que le résultat soit expliqué.

| # | Critère | Vérification |
|---|---|---|
| C1 | Type de camion | Le type du camion fait partie des types compatibles avec la catégorie ; et, si la demande impose un type, c'est ce type. |
| C2 | Capacité | `capacite_kg` du camion ≥ `poids_kg`, **et** `capacite_disponible_kg` de la disponibilité ≥ `poids_kg` (« capacité exactement égale » = compatible). |
| C2b | Volume **[H17]** | Si la demande indique un volume : `volume_m3` du camion ≥ volume demandé. |
| C3 | Ville | Ville de départ de la disponibilité = ville de départ de la demande ; si la disponibilité a une destination, elle doit être égale à la ville d'arrivée (D5). |
| C4 | Dates | `date_chargement` comprise dans [date_debut, date_fin] de la disponibilité ; une disponibilité dont la date est passée ne compte plus. |
| C5 | Camion libre | État `ACTIF`, et aucune mission non annulée qui chevauche la période. |
| C6 | Statut administratif | Entreprise transporteur `VALIDE` ; pièces **obligatoires** (paramétrées) du camion et de la catégorie au statut `VALIDE`. Tant que la liste paramétrée est vide, ce critère est automatiquement OK. |
| C7 | Contraintes de la marchandise | Couvertes par C1 (types compatibles avec la catégorie) et C6 (documents exigés par la catégorie). Le champ libre « contraintes » est affiché, mais **pas interprété automatiquement**. |

Pas d'IA ni de tarification dynamique (V2).

---

## 10. Hypothèses à valider

Chaque hypothèse ci-dessous est une **proposition**. Réponds par « OK » ou donne une correction.

| # | Sujet | Proposition |
|---|---|---|
| H1 | Statuts de la demande | PUBLIEE, ATTRIBUEE, EXPIREE, ANNULEE, CLOTUREE ; **pas de brouillon** en V1 ; l'avancement est porté par la mission. |
| H2 | Portée de l'annulation (D7) | L'annulation vaut pour la demande PUBLIEE **et** pour la mission encore ATTRIBUEE. Dans ce cas : mission et demande → ANNULEE, offre acceptée → NON_RETENUE, camion libéré. Ni le transporteur ni l'admin ne peuvent annuler en V1. |
| H3 | Clôture | C'est le **chargeur** qui fait passer la mission de LIVREE à CLOTUREE. |
| H4 | Objet validé | C'est l'**entreprise** qui est validée ; l'utilisateur a seulement un champ actif / inactif. |
| H5 | Offres écartées | Statut unique `NON_RETENUE`. Pas de retrait ni de modification d'une offre en V1. |
| H6 | Incidents | Déclarés par le chargeur ou le transporteur de la mission. Champs : description, date et heure de l'incident, auteur, date de déclaration. L'admin les consulte. Aucun champ « responsable ». |
| H7 | Chauffeur | Affecté **à la mission** par le transporteur, après l'acceptation. Il est **obligatoire pour passer à CHARGEE**, doit appartenir à l'entreprise et avoir le statut `VALIDE`. Pas de contrôle automatique « permis adapté au camion » tant que la règle n'est pas définie. |
| H8 | Authentification | JWT dans l'en-tête `Authorization`, vérifié par Jakarta Security. |
| H9 | Durée du jeton | 8 heures. |
| H10 | Migrations | Scripts SQL numérotés appliqués avec `psql` par un script PowerShell. |
| H11 | Expiration | Timer EJB toutes les 15 min, plus une vérification à chaque acceptation. |
| H12 | État d'un camion | `ACTIF` / `INDISPONIBLE`, modifiable par le transporteur. |
| H13 | Période de réservation | Une demande a une **date de livraison souhaitée** obligatoire. La mission réserve le camion du jour de chargement au jour de livraison, bornes incluses. Des dates qui se touchent sont considérées comme un chevauchement. |
| H14 | Une offre par transporteur | Une seule offre `EN_ATTENTE` par transporteur et par demande. |
| H15 | Refus | Une entreprise, un document ou un chauffeur refusé peut être resoumis (retour à EN_ATTENTE). |
| H16 | Modification d'une demande | Possible seulement si elle est PUBLIEE et n'a reçu aucune offre. |
| H17 | Volume | Si la demande indique un volume, le volume du camion doit être suffisant. |
| H18 | Fichiers | PDF, JPEG, PNG ; 5 Mo maximum (valeur configurable) ; noms UUID ; stockage dans `FRETOPTIM_UPLOAD_DIR`. |
| H19 | Carte OSM (D1) | Affichage seulement, avec Leaflet et les tuiles OSM. Les positions viennent des coordonnées des villes du référentiel. Le trajet est une ligne droite départ → arrivée, sans géocodage ni calcul d'itinéraire en V1. La position simulée (D3) est un marqueur placé selon le statut et marqué « Position simulée ». |
| H20 | Tests multi-entreprises | Les tests automatisés créent leurs propres entreprises dans une base séparée `fretoptim_test` ; la démonstration utilise uniquement les comptes ENSIASD. *(Reste aussi à confirmer par l'enseignant.)* |

---

## 11. Découpage du travail en lots

> **Numérotation réellement suivie** (demandes de l'équipe) :
> - **Lot 0** = lot 0 ci-dessous (squelette) — fait ;
> - **Lot 1** = lots 1 et 2 ci-dessous + validation des entreprises du lot 3 + frontend minimal (connexion, inscription, espaces, page admin) — fait ;
> - **Lot 2** = reste du lot 3 : pièces justificatives paramétrables, dépôt sécurisé, validation des documents, nouvelle soumission après refus (H15) ;
> - lots suivants : référentiels, flotte, demandes, matching, offres, missions, évaluations, notifications, statistiques, frontend complet, carte, livraison (ordre du tableau ci-dessous).

Chaque lot suit le même cycle :
1. annoncer les fichiers concernés et les tests prévus ;
2. coder ;
3. exécuter les tests et rapporter les résultats exacts ;
4. faire le contrôle de la section 14 du cahier ;
5. attendre ta validation avant le lot suivant.

| Lot | Contenu | Tests / critère de fin |
|---|---|---|
| **0 – Squelette** | `README.md` en fichier ; `.env.example` ; projet Maven WAR (Jakarta EE 10, `provided`) ; `persistence.xml` ; script CLI WildFly (module du pilote PostgreSQL + datasource lue dans les variables d'environnement) ; `GET /api/health` ; projet React (Vite) avec une page d'accueil ; scripts de démarrage et d'arrêt | WAR déployé sur WildFly 41 ; `/api/health` → 200 avec base OK ; `npm run dev` affiche la page |
| **1 – Base de données** | Script de migration ; V001 (schéma complet, contraintes, `btree_gist`) ; seed des référentiels de démonstration et des comptes ENSIASD | Base créée de zéro sans erreur ; contraintes vérifiées par des requêtes SQL de test |
| **2 – Sécurité** | Entités Utilisateur et Entreprise ; register, login, me ; JWT ; `Pbkdf2PasswordHash` ; `@RolesAllowed` ; gestion centralisée des erreurs (format JSON, codes HTTP) ; CORS | Login des 3 comptes ENSIASD (y compris avec une casse différente) ; 401, 403 ; mot de passe jamais en clair |
| **3 – Validation admin et documents** | Pièces paramétrables ; dépôt sécurisé ; validation / refus avec motif (entreprise, document, chauffeur) ; journal d'audit ; RM1 | Fichier trop gros ou mauvais type → 400 ; accès au fichier d'une autre entreprise → 404 ; refus sans motif → 400 |
| **4 – Référentiels** | CRUD admin : villes, types de camion, catégories (avec types compatibles et pièces exigées), types de document | Droits ADMIN ; désactivation au lieu de suppression |
| **5 – Flotte** | Camions, chauffeurs, disponibilités | Valeurs positives, dates cohérentes, isolation entre entreprises |
| **6 – Demandes** | Publication, modification, annulation d'une demande PUBLIEE, timer d'expiration | RM1 ; expiration en fin de journée Africa/Casablanca ; transitions interdites → 409 |
| **7 – Matching** | `MatchingService` (critères C1 à C7, résultat expliqué) ; demandes compatibles ; endpoint de matching | Tests unitaires : capacité égale, capacité insuffisante, dates qui se touchent, chevauchement, mauvais type, compte non validé, disponibilité expirée |
| **8 – Offres et acceptation** | Envoi d'offre ; acceptation atomique ; protections de la section 9 | **Test de concurrence** (1 seule mission) ; double clic ; RM4 |
| **9 – Missions** | Affectation du chauffeur ; machine à états ; historique ; annulation d'une mission ATTRIBUEE ; clôture ; incidents | Toutes les transitions interdites → 409 ; accès entre entreprises → 404 |
| **10 – Évaluations** | Note de 1 à 5, une seule fois, après livraison | Deuxième évaluation → 409 ; évaluation avant livraison → 409 |
| **11 – Notifications** | `EmailService` (modes log et smtp) ; événements après commit pour les 5 cas du cahier | Un échec SMTP n'annule pas la transaction ; mode log vérifié |
| **12 – Statistiques admin** | Tableau de bord, supervision, consultation de l'audit | Chiffres vérifiés sur un jeu de données connu |
| **13 – Frontend : socle** | Design system (couleurs, typographie, boutons, badges de statut, tableaux, modales) ; mises en page par rôle ; site public ; connexion et inscription ; gestion des états chargement / vide / erreur / interdit | Rendu vérifié en desktop et mobile |
| **14 – Frontend chargeur** | Tableau de bord, nouvelle demande (formulaire en étapes), mes demandes, offres reçues et comparaison, suivi, évaluation, profil | Parcours complet avec l'API réelle |
| **15 – Frontend transporteur** | Tableau de bord, flotte, chauffeurs, disponibilités, demandes compatibles (avec explications), mes offres, missions | Parcours complet avec l'API réelle |
| **16 – Frontend admin** | Validations, utilisateurs, référentiels, supervision, statistiques, audit | Parcours complet avec l'API réelle |
| **17 – Carte et simulation** | Leaflet + OSM, trajet de la mission, marqueur « Position simulée » | Mention « simulé » visible ; aucune prétention de GPS réel |
| **18 – Durcissement et livraison** | Scénario de bout en bout Agadir → Casablanca ; audit de sécurité ; README complet ; données de démonstration ; collection Postman ; rapport de tests ; contenu de la fiche du projet ; script de la vidéo ; archive `FretOptim.zip` ; liste de vérification 18.6 | Tous les tests passent ; liste 18.6 vérifiée (les points qui restent à faire par l'équipe sont signalés) |

> Variante possible : faire le frontend de chaque domaine juste après son backend (par exemple lot 6 puis l'écran « nouvelle demande »). Les résultats sont visibles plus tôt, mais le design system doit alors être fait dès le début.
