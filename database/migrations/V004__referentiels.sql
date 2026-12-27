-- V004 : referentiels types de camion et categories de marchandises (lot 3).
-- Cahier des charges, section 4 : la categorie determine les contraintes de transport, les types de
-- vehicules admissibles et les documents exiges. Les exemples ci-dessous viennent UNIQUEMENT du
-- tableau de la section 4 (verre, moutons, tomates) ; ils ne forment pas une liste exhaustive et
-- restent modifiables par l'administrateur.

CREATE TABLE type_camion (
    id       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code     VARCHAR(50)  NOT NULL,
    libelle  VARCHAR(150) NOT NULL,
    actif    BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT type_camion_code_unique UNIQUE (code)
);

CREATE TABLE categorie_marchandise (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    libelle      VARCHAR(150) NOT NULL,
    contraintes  VARCHAR(1000),
    actif        BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE UNIQUE INDEX categorie_marchandise_libelle_unique ON categorie_marchandise (lower(libelle));

-- Types de camion admissibles pour une categorie (RM2).
CREATE TABLE categorie_type_camion (
    categorie_id    BIGINT NOT NULL REFERENCES categorie_marchandise (id),
    type_camion_id  BIGINT NOT NULL REFERENCES type_camion (id),
    PRIMARY KEY (categorie_id, type_camion_id)
);

-- Pieces exigees pour une categorie (types de document de cible MARCHANDISE).
CREATE TABLE categorie_type_document (
    categorie_id      BIGINT NOT NULL REFERENCES categorie_marchandise (id),
    type_document_id  BIGINT NOT NULL REFERENCES type_document (id),
    PRIMARY KEY (categorie_id, type_document_id)
);

-- Nom de ville unique sans tenir compte de la casse (remplace la contrainte sensible a la casse).
ALTER TABLE ville DROP CONSTRAINT ville_nom_unique;
CREATE UNIQUE INDEX ville_nom_unique ON ville (lower(nom));

-- ---------------------------------------------------------------------------
-- Donnees de demonstration (exemples du cahier, section 4)
-- ---------------------------------------------------------------------------
INSERT INTO type_camion (code, libelle) VALUES
    ('FRIGORIFIQUE', 'Camion frigorifique'),
    ('PLATEAU', 'Camion plateau'),
    ('TRANSPORT_ANIMAUX', 'Véhicule adapté au transport d''animaux');

INSERT INTO categorie_marchandise (libelle, contraintes) VALUES
    ('Marchandise périssable (ex. tomates)', 'Température contrôlée selon les conditions.'),
    ('Marchandise fragile (ex. verre)', 'Protection et arrimage adaptés. Véhicule adapté avec protection, à valider.'),
    ('Animaux vivants (ex. moutons)', 'Exigences spécifiques de transport et documents applicables.');

INSERT INTO categorie_type_camion (categorie_id, type_camion_id)
SELECT c.id, t.id FROM categorie_marchandise c JOIN type_camion t ON
    (c.libelle LIKE 'Marchandise périssable%' AND t.code = 'FRIGORIFIQUE') OR
    (c.libelle LIKE 'Marchandise fragile%'    AND t.code = 'PLATEAU') OR
    (c.libelle LIKE 'Animaux vivants%'        AND t.code = 'TRANSPORT_ANIMAUX');
