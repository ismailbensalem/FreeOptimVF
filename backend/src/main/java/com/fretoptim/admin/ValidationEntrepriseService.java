package com.fretoptim.admin;

import com.fretoptim.audit.JournalAuditService;
import com.fretoptim.common.ApiException;
import com.fretoptim.common.PageDto;
import com.fretoptim.compte.Entreprise;
import com.fretoptim.compte.Role;
import com.fretoptim.compte.StatutValidation;
import com.fretoptim.compte.TransitionsValidation;
import com.fretoptim.compte.Utilisateur;
import com.fretoptim.document.DocumentService;
import com.fretoptim.flotte.ChauffeurService;
import com.fretoptim.flotte.FlotteService;
import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;

import java.time.Instant;
import java.util.List;

/** Validation / refus des entreprises par l'administrateur, avec trace dans le journal d'audit. */
@Stateless
public class ValidationEntrepriseService {

    @PersistenceContext
    EntityManager em;

    @jakarta.inject.Inject
    JournalAuditService audit;

    @jakarta.inject.Inject
    DocumentService documents;

    @jakarta.inject.Inject
    FlotteService flotte;

    @jakarta.inject.Inject
    ChauffeurService chauffeurs;

    public PageDto<EntrepriseAdminDto> lister(StatutValidation statut, String recherche, int page, int size) {
        int p = PageDto.page(page);
        int s = PageDto.size(size);
        String q = recherche == null || recherche.isBlank() ? null : "%" + recherche.trim().toLowerCase(java.util.Locale.ROOT) + "%";
        String filtre = " WHERE 1 = 1" + (statut == null ? "" : " AND e.statut = :statut")
                + (q == null ? "" : " AND (lower(e.raisonSociale) LIKE :q OR lower(e.numeroRC) LIKE :q)");

        TypedQuery<Entreprise> requete = em.createQuery(
                "SELECT e FROM Entreprise e JOIN FETCH e.ville" + filtre + " ORDER BY e.dateCreation ASC, e.id ASC",
                Entreprise.class);
        TypedQuery<Long> c = em.createQuery("SELECT COUNT(e) FROM Entreprise e" + filtre, Long.class);
        if (statut != null) {
            requete.setParameter("statut", statut);
            c.setParameter("statut", statut);
        }
        if (q != null) {
            requete.setParameter("q", q);
            c.setParameter("q", q);
        }
        List<EntrepriseAdminDto> items = requete.setFirstResult(p * s).setMaxResults(s).getResultStream()
                .map(EntrepriseAdminDto::resume)
                .toList();
        return new PageDto<>(items, c.getSingleResult(), p, s);
    }

    public EntrepriseAdminDto detail(long id) {
        Entreprise e = trouver(id, LockModeType.NONE);
        return complet(e);
    }

    public EntrepriseAdminDto valider(long entrepriseId, long adminId) {
        Entreprise e = trouver(entrepriseId, LockModeType.PESSIMISTIC_WRITE);
        TransitionsValidation.verifierDecisionPossible(e.getStatut());
        Utilisateur admin = admin(adminId);
        e.valider(admin, Instant.now());
        audit.enregistrer(admin, "VALIDATION_ENTREPRISE", "ENTREPRISE", e.getId(),
                "Entreprise validée : " + e.getRaisonSociale());
        return complet(e);
    }

    public EntrepriseAdminDto refuser(long entrepriseId, long adminId, String motifBrut) {
        String motif = TransitionsValidation.motifObligatoire(motifBrut);
        Entreprise e = trouver(entrepriseId, LockModeType.PESSIMISTIC_WRITE);
        TransitionsValidation.verifierDecisionPossible(e.getStatut());
        Utilisateur admin = admin(adminId);
        e.refuser(admin, motif, Instant.now());
        audit.enregistrer(admin, "REFUS_ENTREPRISE", "ENTREPRISE", e.getId(),
                "Entreprise refusée : " + e.getRaisonSociale() + " — motif : " + motif);
        return complet(e);
    }

    /** Vue complète : utilisateurs, documents et pièces obligatoires manquantes. */
    private EntrepriseAdminDto complet(Entreprise e) {
        return EntrepriseAdminDto.de(e, utilisateurs(e), documents.documentsEntreprise(e.getId()),
                documents.piecesObligatoiresManquantes(e.getId()),
                flotte.camionsEntreprise(e.getId()), chauffeurs.chauffeursEntreprise(e.getId()));
    }

    private Entreprise trouver(long id, LockModeType verrou) {
        Entreprise e = em.find(Entreprise.class, id, verrou);
        if (e == null) {
            throw ApiException.notFound("Entreprise introuvable.");
        }
        return e;
    }

    private Utilisateur admin(long adminId) {
        Utilisateur admin = em.find(Utilisateur.class, adminId);
        if (admin == null || admin.getRole() != Role.ADMIN) {
            throw ApiException.forbidden("ACCES_INTERDIT", "Action réservée à l'administrateur.");
        }
        return admin;
    }

    private List<Utilisateur> utilisateurs(Entreprise e) {
        return em.createQuery("SELECT u FROM Utilisateur u WHERE u.entreprise = :e ORDER BY u.id", Utilisateur.class)
                .setParameter("e", e)
                .getResultList();
    }
}
