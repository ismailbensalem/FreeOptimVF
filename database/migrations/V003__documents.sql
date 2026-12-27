-- V003 : pieces justificatives (lot 2). CONCEPTION.md, section 4.
-- La liste des pieces est PARAMETRABLE et vide au depart (decision D9) :
-- aucune piece legale n'est inventee ; l'admin la saisit quand elle est confirmee.

CREATE TABLE type_document (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code        VARCHAR(50)  NOT NULL,
    libelle     VARCHAR(150) NOT NULL,
    cible       VARCHAR(20)  NOT NULL CHECK (cible IN ('ENTREPRISE', 'CHAUFFEUR', 'CAMION', 'MARCHANDISE')),
    obligatoire BOOLEAN NOT NULL DEFAULT FALSE,
    actif       BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT type_document_code_unique UNIQUE (code)
);

-- Les colonnes camion_id et chauffeur_id seront ajoutees avec la flotte (lot suivant).
CREATE TABLE document (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    type_document_id  BIGINT NOT NULL REFERENCES type_document (id),
    entreprise_id     BIGINT NOT NULL REFERENCES entreprise (id),
    nom_original      VARCHAR(255) NOT NULL,
    nom_stockage      VARCHAR(64)  NOT NULL,
    type_mime         VARCHAR(50)  NOT NULL CHECK (type_mime IN ('application/pdf', 'image/jpeg', 'image/png')),
    taille_octets     BIGINT NOT NULL CHECK (taille_octets > 0),
    statut            VARCHAR(20)  NOT NULL DEFAULT 'EN_ATTENTE' CHECK (statut IN ('EN_ATTENTE', 'VALIDE', 'REFUSE')),
    date_depot        TIMESTAMPTZ NOT NULL DEFAULT now(),
    deposant_id       BIGINT REFERENCES utilisateur (id),
    validateur_id     BIGINT REFERENCES utilisateur (id),
    date_decision     TIMESTAMPTZ,
    motif             VARCHAR(1000),
    version           BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT document_nom_stockage_unique UNIQUE (nom_stockage),
    CONSTRAINT document_refus_motif CHECK (statut <> 'REFUSE' OR (motif IS NOT NULL AND length(btrim(motif)) > 0))
);
CREATE INDEX document_entreprise_idx ON document (entreprise_id, date_depot DESC);
CREATE INDEX document_statut_idx ON document (statut);
