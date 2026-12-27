package com.fretoptim.compte;

/** Rôles de l'application (cahier des charges, section 3.1). */
public enum Role {
    CHARGEUR,
    TRANSPORTEUR,
    ADMIN;

    /** Noms utilisables dans @RolesAllowed. */
    public static final String N_CHARGEUR = "CHARGEUR";
    public static final String N_TRANSPORTEUR = "TRANSPORTEUR";
    public static final String N_ADMIN = "ADMIN";
}
