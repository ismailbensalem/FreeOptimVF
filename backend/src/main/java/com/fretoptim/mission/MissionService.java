package com.fretoptim.mission;

import com.fretoptim.audit.JournalAuditService;
import com.fretoptim.common.ApiException;
import com.fretoptim.common.PageDto;
import com.fretoptim.compte.Role;
import com.fretoptim.compte.StatutValidation;
import com.fretoptim.compte.Utilisateur;
import com.fretoptim.config.AppConfig;
import com.fretoptim.demande.DemandeTransport;
import com.fretoptim.flotte.Chauffeur;
import com.fretoptim.flotte.FlotteDtos.Ref;
import com.fretoptim.mission.MissionDtos.EvaluationDto;
import com.fretoptim.mission.MissionDtos.HistoriqueDto;
import com.fretoptim.mission.MissionDtos.IncidentDto;
import com.fretoptim.mission.MissionDtos.Lieu;
import com.fretoptim.mission.MissionDtos.MissionDto;
import com.fretoptim.notification.Notification;
import com.fretoptim.referentiel.Ville;
import jakarta.ejb.Stateless;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.PersistenceException;
import jakarta.persistence.TypedQuery;

import java.util.ArrayList;
import java.util.List;

/** Missions : suivi par statuts avec historique, chauffeur, incidents, évaluation (CONCEPTION 6.4, RM6). */
@Stateless
public class MissionService {

    @PersistenceContext
    EntityManager em;

    @Inject
    JournalAuditService audit;

    @Inject
    Event<Notification> notifications;

    // ================================================================== lecture

    public List<MissionDto> mesMissions(long utilisateurId, StatutMission statut) {
        Utilisateur u = utilisateur(utilisateurId);
        String partie = switch (u.getRole()) {
            case CHARGEUR -> "m.demande.entreprise = :e";
            case TRANSPORTEUR -> "m.offre.entreprise = :e";
            default -> throw ApiException.forbidden("ACCES_INTERDIT", "Réservé aux chargeurs et transporteurs.");
        };
        TypedQuery<Mission> q = em.createQuery("SELECT m FROM Mission m WHERE " + partie
                + (statut == null ? "" : " AND m.statut = :s") + " ORDER BY m.dateDebut DESC, m.id DESC", Mission.class)
                .setParameter("e", u.getEntreprise());
        if (statut != null) {
            q.setParameter("s", statut);
        }
        return q.getResultStream().map(m -> dto(m, u)).toList();
    }

    public MissionDto mission(long utilisateurId, long id) {
        Utilisateur u = utilisateur(utilisateurId);
        return dto(accessible(u, id, LockModeType.NONE), u);
    }

    public List<HistoriqueDto> historique(long utilisateurId, long id) {
        Mission m = accessible(utilisateur(utilisateurId), id, LockModeType.NONE);
        return em.createQuery("SELECT h FROM HistoriqueStatut h WHERE h.mission = :m ORDER BY h.dateHeure, h.id", HistoriqueStatut.class)
                .setParameter("m", m).getResultStream()
                .map(h -> new HistoriqueDto(h.getStatutAvant(), h.getStatutApres(), h.getDateHeure(), h.getCommentaire(),
                        h.getAuteur() == null ? "Système" : h.getAuteur().getNomComplet()))
                .toList();
    }

    public PageDto<MissionDto> toutes(StatutMission statut, int page, int size) {
        int p = PageDto.page(page);
        int s = PageDto.size(size);
        String filtre = statut == null ? "" : " WHERE m.statut = :s";
        TypedQuery<Mission> q = em.createQuery("SELECT m FROM Mission m" + filtre + " ORDER BY m.dateDebut DESC, m.id DESC", Mission.class);
        TypedQuery<Long> c = em.createQuery("SELECT COUNT(m) FROM Mission m" + filtre, Long.class);
        if (statut != null) {
            q.setParameter("s", statut);
            c.setParameter("s", statut);
        }
        return new PageDto<>(q.setFirstResult(p * s).setMaxResults(s).getResultStream().map(m -> dto(m, null)).toList(),
                c.getSingleResult(), p, s);
    }

    // ================================================================== actions

    /** H7 : chauffeur de l'entreprise du transporteur, vérifié (VALIDE), permis non expiré, avant le chargement. */
    public MissionDto affecterChauffeur(long utilisateurId, long id, long chauffeurId) {
        Utilisateur u = utilisateur(utilisateurId);
        Mission m = accessible(u, id, LockModeType.PESSIMISTIC_WRITE);
        exigerRole(u, Role.TRANSPORTEUR);
        ReglesMission.verifierAffectationChauffeur(m.getStatut());
        Chauffeur c = em.find(Chauffeur.class, chauffeurId);
        if (c == null || !c.getEntreprise().getId().equals(u.getEntreprise().getId())) {
            throw ApiException.notFound("Chauffeur introuvable.");
        }
        if (c.getStatut() != StatutValidation.VALIDE) {
            throw ApiException.conflict("CHAUFFEUR_NON_VALIDE", "Ce chauffeur n'a pas encore été vérifié par l'administrateur (H7).");
        }
        if (c.getExpirationPermis().isBefore(AppConfig.aujourdhui())) {
            throw ApiException.conflict("PERMIS_EXPIRE", "Le permis de ce chauffeur est expiré.");
        }
        m.affecter(c);
        audit.enregistrer(u, "AFFECTATION_CHAUFFEUR", "MISSION", id, c.getNomComplet());
        return dto(m, u);
    }

    public MissionDto changerStatut(long utilisateurId, long id, StatutMission cible, String commentaire) {
        Utilisateur u = utilisateur(utilisateurId);
        Mission m = accessible(u, id, LockModeType.PESSIMISTIC_WRITE);
        StatutMission avant = m.getStatut();
        ReglesMission.verifierTransition(avant, cible, u.getRole(), m.getChauffeur() != null);
        m.changerStatut(cible);
        String texte = commentaire == null || commentaire.isBlank() ? null : commentaire.trim();
        em.persist(new HistoriqueStatut(m, avant, cible, texte, u));
        if (cible == StatutMission.CLOTUREE) {
            m.getDemande().cloturer();
        }
        audit.enregistrer(u, "CHANGEMENT_STATUT_MISSION", "MISSION", id, avant + " → " + cible + (texte == null ? "" : " (" + texte + ")"));
        DemandeTransport d = m.getDemande();
        var destinataire = u.getRole() == Role.TRANSPORTEUR ? d.getEntreprise() : m.getOffre().getEntreprise();
        notifications.fire(Notification.versEntreprise(destinataire, "Mission #" + id + " : " + libelle(cible),
                "La mission « " + d.getDescriptionMarchandise() + " » (" + d.getVilleDepart().getNom() + " → "
                        + d.getVilleArrivee().getNom() + ") est passée au statut « " + libelle(cible) + " »."));
        return dto(m, u);
    }

    /** D10 / H6 : incident déclaré par le chargeur ou le transporteur de la mission ; aucun responsable n'est désigné. */
    public IncidentDto declarerIncident(long utilisateurId, long id, String description, java.time.Instant quand) {
        Utilisateur u = utilisateur(utilisateurId);
        Mission m = accessible(u, id, LockModeType.NONE);
        if (u.getRole() == Role.ADMIN) {
            throw ApiException.forbidden("ACCES_INTERDIT", "Les incidents sont déclarés par le chargeur ou le transporteur de la mission.");
        }
        Incident i = new Incident(m, u, description.trim(), quand);
        em.persist(i);
        em.flush();
        audit.enregistrer(u, "DECLARATION_INCIDENT", "MISSION", id, description.trim());
        var autre = u.getRole() == Role.TRANSPORTEUR ? m.getDemande().getEntreprise() : m.getOffre().getEntreprise();
        notifications.fire(Notification.versEntreprise(autre, "Incident déclaré sur la mission #" + id, description.trim()));
        return incidentDto(i);
    }

    public List<IncidentDto> incidents(long utilisateurId, long id) {
        Mission m = accessible(utilisateur(utilisateurId), id, LockModeType.NONE);
        return em.createQuery("SELECT i FROM Incident i WHERE i.mission = :m ORDER BY i.dateHeureIncident", Incident.class)
                .setParameter("m", m).getResultStream().map(MissionService::incidentDto).toList();
    }

    public PageDto<IncidentDto> tousIncidents(int page, int size) {
        int p = PageDto.page(page);
        int s = PageDto.size(size);
        return new PageDto<>(em.createQuery("SELECT i FROM Incident i ORDER BY i.dateDeclaration DESC", Incident.class)
                .setFirstResult(p * s).setMaxResults(s).getResultStream().map(MissionService::incidentDto).toList(),
                em.createQuery("SELECT COUNT(i) FROM Incident i", Long.class).getSingleResult(), p, s);
    }

    /** RM6 : par le chargeur de la mission, une seule fois, après livraison, note de 1 à 5. */
    public EvaluationDto evaluer(long utilisateurId, long id, Integer note, String commentaire) {
        Utilisateur u = utilisateur(utilisateurId);
        Mission m = accessible(u, id, LockModeType.PESSIMISTIC_WRITE);
        exigerRole(u, Role.CHARGEUR);
        ReglesMission.verifierEvaluationPossible(m.getStatut());
        ReglesMission.verifierNote(note);
        if (evaluationDe(m) != null) {
            throw ApiException.conflict("EVALUATION_DEJA_FAITE", "Cette mission a déjà été évaluée (une seule évaluation possible).");
        }
        Evaluation e = new Evaluation(m, u, note, commentaire == null || commentaire.isBlank() ? null : commentaire.trim());
        em.persist(e);
        try {
            em.flush();
        } catch (PersistenceException ex) {
            throw ApiException.conflict("EVALUATION_DEJA_FAITE", "Cette mission a déjà été évaluée (une seule évaluation possible).");
        }
        audit.enregistrer(u, "EVALUATION_TRANSPORTEUR", "MISSION", id, "Note " + note + "/5");
        return evaluationDto(e);
    }

    /** Chargeur : évaluations données ; transporteur : évaluations reçues. */
    public List<EvaluationDto> mesEvaluations(long utilisateurId) {
        Utilisateur u = utilisateur(utilisateurId);
        String partie = u.getRole() == Role.CHARGEUR ? "e.mission.demande.entreprise = :ent" : "e.mission.offre.entreprise = :ent";
        if (u.getEntreprise() == null) {
            throw ApiException.forbidden("ACCES_INTERDIT", "Réservé aux chargeurs et transporteurs.");
        }
        return em.createQuery("SELECT e FROM Evaluation e WHERE " + partie + " ORDER BY e.date DESC", Evaluation.class)
                .setParameter("ent", u.getEntreprise()).getResultStream().map(MissionService::evaluationDto).toList();
    }

    public PageDto<EvaluationDto> toutesEvaluations(int page, int size) {
        int p = PageDto.page(page);
        int s = PageDto.size(size);
        return new PageDto<>(em.createQuery("SELECT e FROM Evaluation e ORDER BY e.date DESC", Evaluation.class)
                .setFirstResult(p * s).setMaxResults(s).getResultStream().map(MissionService::evaluationDto).toList(),
                em.createQuery("SELECT COUNT(e) FROM Evaluation e", Long.class).getSingleResult(), p, s);
    }

    // ================================================================== commun

    /** Mission visible par ses deux entreprises et par l'admin ; 404 pour tous les autres. */
    private Mission accessible(Utilisateur u, long id, LockModeType verrou) {
        Mission m = em.find(Mission.class, id, verrou);
        boolean ok = m != null && (u.getRole() == Role.ADMIN || (u.getEntreprise() != null
                && (m.getDemande().getEntreprise().getId().equals(u.getEntreprise().getId())
                || m.getOffre().getEntreprise().getId().equals(u.getEntreprise().getId()))));
        if (!ok) {
            throw ApiException.notFound("Mission introuvable.");
        }
        return m;
    }

    private static void exigerRole(Utilisateur u, Role role) {
        if (u.getRole() != role) {
            throw ApiException.forbidden("ACCES_INTERDIT", "Action réservée au " + (role == Role.CHARGEUR ? "chargeur." : "transporteur."));
        }
    }

    private Evaluation evaluationDe(Mission m) {
        return em.createQuery("SELECT e FROM Evaluation e WHERE e.mission = :m", Evaluation.class).setParameter("m", m)
                .getResultStream().findFirst().orElse(null);
    }

    private MissionDto dto(Mission m, Utilisateur u) {
        DemandeTransport d = m.getDemande();
        Evaluation e = evaluationDe(m);
        long incidents = em.createQuery("SELECT COUNT(i) FROM Incident i WHERE i.mission = :m", Long.class).setParameter("m", m).getSingleResult();
        List<String> actions = new ArrayList<>();
        if (u != null && u.getRole() != Role.ADMIN) {
            StatutMission suivant = ReglesMission.suivantPour(m.getStatut(), u.getRole());
            if (suivant != null) {
                actions.add("STATUT_" + suivant);
            }
            if (u.getRole() == Role.TRANSPORTEUR && m.getStatut() == StatutMission.ATTRIBUEE) {
                actions.add("AFFECTER_CHAUFFEUR");
            }
            if (u.getRole() == Role.CHARGEUR && m.getStatut() == StatutMission.ATTRIBUEE) {
                actions.add("ANNULER");
            }
            if (u.getRole() == Role.CHARGEUR && e == null
                    && (m.getStatut() == StatutMission.LIVREE || m.getStatut() == StatutMission.CLOTUREE)) {
                actions.add("EVALUER");
            }
            if (m.getStatut() != StatutMission.ANNULEE) {
                actions.add("DECLARER_INCIDENT");
            }
        }
        return new MissionDto(m.getId(), m.getStatut().name(), d.getId(), d.getDescriptionMarchandise(), d.getCategorie().getLibelle(),
                d.getPoidsKg(), lieu(d.getVilleDepart()), lieu(d.getVilleArrivee()), d.getAdresseDepart(), d.getAdresseArrivee(),
                m.getDateDebut(), m.getDateFin(),
                new Ref(d.getEntreprise().getId(), d.getEntreprise().getRaisonSociale()),
                new Ref(m.getOffre().getEntreprise().getId(), m.getOffre().getEntreprise().getRaisonSociale()),
                new Ref(m.getCamion().getId(), m.getCamion().getImmatriculation()), m.getCamion().getType().getLibelle(),
                m.getChauffeur() == null ? null : new Ref(m.getChauffeur().getId(), m.getChauffeur().getNomComplet()),
                m.getOffre().getPrix(), m.getDateCreation(), e == null ? null : evaluationDto(e), incidents, actions);
    }

    private static Lieu lieu(Ville v) {
        return new Lieu(v.getId(), v.getNom(), v.getLatitude(), v.getLongitude());
    }

    private static IncidentDto incidentDto(Incident i) {
        return new IncidentDto(i.getId(), i.getMission().getId(), i.getAuteur().getNomComplet() + " ("
                + (i.getAuteur().getEntreprise() == null ? "admin" : i.getAuteur().getEntreprise().getRaisonSociale()) + ")",
                i.getDescription(), i.getDateHeureIncident(), i.getDateDeclaration());
    }

    private static EvaluationDto evaluationDto(Evaluation e) {
        Mission m = e.getMission();
        return new EvaluationDto(e.getId(), m.getId(), m.getOffre().getEntreprise().getRaisonSociale(),
                m.getDemande().getEntreprise().getRaisonSociale(), e.getNote(), e.getCommentaire(), e.getDate());
    }

    private static String libelle(StatutMission s) {
        return switch (s) {
            case ATTRIBUEE -> "attribuée";
            case CHARGEE -> "chargée";
            case EN_TRANSIT -> "en transit";
            case LIVREE -> "livrée";
            case CLOTUREE -> "clôturée";
            case ANNULEE -> "annulée";
        };
    }

    private Utilisateur utilisateur(long id) {
        Utilisateur u = em.find(Utilisateur.class, id);
        if (u == null) {
            throw ApiException.unauthorized("NON_AUTHENTIFIE", "Authentification requise : connectez-vous.");
        }
        return u;
    }
}
