package com.fretoptim.demande;

import com.fretoptim.audit.JournalAuditService;
import com.fretoptim.common.ApiException;
import com.fretoptim.common.PageDto;
import com.fretoptim.compte.Entreprise;
import com.fretoptim.compte.Rm1Verificateur;
import com.fretoptim.compte.Role;
import com.fretoptim.compte.Utilisateur;
import com.fretoptim.config.AppConfig;
import com.fretoptim.demande.DemandeDtos.DemandeDto;
import com.fretoptim.demande.DemandeDtos.DemandeRequest;
import com.fretoptim.mission.HistoriqueStatut;
import com.fretoptim.mission.Mission;
import com.fretoptim.mission.ReglesMission;
import com.fretoptim.mission.StatutMission;
import com.fretoptim.notification.Notification;
import com.fretoptim.offre.Offre;
import com.fretoptim.offre.StatutOffre;
import com.fretoptim.referentiel.CategorieMarchandise;
import com.fretoptim.referentiel.TypeCamion;
import com.fretoptim.referentiel.Ville;
import jakarta.ejb.Stateless;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;

import java.time.Instant;
import java.util.List;
import java.util.logging.Logger;

/** Demandes de transport des chargeurs (CONCEPTION.md, sections 6.2 et 8.4). */
@Stateless
public class DemandeService {

    private static final Logger LOG = Logger.getLogger(DemandeService.class.getName());

    @PersistenceContext
    EntityManager em;

    @Inject
    Rm1Verificateur rm1;

    @Inject
    JournalAuditService audit;

    @Inject
    Event<Notification> notifications;

    @Inject
    com.fretoptim.matching.MatchingService matching;

    // ================================================================== chargeur

    /** Publication : chargeur d'une entreprise VALIDE uniquement (RM1). */
    public DemandeDto publier(long utilisateurId, DemandeRequest r) {
        Utilisateur u = chargeur(utilisateurId);
        Entreprise e = rm1.exigerEntrepriseValidee(u);
        DemandeTransport d = new DemandeTransport(e, u);
        appliquer(d, r);
        em.persist(d);
        em.flush();
        audit.enregistrer(u, "PUBLICATION_DEMANDE", "DEMANDE", d.getId(), resume(d));
        for (var transporteur : matching.entreprisesCompatibles(d)) {
            notifications.fire(Notification.versEntreprise(transporteur, "Nouvelle demande compatible avec vos camions",
                    "« " + d.getDescriptionMarchandise() + " » (" + d.getPoidsKg().toPlainString() + " kg) : " + d.getVilleDepart().getNom()
                            + " → " + d.getVilleArrivee().getNom() + ", chargement le " + d.getDateChargement() + "."));
        }
        return dto(d);
    }

    public PageDto<DemandeDto> mesDemandes(long utilisateurId, StatutDemande statut, int page, int size) {
        Utilisateur u = chargeur(utilisateurId);
        return lister(u.getEntreprise().getId(), statut, page, size);
    }

    public DemandeDto maDemande(long utilisateurId, long id) {
        return dto(demandeDe(chargeur(utilisateurId), id, LockModeType.NONE));
    }

    /** H16 : modifiable tant qu'elle est PUBLIEE et qu'aucune offre n'a été reçue. */
    public DemandeDto modifier(long utilisateurId, long id, DemandeRequest r) {
        Utilisateur u = chargeur(utilisateurId);
        DemandeTransport d = demandeDe(u, id, LockModeType.PESSIMISTIC_WRITE);
        ReglesDemande.verifierModifiable(d.getStatut());
        if (nombreOffres(d) > 0) {
            throw ApiException.conflict("DEMANDE_AVEC_OFFRES", "Cette demande a déjà reçu des offres : elle ne peut plus être modifiée (vous pouvez l'annuler).");
        }
        rm1.exigerEntrepriseValidee(u);
        appliquer(d, r);
        audit.enregistrer(u, "MODIFICATION_DEMANDE", "DEMANDE", id, resume(d));
        return dto(d);
    }

    /**
     * D7 : annulation par le chargeur propriétaire, avant le statut CHARGÉE.
     * - demande PUBLIEE : annulée, offres en attente non retenues ;
     * - demande ATTRIBUEE dont la mission est encore ATTRIBUEE (H2) : mission et demande annulées, offre acceptée
     *   non retenue, camion libéré.
     */
    public DemandeDto annuler(long utilisateurId, long id) {
        Utilisateur u = chargeur(utilisateurId);
        DemandeTransport d = demandeDe(u, id, LockModeType.PESSIMISTIC_WRITE);
        Instant maintenant = Instant.now();
        Mission mission = null;
        if (d.getStatut() == StatutDemande.ATTRIBUEE) {
            mission = missionActive(d);
            ReglesMission.verifierAnnulation(mission == null ? null : mission.getStatut());
            em.lock(mission, LockModeType.PESSIMISTIC_WRITE);
            em.persist(new HistoriqueStatut(mission, mission.getStatut(), StatutMission.ANNULEE, "Annulation par le chargeur", u));
            mission.changerStatut(StatutMission.ANNULEE);
            mission.getOffre().nePasRetenir(maintenant);
            notifications.fire(Notification.versEntreprise(mission.getOffre().getEntreprise(), "Mission annulée par le chargeur",
                    "La mission #" + mission.getId() + " (« " + d.getDescriptionMarchandise() + " ») a été annulée par le chargeur avant le chargement."));
        } else {
            ReglesDemande.verifierAnnulable(d.getStatut());
        }
        int ecartees = ecarterOffresEnAttente(d, maintenant, "a été annulée par le chargeur");
        d.annuler(maintenant);
        audit.enregistrer(u, "ANNULATION_DEMANDE", "DEMANDE", id, resume(d)
                + (mission == null ? "" : " — mission #" + mission.getId() + " annulée, camion libéré")
                + (ecartees == 0 ? "" : " — " + ecartees + " offre(s) non retenue(s)"));
        return dto(d);
    }

    // ================================================================== admin / système

    /** Supervision par l'admin : toutes les demandes, filtre facultatif par statut. */
    public PageDto<DemandeDto> toutes(StatutDemande statut, int page, int size) {
        return lister(null, statut, page, size);
    }

    /**
     * D6 : passe à EXPIREE toutes les demandes PUBLIEE dont la fin du jour de chargement est dépassée.
     * Appelé par le timer (toutes les 15 min, H11) ; renvoie le nombre de demandes expirées.
     */
    public int expirerEchues() {
        List<DemandeTransport> echues = em.createQuery("SELECT d FROM DemandeTransport d WHERE d.statut = :publiee"
                        + " AND d.dateExpiration <= :maintenant", DemandeTransport.class)
                .setParameter("publiee", StatutDemande.PUBLIEE)
                .setParameter("maintenant", Instant.now())
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultList();
        for (DemandeTransport d : echues) {
            d.expirer();
            ecarterOffresEnAttente(d, Instant.now(), "a expiré sans offre acceptée");
            audit.enregistrer(null, "EXPIRATION_DEMANDE", "DEMANDE", d.getId(),
                    "Aucune offre acceptée à la fin du jour de chargement (" + d.getDateChargement() + ")");
        }
        if (!echues.isEmpty()) {
            LOG.info(echues.size() + " demande(s) expirée(s).");
        }
        return echues.size();
    }

    // ================================================================== commun

    private PageDto<DemandeDto> lister(Long entrepriseId, StatutDemande statut, int page, int size) {
        int p = PageDto.page(page);
        int s = PageDto.size(size);
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        if (entrepriseId != null) {
            where.append(" AND d.entreprise.id = :e");
        }
        if (statut != null) {
            where.append(" AND d.statut = :s");
        }
        TypedQuery<DemandeTransport> q = em.createQuery("SELECT d FROM DemandeTransport d" + where
                + " ORDER BY d.datePublication DESC, d.id DESC", DemandeTransport.class);
        TypedQuery<Long> c = em.createQuery("SELECT COUNT(d) FROM DemandeTransport d" + where, Long.class);
        if (entrepriseId != null) {
            q.setParameter("e", entrepriseId);
            c.setParameter("e", entrepriseId);
        }
        if (statut != null) {
            q.setParameter("s", statut);
            c.setParameter("s", statut);
        }
        List<DemandeDto> items = q.setFirstResult(p * s).setMaxResults(s).getResultStream().map(this::dto).toList();
        return new PageDto<>(items, c.getSingleResult(), p, s);
    }

    /** DTO complet : nombre d'offres et mission active éventuelle. */
    public DemandeDto dto(DemandeTransport d) {
        Mission m = missionActive(d);
        if (m == null) {
            m = em.createQuery("SELECT m FROM Mission m WHERE m.demande = :d ORDER BY m.id DESC", Mission.class)
                    .setParameter("d", d).setMaxResults(1).getResultStream().findFirst().orElse(null);
        }
        return DemandeDto.de(d, nombreOffres(d), m == null ? null : m.getId(), m == null ? null : m.getStatut().name());
    }

    private long nombreOffres(DemandeTransport d) {
        return em.createQuery("SELECT COUNT(o) FROM Offre o WHERE o.demande = :d", Long.class).setParameter("d", d).getSingleResult();
    }

    private Mission missionActive(DemandeTransport d) {
        return em.createQuery("SELECT m FROM Mission m WHERE m.demande = :d AND m.statut <> :annulee", Mission.class)
                .setParameter("d", d).setParameter("annulee", StatutMission.ANNULEE).getResultStream().findFirst().orElse(null);
    }

    /** Offres EN_ATTENTE → NON_RETENUE (demande annulée ou expirée, CONCEPTION 6.3) ; les transporteurs sont prévenus. */
    private int ecarterOffresEnAttente(DemandeTransport d, Instant quand, String raison) {
        List<Offre> enAttente = em.createQuery("SELECT o FROM Offre o WHERE o.demande = :d AND o.statut = :s", Offre.class)
                .setParameter("d", d).setParameter("s", StatutOffre.EN_ATTENTE).getResultList();
        for (Offre o : enAttente) {
            o.nePasRetenir(quand);
            notifications.fire(Notification.versEntreprise(o.getEntreprise(), "Votre offre n'a pas été retenue",
                    "La demande « " + d.getDescriptionMarchandise() + " » " + raison + " : votre offre n'est pas retenue."));
        }
        return enAttente.size();
    }

    private void appliquer(DemandeTransport d, DemandeRequest r) {
        ReglesDemande.verifierDates(r.dateChargement(), r.dateLivraisonSouhaitee(), AppConfig.aujourdhui());
        CategorieMarchandise categorie = em.find(CategorieMarchandise.class, r.categorieId());
        if (categorie == null || !categorie.isActif()) {
            throw ApiException.badRequest("CATEGORIE_INCONNUE", "Catégorie de marchandise inconnue ou désactivée.");
        }
        TypeCamion type = null;
        if (r.typeCamionRequisId() != null) {
            type = em.find(TypeCamion.class, r.typeCamionRequisId());
            if (type == null || !type.isActif()) {
                throw ApiException.badRequest("TYPE_CAMION_INCONNU", "Type de camion inconnu ou désactivé.");
            }
            // Un type exigé hors des types compatibles avec la catégorie ne pourrait jamais trouver de camion (RM2).
            if (!categorie.getTypesCamion().contains(type)) {
                throw ApiException.badRequest("TYPE_CAMION_INCOMPATIBLE",
                        "« " + type.getLibelle() + " » n'est pas un type de camion compatible avec « " + categorie.getLibelle() + " ».");
            }
        }
        Ville depart = ville(r.villeDepartId(), "La ville de départ n'existe pas.");
        Ville arrivee = ville(r.villeArriveeId(), "La ville d'arrivée n'existe pas.");
        d.modifier(categorie, r.descriptionMarchandise().trim(), r.poidsKg(), r.volumeM3(),
                depart, texte(r.adresseDepart()), arrivee, texte(r.adresseArrivee()),
                r.dateChargement(), r.dateLivraisonSouhaitee(), type, texte(r.contraintes()),
                ReglesDemande.dateExpiration(r.dateChargement(), AppConfig.ZONE_METIER));
    }

    private static String resume(DemandeTransport d) {
        return d.getDescriptionMarchandise() + " (" + d.getPoidsKg().toPlainString() + " kg) : "
                + d.getVilleDepart().getNom() + " → " + d.getVilleArrivee().getNom()
                + ", chargement le " + d.getDateChargement() + ", statut " + d.getStatut();
    }

    private DemandeTransport demandeDe(Utilisateur chargeur, long id, LockModeType verrou) {
        DemandeTransport d = em.find(DemandeTransport.class, id, verrou);
        if (d == null || !d.getEntreprise().getId().equals(chargeur.getEntreprise().getId())) {
            throw ApiException.notFound("Demande introuvable.");
        }
        return d;
    }

    private Ville ville(Long id, String message) {
        Ville v = em.find(Ville.class, id);
        if (v == null || !v.isActif()) {
            throw ApiException.badRequest("VILLE_INCONNUE", message);
        }
        return v;
    }

    private static String texte(String valeur) {
        return valeur == null || valeur.isBlank() ? null : valeur.trim();
    }

    private Utilisateur chargeur(long id) {
        Utilisateur u = em.find(Utilisateur.class, id);
        if (u == null) {
            throw ApiException.unauthorized("NON_AUTHENTIFIE", "Authentification requise : connectez-vous.");
        }
        if (u.getRole() != Role.CHARGEUR || u.getEntreprise() == null) {
            throw ApiException.forbidden("ACCES_INTERDIT", "Action réservée aux chargeurs.");
        }
        return u;
    }
}
