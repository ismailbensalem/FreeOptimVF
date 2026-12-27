-- V006 : demandes de transport (lot 5). CONCEPTION.md sections 4 et 6.2 ; decisions D6, D7, H1, H13, H16.

CREATE TABLE demande_transport (
    id                        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    entreprise_id             BIGINT NOT NULL REFERENCES entreprise (id),
    auteur_id                 BIGINT NOT NULL REFERENCES utilisateur (id),
    categorie_id              BIGINT NOT NULL REFERENCES categorie_marchandise (id),
    description_marchandise   VARCHAR(300) NOT NULL,
    poids_kg                  NUMERIC(10, 2) NOT NULL CHECK (poids_kg > 0),
    volume_m3                 NUMERIC(10, 2) CHECK (volume_m3 IS NULL OR volume_m3 > 0),
    ville_depart_id           BIGINT NOT NULL REFERENCES ville (id),
    adresse_depart            VARCHAR(300),
    ville_arrivee_id          BIGINT NOT NULL REFERENCES ville (id),
    adresse_arrivee           VARCHAR(300),
    date_chargement           DATE NOT NULL,
    date_livraison_souhaitee  DATE NOT NULL,
    type_camion_requis_id     BIGINT REFERENCES type_camion (id),
    contraintes               VARCHAR(1000),
    statut                    VARCHAR(20) NOT NULL DEFAULT 'PUBLIEE'
                              CHECK (statut IN ('PUBLIEE', 'ATTRIBUEE', 'EXPIREE', 'ANNULEE', 'CLOTUREE')),
    date_publication          TIMESTAMPTZ NOT NULL DEFAULT now(),
    -- Fin du jour de chargement, fuseau Africa/Casablanca (D6) : calculee par l'application.
    date_expiration           TIMESTAMPTZ NOT NULL,
    date_annulation           TIMESTAMPTZ,
    version                   BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT demande_dates CHECK (date_livraison_souhaitee >= date_chargement)
);
CREATE INDEX demande_entreprise_idx ON demande_transport (entreprise_id, date_publication DESC);
CREATE INDEX demande_statut_expiration_idx ON demande_transport (statut, date_expiration);
