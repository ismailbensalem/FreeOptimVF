package com.fretoptim.flotte;

import com.fretoptim.audit.JournalAuditService;
import com.fretoptim.common.ApiException;
import com.fretoptim.compte.Entreprise;
import com.fretoptim.compte.Role;
import com.fretoptim.compte.TransitionsValidation;
import com.fretoptim.compte.Utilisateur;
import com.fretoptim.document.DocumentService;
import com.fretoptim.flotte.FlotteDtos.ChauffeurDto;
import com.fretoptim.flotte.FlotteDtos.ChauffeurRequest;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;

import java.time.Instant;
import java.util.List;

/**
 * Chauffeurs : fiches gérées par le transporteur (D4), vérifiées par l'admin (identité et permis, cahier 4.1).
 * L'application enregistre la vérification ; elle ne prétend pas contrôler l'authenticité officielle des pièces.
 */
@Stateless
public class ChauffeurService {

    @PersistenceContext
    EntityManager em;

    @Inject
    DocumentService documents;

    @Inject
    JournalAuditService audit;

    public List<ChauffeurDto> mesChauffeurs(long utilisateurId) {
        return chauffeursEntreprise(entrepriseTransporteur(utilisateurId).getId());
    }

    /** Chauffeurs d'une entreprise (aussi utilisé par la fiche admin). */
    public List<ChauffeurDto> chauffeursEntreprise(long entrepriseId) {
        return em.createQuery("SELECT c FROM Chauffeur c WHERE c.entreprise.id = :e ORDER BY c.nom, c.prenom", Chauffeur.class)
                .setParameter("e", entrepriseId)
                .getResultStream()
                .map(c -> ChauffeurDto.de(c, documents.piecesManquantesChauffeur(c.getId())))
                .toList();
    }

    public ChauffeurDto chauffeur(long utilisateurId, long id) {
        Chauffeur c = monChauffeur(utilisateurId, id);
        return ChauffeurDto.de(c, documents.piecesManquantesChauffeur(c.getId()));
    }

    public ChauffeurDto creer(long utilisateurId, ChauffeurRequest r) {
        Utilisateur u = utilisateur(utilisateurId);
        Chauffeur c = new Chauffeur(entrepriseTransporteur(u));
        appliquer(c, r, null);
        em.persist(c);
        em.flush();
        audit.enregistrer(u, "CREATION_CHAUFFEUR", "CHAUFFEUR", c.getId(), c.getNomComplet() + ", permis " + c.getCategoriePermis());
        return ChauffeurDto.de(c, documents.piecesManquantesChauffeur(c.getId()));
    }

    public ChauffeurDto modifier(long utilisateurId, long id, ChauffeurRequest r) {
        Chauffeur c = monChauffeur(utilisateurId, id);
        boolean aReverifier = appliquer(c, r, id);
        audit.enregistrer(utilisateur(utilisateurId), "MODIFICATION_CHAUFFEUR", "CHAUFFEUR", id,
                c.getNomComplet() + (aReverifier ? " — identité ou permis modifiés : à vérifier à nouveau" : ""));
        return ChauffeurDto.de(c, documents.piecesManquantesChauffeur(c.getId()));
    }

    private boolean appliquer(Chauffeur c, ChauffeurRequest r, Long saufId) {
        String permis = ReglesFlotte.normaliserIdentifiant(r.numeroPermis());
        TypedQuery<Long> q = em.createQuery("SELECT COUNT(c) FROM Chauffeur c WHERE c.entreprise = :e"
                        + " AND upper(c.numeroPermis) = :p" + (saufId == null ? "" : " AND c.id <> :id"), Long.class)
                .setParameter("e", c.getEntreprise())
                .setParameter("p", permis);
        if (saufId != null) {
            q.setParameter("id", saufId);
        }
        if (q.getSingleResult() > 0) {
            throw ApiException.conflict("PERMIS_DEJA_UTILISE", "Un chauffeur de votre entreprise a déjà ce numéro de permis.");
        }
        return c.modifier(r.nom().trim(), r.prenom().trim(), ReglesFlotte.normaliserIdentifiant(r.numeroIdentite()),
                permis, ReglesFlotte.normaliserIdentifiant(r.categoriePermis()), r.expirationPermis());
    }

    // ================================================================== décisions de l'admin

    public ChauffeurDto valider(long chauffeurId, long adminId) {
        Chauffeur c = verrouiller(chauffeurId);
        TransitionsValidation.verifierDecisionPossible(c.getStatut(), "le chauffeur");
        Utilisateur admin = admin(adminId);
        c.valider(admin, Instant.now());
        audit.enregistrer(admin, "VALIDATION_CHAUFFEUR", "CHAUFFEUR", c.getId(),
                c.getNomComplet() + " (" + c.getEntreprise().getRaisonSociale() + ")");
        return ChauffeurDto.de(c, documents.piecesManquantesChauffeur(c.getId()));
    }

    public ChauffeurDto refuser(long chauffeurId, long adminId, String motifBrut) {
        String motif = TransitionsValidation.motifObligatoire(motifBrut);
        Chauffeur c = verrouiller(chauffeurId);
        TransitionsValidation.verifierDecisionPossible(c.getStatut(), "le chauffeur");
        Utilisateur admin = admin(adminId);
        c.refuser(admin, motif, Instant.now());
        audit.enregistrer(admin, "REFUS_CHAUFFEUR", "CHAUFFEUR", c.getId(),
                c.getNomComplet() + " (" + c.getEntreprise().getRaisonSociale() + ") — motif : " + motif);
        return ChauffeurDto.de(c, documents.piecesManquantesChauffeur(c.getId()));
    }

    // ================================================================== commun

    private Chauffeur verrouiller(long id) {
        Chauffeur c = em.find(Chauffeur.class, id, LockModeType.PESSIMISTIC_WRITE);
        if (c == null) {
            throw ApiException.notFound("Chauffeur introuvable.");
        }
        return c;
    }

    private Chauffeur monChauffeur(long utilisateurId, long id) {
        Entreprise e = entrepriseTransporteur(utilisateurId);
        Chauffeur c = em.find(Chauffeur.class, id);
        if (c == null || !c.getEntreprise().getId().equals(e.getId())) {
            throw ApiException.notFound("Chauffeur introuvable.");
        }
        return c;
    }

    private Utilisateur admin(long adminId) {
        Utilisateur admin = em.find(Utilisateur.class, adminId);
        if (admin == null || admin.getRole() != Role.ADMIN) {
            throw ApiException.forbidden("ACCES_INTERDIT", "Action réservée à l'administrateur.");
        }
        return admin;
    }

    private Entreprise entrepriseTransporteur(long utilisateurId) {
        return entrepriseTransporteur(utilisateur(utilisateurId));
    }

    private static Entreprise entrepriseTransporteur(Utilisateur u) {
        if (u.getRole() != Role.TRANSPORTEUR || u.getEntreprise() == null) {
            throw ApiException.forbidden("ACCES_INTERDIT", "Action réservée aux transporteurs.");
        }
        return u.getEntreprise();
    }

    private Utilisateur utilisateur(long id) {
        Utilisateur u = em.find(Utilisateur.class, id);
        if (u == null) {
            throw ApiException.unauthorized("NON_AUTHENTIFIE", "Authentification requise : connectez-vous.");
        }
        return u;
    }
}
