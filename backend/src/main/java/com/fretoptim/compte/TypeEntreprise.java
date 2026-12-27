package com.fretoptim.compte;

/** Type d'entreprise ; détermine le rôle de ses utilisateurs. Il n'existe pas d'entreprise ADMIN. */
public enum TypeEntreprise {
    CHARGEUR,
    TRANSPORTEUR;

    public Role roleUtilisateur() {
        return this == CHARGEUR ? Role.CHARGEUR : Role.TRANSPORTEUR;
    }
}
