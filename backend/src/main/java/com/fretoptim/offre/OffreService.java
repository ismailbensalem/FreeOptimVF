package com.fretoptim.offre;

import com.fretoptim.audit.JournalAuditService;
import com.fretoptim.common.ApiException;
import com.fretoptim.common.ErrorResponse;
import com.fretoptim.common.PageDto;
import com.fretoptim.compte.Entreprise;
import com.fretoptim.compte.Rm1Verificateur;
import com.fretoptim.compte.Role;
import com.fretoptim.compte.Utilisateur;
import com.fretoptim.demande.DemandeTransport;
import com.fretoptim.demande.ReglesDemande;
import com.fretoptim.demande.StatutDemande;
import com.fretoptim.flotte.Camion;
import com.fretoptim.flotte.EtatCamion;
import com.fretoptim.flotte.FlotteDtos.Ref;
import com.fretoptim.matching.MatchingService;
import com.fretoptim.matching.MoteurMatching;
import com.fretoptim.mission.HistoriqueStatut;
import com.fretoptim.mission.Mission;
import com.fretoptim.mission.StatutMission;
import com.fretoptim.notification.Notification;
import com.fretoptim.offre.OffreDtos.MissionCreee;
import com.fretoptim.offre.OffreDtos.OffreDto;
import com.fretoptim.offre.OffreDtos.OffreRequest;
import jakarta.ejb.Stateless;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.PersistenceException;

import java.time.Instant;
import java.util.List;

/**
 * Offres des transporteurs et acceptation par le chargeur (RM1–RM4, CONCEPTION 7.4 et 9).
 * L'acceptation est atomique (une seule transaction JTA) et protégée contre la double réservation :
 * verrou pessimiste sur la demande et sur le camion, contrôle des chevauchements, contraintes PostgreSQL.
 */
@Stateless
public class OffreService {

    @PersistenceContext
    EntityManager em;

    @Inject
    Rm1Verificateur rm1;

    @Inject
    MatchingService matching;

    @Inject
    JournalAuditService audit;

    @Inject
    Event<Notification> notifications;

    // ================================================================== transporteur

    public OffreDto proposer(long utilisateurId, long demandeId, OffreRequest r) {
        Utilisateur u = utilisateur(utilisateurId, Role.TRANSPORTEUR);
        Entreprise e = rm1.exigerEntrepriseValidee(u);   // RM1
        DemandeTransport d = em.find(DemandeTransport.class, demandeId);
        if (d == null) {
            throw ApiException.notFound("Demande introuvable.");
        }
        if (!MatchingService.ouverteAuxOffres(d)) {
            throw ApiException.conflict("DEMANDE_FERMEE", "Cette demande n'accepte plus d'offres (statut " + d.getStatut() + " ou date de chargement dépassée).");
        }
        Camion c = em.find(Camion.class, r.camionId());
        if (c == null || !c.getEntreprise().getId().equals(e.getId())) {
            throw ApiException.notFound("Camion introuvable.");
        }
        MoteurMatching.Evaluation eval = matching.evaluerCamion(d, c);   // RM2
        if (!eval.compatible()) {
            List<ErrorResponse.FieldError> motifs = eval.criteres().stream().filter(x -> !x.ok())
                    .map(x -> new ErrorResponse.FieldError(x.code(), x.libelle() + " : " + x.detail())).toList();
            throw new ApiException(409, "CAMION_INCOMPATIBLE", "Ce camion ne convient pas à cette demande.", motifs);
        }
        long enAttente = em.createQuery("SELECT COUNT(o) FROM Offre o WHERE o.demande = :d AND o.entreprise = :e"
                        + " AND o.statut = :s", Long.class)
                .setParameter("d", d).setParameter("e", e).setParameter("s", StatutOffre.EN_ATTENTE).getSingleResult();
        if (enAttente > 0) {
            throw ApiException.conflict("OFFRE_DEJA_ENVOYEE", "Votre entreprise a déjà une offre en attente pour cette demande (H14).");
        }
        String commentaire = r.commentaire() == null || r.commentaire().isBlank() ? null : r.commentaire().trim();
        Offre o = new Offre(d, e, u, c, r.prix(), commentaire);
        em.persist(o);
        flushOuConflit();
        audit.enregistrer(u, "ENVOI_OFFRE", "OFFRE", o.getId(), e.getRaisonSociale() + " : " + r.prix().toPlainString()
                + " MAD, camion " + c.getImmatriculation() + ", demande #" + d.getId());
        notifications.fire(Notification.versEntreprise(d.getEntreprise(), "Nouvelle offre pour votre demande",
                "Le transporteur " + e.getRaisonSociale() + " propose " + r.prix().toPlainString() + " MAD pour « "
                        + d.getDescriptionMarchandise() + " » (" + d.getVilleDepart().getNom() + " → " + d.getVilleArrivee().getNom() + ")."));
        return dto(o, null);
    }

    public List<OffreDto> mesOffres(long utilisateurId) {
        Utilisateur u = utilisateur(utilisateurId, Role.TRANSPORTEUR);
        return em.createQuery("SELECT o FROM Offre o WHERE o.entreprise = :e ORDER BY o.dateProposition DESC, o.id DESC", Offre.class)
                .setParameter("e", u.getEntreprise()).getResultStream().map(o -> dto(o, missionDe(o))).toList();
    }

    // ================================================================== chargeur

    /** Offres reçues pour une demande : chargeur propriétaire ou admin (404 pour les autres). */
    public List<OffreDto> offresDeDemande(long utilisateurId, long demandeId) {
        Utilisateur u = em.find(Utilisateur.class, utilisateurId);
        DemandeTransport d = em.find(DemandeTransport.class, demandeId);
        boolean autorise = d != null && (u.getRole() == Role.ADMIN
                || (u.getRole() == Role.CHARGEUR && d.getEntreprise().getId().equals(u.getEntreprise().getId())));
        if (!autorise) {
            throw ApiException.notFound("Demande introuvable.");
        }
        return em.createQuery("SELECT o FROM Offre o WHERE o.demande = :d ORDER BY o.prix, o.dateProposition", Offre.class)
                .setParameter("d", d).getResultStream().map(o -> dto(o, missionDe(o))).toList();
    }

    /**
     * Acceptation d'une offre, en une seule transaction (CONCEPTION 7.4) :
     * revalider demande, offre et camion, refuser toute mission qui chevauche, accepter l'offre, écarter les autres,
     * attribuer la demande, créer la mission et son premier historique. Tout conflit renvoie 409.
     */
    public MissionCreee accepter(long utilisateurId, long offreId) {
        Utilisateur u = utilisateur(utilisateurId, Role.CHARGEUR);
        rm1.exigerEntrepriseValidee(u);
        // Propriétaire vérifié par une requête (sans charger la demande avant d'avoir posé le verrou).
        Object[] cible = em.createQuery("SELECT o.demande.id, o.demande.entreprise.id FROM Offre o WHERE o.id = :id", Object[].class)
                .setParameter("id", offreId).getResultStream().findFirst().orElse(null);
        if (cible == null || !cible[1].equals(u.getEntreprise().getId())) {
            throw ApiException.notFound("Offre introuvable.");
        }
        // 1. Verrou sur la demande : deux acceptations pour la même demande sont exécutées l'une après l'autre (RM4).
        //    La demande et l'offre sont lues APRÈS l'obtention du verrou : leur état est donc à jour.
        DemandeTransport d = em.find(DemandeTransport.class, (Long) cible[0], LockModeType.PESSIMISTIC_WRITE);
        Offre trouvee = em.find(Offre.class, offreId);
        em.refresh(trouvee);
        if (d.getStatut() != StatutDemande.PUBLIEE) {
            throw ApiException.conflict("DEMANDE_NON_PUBLIEE", "Cette demande n'est plus ouverte (statut " + d.getStatut() + ").");
        }
        if (ReglesDemande.estEchue(d.getDateExpiration(), Instant.now())) {
            throw ApiException.conflict("DEMANDE_EXPIREE", "La date limite de la demande est dépassée (fin du jour de chargement).");
        }
        if (trouvee.getStatut() != StatutOffre.EN_ATTENTE) {
            throw ApiException.conflict("OFFRE_NON_DISPONIBLE", "Cette offre n'est plus en attente (statut " + trouvee.getStatut() + ").");
        }
        // 2. Verrou sur le camion : deux acceptations qui réservent le même camion sont exécutées l'une après l'autre (RM3).
        Camion c = em.find(Camion.class, trouvee.getCamion().getId(), LockModeType.PESSIMISTIC_WRITE);
        em.refresh(c);
        if (c.getEtat() != EtatCamion.ACTIF) {
            throw ApiException.conflict("CAMION_INDISPONIBLE", "Le camion proposé n'est plus disponible.");
        }
        if (!c.getEntreprise().estValidee()) {
            throw ApiException.conflict("TRANSPORTEUR_NON_VALIDE", "L'entreprise du transporteur n'est plus validée.");
        }
        long chevauchements = em.createQuery("SELECT COUNT(m) FROM Mission m WHERE m.camion = :c AND m.statut <> :annulee"
                        + " AND m.dateDebut <= :fin AND m.dateFin >= :debut", Long.class)
                .setParameter("c", c).setParameter("annulee", StatutMission.ANNULEE)
                .setParameter("debut", d.getDateChargement()).setParameter("fin", d.getDateLivraisonSouhaitee())
                .getSingleResult();
        if (chevauchements > 0) {
            throw ApiException.conflict("CAMION_DEJA_RESERVE", "Le camion " + c.getImmatriculation()
                    + " est déjà réservé sur une période qui chevauche cette demande (RM3).");
        }
        // 3. Décisions.
        Instant maintenant = Instant.now();
        trouvee.accepter(maintenant);
        List<Offre> autres = em.createQuery("SELECT o FROM Offre o WHERE o.demande = :d AND o.id <> :id AND o.statut = :s", Offre.class)
                .setParameter("d", d).setParameter("id", trouvee.getId()).setParameter("s", StatutOffre.EN_ATTENTE).getResultList();
        autres.forEach(o -> o.nePasRetenir(maintenant));
        d.attribuer();
        Mission m = new Mission(trouvee);
        em.persist(m);
        em.persist(new HistoriqueStatut(m, null, StatutMission.ATTRIBUEE, "Offre acceptée", u));
        flushOuConflit();
        audit.enregistrer(u, "ACCEPTATION_OFFRE", "OFFRE", trouvee.getId(), "Demande #" + d.getId() + " attribuée à "
                + trouvee.getEntreprise().getRaisonSociale() + " (" + trouvee.getPrix().toPlainString() + " MAD), mission #" + m.getId()
                + ", " + autres.size() + " autre(s) offre(s) non retenue(s)");

        notifications.fire(Notification.versEntreprise(trouvee.getEntreprise(), "Votre offre a été acceptée",
                "Votre offre de " + trouvee.getPrix().toPlainString() + " MAD pour « " + d.getDescriptionMarchandise()
                        + " » a été acceptée. Mission #" + m.getId() + " créée."));
        for (Offre o : autres) {
            notifications.fire(Notification.versEntreprise(o.getEntreprise(), "Votre offre n'a pas été retenue",
                    "Votre offre pour « " + d.getDescriptionMarchandise() + " » n'a pas été retenue."));
        }
        return new MissionCreee(m.getId(), m.getStatut().name(), trouvee.getId(), d.getId(), c.getImmatriculation(),
                m.getDateDebut(), m.getDateFin());
    }

    // ================================================================== admin

    public PageDto<OffreDto> toutes(int page, int size) {
        int p = PageDto.page(page);
        int s = PageDto.size(size);
        List<OffreDto> items = em.createQuery("SELECT o FROM Offre o ORDER BY o.dateProposition DESC, o.id DESC", Offre.class)
                .setFirstResult(p * s).setMaxResults(s).getResultStream().map(o -> dto(o, missionDe(o))).toList();
        long total = em.createQuery("SELECT COUNT(o) FROM Offre o", Long.class).getSingleResult();
        return new PageDto<>(items, total, p, s);
    }

    // ================================================================== commun

    /** Les contraintes PostgreSQL (une offre acceptée par demande, pas de chevauchement) deviennent un 409. */
    private void flushOuConflit() {
        try {
            em.flush();
        } catch (PersistenceException e) {
            throw ApiException.conflict("CONFLIT", "Opération impossible : une autre opération concurrente l'a rendue invalide. Réessayez.");
        }
    }

    private Long missionDe(Offre o) {
        if (o.getStatut() != StatutOffre.ACCEPTEE) {
            return null;
        }
        return em.createQuery("SELECT m.id FROM Mission m WHERE m.offre = :o", Long.class).setParameter("o", o)
                .getResultStream().findFirst().orElse(null);
    }

    private OffreDto dto(Offre o, Long missionId) {
        Object[] note = em.createQuery("SELECT AVG(ev.note), COUNT(ev) FROM Evaluation ev WHERE ev.mission.offre.entreprise = :e", Object[].class)
                .setParameter("e", o.getEntreprise()).getSingleResult();
        Double moyenne = note[0] == null ? null : Math.round(((Number) note[0]).doubleValue() * 10) / 10.0;
        DemandeTransport d = o.getDemande();
        return new OffreDto(o.getId(), d.getId(), d.getDescriptionMarchandise() + " — " + d.getVilleDepart().getNom()
                + " → " + d.getVilleArrivee().getNom(), d.getStatut().name(),
                new Ref(o.getEntreprise().getId(), o.getEntreprise().getRaisonSociale()), moyenne, ((Number) note[1]).longValue(),
                o.getCamion().getId(), o.getCamion().getImmatriculation(), o.getCamion().getType().getLibelle(),
                o.getCamion().getCapaciteKg(), o.getPrix(), o.getCommentaire(), o.getStatut().name(),
                o.getDateProposition(), o.getDateDecision(), missionId);
    }

    private Utilisateur utilisateur(long id, Role role) {
        Utilisateur u = em.find(Utilisateur.class, id);
        if (u == null) {
            throw ApiException.unauthorized("NON_AUTHENTIFIE", "Authentification requise : connectez-vous.");
        }
        if (u.getRole() != role || u.getEntreprise() == null) {
            throw ApiException.forbidden("ACCES_INTERDIT", "Action réservée aux " + (role == Role.CHARGEUR ? "chargeurs." : "transporteurs."));
        }
        return u;
    }
}
