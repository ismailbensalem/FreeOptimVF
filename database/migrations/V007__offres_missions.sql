-- V007 : offres, missions, historique des statuts (lot C). CONCEPTION.md sections 4, 6.3, 6.4 et 9.

CREATE TABLE offre (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    demande_id        BIGINT NOT NULL REFERENCES demande_transport (id),
    entreprise_id     BIGINT NOT NULL REFERENCES entreprise (id),
    auteur_id         BIGINT NOT NULL REFERENCES utilisateur (id),
    camion_id         BIGINT NOT NULL REFERENCES camion (id),
    prix              NUMERIC(12, 2) NOT NULL CHECK (prix > 0),
    commentaire       VARCHAR(1000),
    statut            VARCHAR(20) NOT NULL DEFAULT 'EN_ATTENTE' CHECK (statut IN ('EN_ATTENTE', 'ACCEPTEE', 'NON_RETENUE')),
    date_proposition  TIMESTAMPTZ NOT NULL DEFAULT now(),
    date_decision     TIMESTAMPTZ,
    version           BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX offre_demande_idx ON offre (demande_id);
CREATE INDEX offre_entreprise_idx ON offre (entreprise_id, date_proposition DESC);
-- RM4 : une seule offre acceptée par demande.
CREATE UNIQUE INDEX offre_une_acceptee_par_demande ON offre (demande_id) WHERE statut = 'ACCEPTEE';
-- H14 : une seule offre en attente par transporteur et par demande.
CREATE UNIQUE INDEX offre_une_en_attente_par_transporteur ON offre (demande_id, entreprise_id) WHERE statut = 'EN_ATTENTE';

CREATE TABLE mission (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    demande_id     BIGINT NOT NULL REFERENCES demande_transport (id),
    offre_id       BIGINT NOT NULL REFERENCES offre (id),
    camion_id      BIGINT NOT NULL REFERENCES camion (id),
    chauffeur_id   BIGINT REFERENCES chauffeur (id),
    statut         VARCHAR(20) NOT NULL DEFAULT 'ATTRIBUEE'
                   CHECK (statut IN ('ATTRIBUEE', 'CHARGEE', 'EN_TRANSIT', 'LIVREE', 'CLOTUREE', 'ANNULEE')),
    date_debut     DATE NOT NULL,
    date_fin       DATE NOT NULL,
    date_creation  TIMESTAMPTZ NOT NULL DEFAULT now(),
    version        BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT mission_offre_unique UNIQUE (offre_id),
    CONSTRAINT mission_dates CHECK (date_fin >= date_debut),
    -- RM3 / CONCEPTION 9 : dernier filet de sécurité contre la double réservation d'un camion.
    CONSTRAINT mission_sans_chevauchement EXCLUDE USING gist (
        camion_id WITH =, daterange(date_debut, date_fin, '[]') WITH &&
    ) WHERE (statut <> 'ANNULEE')
);
CREATE UNIQUE INDEX mission_une_active_par_demande ON mission (demande_id) WHERE statut <> 'ANNULEE';
CREATE INDEX mission_camion_idx ON mission (camion_id);

CREATE TABLE historique_statut (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    mission_id    BIGINT NOT NULL REFERENCES mission (id),
    statut_avant  VARCHAR(20),
    statut_apres  VARCHAR(20) NOT NULL,
    date_heure    TIMESTAMPTZ NOT NULL DEFAULT now(),
    commentaire   VARCHAR(1000),
    auteur_id     BIGINT REFERENCES utilisateur (id)   -- NULL = système
);
CREATE INDEX historique_mission_idx ON historique_statut (mission_id, date_heure);

-- Incidents (D10, H6) : enregistrés sans désigner de responsable.
CREATE TABLE incident (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    mission_id           BIGINT NOT NULL REFERENCES mission (id),
    auteur_id            BIGINT NOT NULL REFERENCES utilisateur (id),
    description          VARCHAR(2000) NOT NULL,
    date_heure_incident  TIMESTAMPTZ NOT NULL,
    date_declaration     TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX incident_mission_idx ON incident (mission_id);

-- Évaluations (RM6) : une seule par mission, note de 1 à 5.
CREATE TABLE evaluation (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    mission_id   BIGINT NOT NULL REFERENCES mission (id),
    auteur_id    BIGINT NOT NULL REFERENCES utilisateur (id),
    note         SMALLINT NOT NULL CHECK (note BETWEEN 1 AND 5),
    commentaire  VARCHAR(1000),
    date         TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT evaluation_une_par_mission UNIQUE (mission_id)
);

-- Journal des notifications e-mail (mode « log » : aucun envoi réel, la notification est seulement enregistrée).
CREATE TABLE notification (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    destinataire  VARCHAR(254) NOT NULL,
    sujet         VARCHAR(200) NOT NULL,
    corps         VARCHAR(4000) NOT NULL,
    statut        VARCHAR(20) NOT NULL CHECK (statut IN ('JOURNALISEE', 'ENVOYEE', 'ECHEC')),
    erreur        VARCHAR(500),
    date_creation TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX notification_date_idx ON notification (date_creation DESC);
