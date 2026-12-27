package com.fretoptim.compte;

import com.fretoptim.audit.JournalAuditService;
import com.fretoptim.common.ApiException;
import com.fretoptim.compte.dto.ProfilDto;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;

/** Actions d'un utilisateur sur sa propre entreprise. */
@Stateless
public class EntrepriseService {

    @PersistenceContext
    EntityManager em;

    @Inject
    JournalAuditService audit;

    /** H15 : après un refus, l'entreprise peut être soumise à nouveau à l'administrateur. */
    public ProfilDto resoumettre(long utilisateurId) {
        Utilisateur u = em.find(Utilisateur.class, utilisateurId);
        if (u == null || u.getEntreprise() == null) {
            throw ApiException.forbidden("ENTREPRISE_REQUISE", "Action réservée aux entreprises chargeurs ou transporteurs.");
        }
        Entreprise e = em.find(Entreprise.class, u.getEntreprise().getId(), LockModeType.PESSIMISTIC_WRITE);
        TransitionsValidation.verifierResoumissionPossible(e.getStatut());
        String ancienMotif = e.getMotifRefus();
        e.resoumettre();
        audit.enregistrer(u, "RESOUMISSION_ENTREPRISE", "ENTREPRISE", e.getId(),
                "Nouvelle soumission après refus (motif précédent : " + ancienMotif + ")");
        return ProfilDto.de(u);
    }
}
