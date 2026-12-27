package com.fretoptim.compte;

import com.fretoptim.common.ApiException;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * Contrôle réutilisable de la règle RM1 :
 * « Seules les entreprises validées par l'administrateur peuvent publier une demande ou faire une offre. »
 * À appeler dans les services de publication de demande (lot 6) et d'envoi d'offre (lot 8).
 */
@ApplicationScoped
public class Rm1Verificateur {

    /** Lève 403 ENTREPRISE_NON_VALIDEE si l'utilisateur n'appartient pas à une entreprise VALIDE. */
    public Entreprise exigerEntrepriseValidee(Utilisateur utilisateur) {
        if (utilisateur == null || utilisateur.getEntreprise() == null) {
            throw ApiException.forbidden("ENTREPRISE_REQUISE", "Action réservée aux entreprises chargeurs ou transporteurs.");
        }
        Entreprise entreprise = utilisateur.getEntreprise();
        if (!entreprise.estValidee()) {
            throw ApiException.forbidden("ENTREPRISE_NON_VALIDEE",
                    "Votre entreprise doit être validée par l'administrateur avant de publier une demande ou une offre"
                            + " (statut actuel : " + entreprise.getStatut() + ").");
        }
        return entreprise;
    }
}
