-- V005 : flotte des transporteurs (lot 4) : camions, chauffeurs, disponibilites.
-- CONCEPTION.md, section 4 ; decisions D4 (chauffeur = fiche sans compte) et D5 (disponibilite).

CREATE TABLE camion (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    entreprise_id      BIGINT NOT NULL REFERENCES entreprise (id),
    immatriculation    VARCHAR(20)  NOT NULL,
    type_camion_id     BIGINT NOT NULL REFERENCES type_camion (id),
    capacite_kg        NUMERIC(10, 2) NOT NULL CHECK (capacite_kg > 0),
    volume_m3          NUMERIC(10, 2) NOT NULL CHECK (volume_m3 > 0),
    ville_actuelle_id  BIGINT NOT NULL REFERENCES ville (id),
    etat               VARCHAR(20) NOT NULL DEFAULT 'ACTIF' CHECK (etat IN ('ACTIF', 'INDISPONIBLE')),
    date_creation      TIMESTAMPTZ NOT NULL DEFAULT now(),
    version            BIGINT NOT NULL DEFAULT 0
);
-- Immatriculation unique sur toute la plateforme (stockee normalisee en majuscules).
CREATE UNIQUE INDEX camion_immatriculation_unique ON camion (upper(immatriculation));
CREATE INDEX camion_entreprise_idx ON camion (entreprise_id);

CREATE TABLE chauffeur (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    entreprise_id      BIGINT NOT NULL REFERENCES entreprise (id),
    nom                VARCHAR(100) NOT NULL,
    prenom             VARCHAR(100) NOT NULL,
    numero_identite    VARCHAR(30)  NOT NULL,
    numero_permis      VARCHAR(30)  NOT NULL,
    categorie_permis   VARCHAR(10)  NOT NULL,
    expiration_permis  DATE NOT NULL,
    statut             VARCHAR(20)  NOT NULL DEFAULT 'EN_ATTENTE' CHECK (statut IN ('EN_ATTENTE', 'VALIDE', 'REFUSE')),
    motif              VARCHAR(1000),
    validateur_id      BIGINT REFERENCES utilisateur (id),
    date_decision      TIMESTAMPTZ,
    date_creation      TIMESTAMPTZ NOT NULL DEFAULT now(),
    version            BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chauffeur_refus_motif CHECK (statut <> 'REFUSE' OR (motif IS NOT NULL AND length(btrim(motif)) > 0))
);
CREATE UNIQUE INDEX chauffeur_permis_unique ON chauffeur (entreprise_id, upper(numero_permis));
CREATE INDEX chauffeur_entreprise_idx ON chauffeur (entreprise_id);

CREATE TABLE disponibilite (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    camion_id               BIGINT NOT NULL REFERENCES camion (id),
    ville_depart_id         BIGINT NOT NULL REFERENCES ville (id),
    ville_destination_id    BIGINT REFERENCES ville (id),   -- facultative (D5)
    date_debut              DATE NOT NULL,
    date_fin                DATE NOT NULL,
    capacite_disponible_kg  NUMERIC(10, 2) NOT NULL CHECK (capacite_disponible_kg > 0),
    date_creation           TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT disponibilite_dates CHECK (date_fin >= date_debut)
);
CREATE INDEX disponibilite_camion_idx ON disponibilite (camion_id);
CREATE INDEX disponibilite_recherche_idx ON disponibilite (ville_depart_id, date_debut, date_fin);

-- Pieces justificatives des camions et des chauffeurs.
ALTER TABLE document
    ADD COLUMN camion_id    BIGINT REFERENCES camion (id),
    ADD COLUMN chauffeur_id BIGINT REFERENCES chauffeur (id),
    ADD CONSTRAINT document_une_seule_cible CHECK (camion_id IS NULL OR chauffeur_id IS NULL);
CREATE INDEX document_camion_idx ON document (camion_id);
CREATE INDEX document_chauffeur_idx ON document (chauffeur_id);
