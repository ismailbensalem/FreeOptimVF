-- V001 : socle de la base FretOptim (lot 0).
-- Les tables metier arrivent au lot 1 (V002 et suivantes).

-- Extension fournie avec PostgreSQL, necessaire a la contrainte anti-double-reservation
-- des missions (CONCEPTION.md, section 9). "Trusted" : creable par le proprietaire de la base.
CREATE EXTENSION IF NOT EXISTS btree_gist;
