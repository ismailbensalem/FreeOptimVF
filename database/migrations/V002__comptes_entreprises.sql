-- V002 : comptes, entreprises, villes, journal d'audit, jetons revoques (lot 1).
-- Conforme a docs/CONCEPTION.md, section 4.

-- ---------------------------------------------------------------------------
-- Villes (referentiel ; la gestion par l'admin arrive au lot 4)
-- ---------------------------------------------------------------------------
CREATE TABLE ville (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nom         VARCHAR(100) NOT NULL,
    latitude    NUMERIC(9, 6) NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude   NUMERIC(9, 6) NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    actif       BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT ville_nom_unique UNIQUE (nom)
);

-- Donnees de demonstration (modifiables par l'admin au lot 4).
INSERT INTO ville (nom, latitude, longitude) VALUES
    ('Agadir',     30.427755,  -9.598107),
    ('Casablanca', 33.573110,  -7.589843),
    ('Rabat',      34.020882,  -6.841650),
    ('Marrakech',  31.629472,  -7.981084),
    ('Fès',        34.018125,  -5.007845),
    ('Tanger',     35.759465,  -5.833954);

-- ---------------------------------------------------------------------------
-- Utilisateurs et entreprises
-- ---------------------------------------------------------------------------
CREATE TABLE entreprise (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    raison_sociale  VARCHAR(200) NOT NULL,
    numero_rc       VARCHAR(50)  NOT NULL,
    telephone       VARCHAR(30)  NOT NULL,
    email           VARCHAR(254),
    adresse         VARCHAR(300),
    ville_id        BIGINT NOT NULL REFERENCES ville (id),
    type            VARCHAR(20)  NOT NULL CHECK (type IN ('CHARGEUR', 'TRANSPORTEUR')),
    statut          VARCHAR(20)  NOT NULL DEFAULT 'EN_ATTENTE' CHECK (statut IN ('EN_ATTENTE', 'VALIDE', 'REFUSE')),
    motif_refus     VARCHAR(1000),
    date_decision   TIMESTAMPTZ,
    validateur_id   BIGINT,
    date_creation   TIMESTAMPTZ NOT NULL DEFAULT now(),
    version         BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT entreprise_numero_rc_unique UNIQUE (numero_rc),
    -- Un refus exige toujours un motif non vide.
    CONSTRAINT entreprise_refus_motif CHECK (statut <> 'REFUSE' OR (motif_refus IS NOT NULL AND length(btrim(motif_refus)) > 0))
);

CREATE TABLE utilisateur (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email               VARCHAR(254) NOT NULL,
    mot_de_passe_hash   VARCHAR(255) NOT NULL,
    nom_complet         VARCHAR(150) NOT NULL,
    role                VARCHAR(20)  NOT NULL CHECK (role IN ('CHARGEUR', 'TRANSPORTEUR', 'ADMIN')),
    entreprise_id       BIGINT REFERENCES entreprise (id),
    actif               BOOLEAN NOT NULL DEFAULT TRUE,
    date_creation       TIMESTAMPTZ NOT NULL DEFAULT now(),
    -- Un ADMIN n'a pas d'entreprise ; un CHARGEUR ou TRANSPORTEUR en a toujours une.
    CONSTRAINT utilisateur_entreprise_role CHECK ((role = 'ADMIN') = (entreprise_id IS NULL))
);

-- Login insensible a la casse (consignes ENSIASD, section 18.2).
CREATE UNIQUE INDEX utilisateur_email_unique ON utilisateur (lower(email));
CREATE INDEX utilisateur_entreprise_idx ON utilisateur (entreprise_id);

ALTER TABLE entreprise
    ADD CONSTRAINT entreprise_validateur_fk FOREIGN KEY (validateur_id) REFERENCES utilisateur (id);
CREATE INDEX entreprise_statut_idx ON entreprise (statut);

-- ---------------------------------------------------------------------------
-- Journal d'audit des operations sensibles (jamais modifie par l'application)
-- ---------------------------------------------------------------------------
CREATE TABLE journal_audit (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    date_heure      TIMESTAMPTZ NOT NULL DEFAULT now(),
    utilisateur_id  BIGINT REFERENCES utilisateur (id),
    action          VARCHAR(60)  NOT NULL,
    type_objet      VARCHAR(60)  NOT NULL,
    objet_id        BIGINT,
    details         VARCHAR(2000)
);
CREATE INDEX journal_audit_date_idx ON journal_audit (date_heure DESC);

-- ---------------------------------------------------------------------------
-- Jetons revoques : une deconnexion invalide le jeton cote serveur
-- ---------------------------------------------------------------------------
CREATE TABLE jeton_revoque (
    jti         VARCHAR(64) PRIMARY KEY,
    expiration  TIMESTAMPTZ NOT NULL
);
CREATE INDEX jeton_revoque_expiration_idx ON jeton_revoque (expiration);
