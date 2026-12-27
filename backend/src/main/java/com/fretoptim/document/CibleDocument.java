package com.fretoptim.document;

/** Ce que concerne une pièce justificative (CONCEPTION.md, section 4.1). */
public enum CibleDocument {
    ENTREPRISE,
    CHAUFFEUR,
    CAMION,
    MARCHANDISE;

    /** Cibles pour lesquelles un dépôt est possible à ce stade (MARCHANDISE arrive avec les demandes). */
    public boolean depotDisponible() {
        return this != MARCHANDISE;
    }
}
