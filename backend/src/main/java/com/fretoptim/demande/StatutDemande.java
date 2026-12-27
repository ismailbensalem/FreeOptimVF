package com.fretoptim.demande;

/**
 * Statuts d'une demande (hypothèse H1 validée) : pas de brouillon en V1.
 * Une fois ATTRIBUEE, l'avancement (CHARGÉE, EN_TRANSIT, LIVRÉE) est porté par la mission.
 */
public enum StatutDemande {
    PUBLIEE,
    ATTRIBUEE,
    EXPIREE,
    ANNULEE,
    CLOTUREE
}
