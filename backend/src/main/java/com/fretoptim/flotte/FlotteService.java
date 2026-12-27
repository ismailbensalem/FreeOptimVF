package com.fretoptim.flotte;

import com.fretoptim.audit.JournalAuditService;
import com.fretoptim.common.ApiException;
import com.fretoptim.compte.Entreprise;
import com.fretoptim.compte.Role;
import com.fretoptim.compte.Utilisateur;
import com.fretoptim.config.AppConfig;
import com.fretoptim.document.DocumentService;
import com.fretoptim.flotte.FlotteDtos.CamionDto;
import com.fretoptim.flotte.FlotteDtos.CamionRequest;
import com.fretoptim.flotte.FlotteDtos.DisponibiliteDto;
import com.fretoptim.flotte.FlotteDtos.DisponibiliteRequest;
import com.fretoptim.referentiel.TypeCamion;
import com.fretoptim.referentiel.Ville;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;

import java.util.List;

/**
 * Camions et disponibilités du transporteur connecté.
 * Toute donnée d'une autre entreprise est introuvable (404) : jamais de lecture ni de modification croisée.
 */
@Stateless
public class FlotteService {

    @PersistenceContext
    EntityManager em;

    @Inject
    DocumentService documents;

    @Inject
    JournalAuditService audit;

    // ================================================================== camions

    public List<CamionDto> mesCamions(long utilisateurId) {
        Entreprise e = entrepriseTransporteur(utilisateurId);
        return camionsEntreprise(e.getId());
    }

    /** Camions d'une entreprise (aussi utilisé par la fiche admin). */
    public List<CamionDto> camionsEntreprise(long entrepriseId) {
        return em.createQuery("SELECT c FROM Camion c JOIN FETCH c.type JOIN FETCH c.villeActuelle"
                        + " WHERE c.entreprise.id = :e ORDER BY c.immatriculation", Camion.class)
                .setParameter("e", entrepriseId)
                .getResultStream()
                .map(c -> CamionDto.de(c, documents.piecesManquantesCamion(c.getId())))
                .toList();
    }

    public CamionDto camion(long utilisateurId, long id) {
        Camion c = monCamion(utilisateurId, id);
        return CamionDto.de(c, documents.piecesManquantesCamion(c.getId()));
    }

    public CamionDto creerCamion(long utilisateurId, CamionRequest r) {
        Utilisateur u = utilisateur(utilisateurId);
        Entreprise e = entrepriseTransporteur(u);
        Camion c = new Camion(e);
        appliquer(c, r, null);
        em.persist(c);
        em.flush();
        audit.enregistrer(u, "CREATION_CAMION", "CAMION", c.getId(), resume(c));
        return CamionDto.de(c, documents.piecesManquantesCamion(c.getId()));
    }

    public CamionDto modifierCamion(long utilisateurId, long id, CamionRequest r) {
        Camion c = monCamion(utilisateurId, id);
        appliquer(c, r, id);
        audit.enregistrer(utilisateur(utilisateurId), "MODIFICATION_CAMION", "CAMION", id, resume(c));
        return CamionDto.de(c, documents.piecesManquantesCamion(c.getId()));
    }

    private void appliquer(Camion c, CamionRequest r, Long saufId) {
        String immatriculation = ReglesFlotte.normaliserImmatriculation(r.immatriculation());
        TypedQuery<Long> q = em.createQuery("SELECT COUNT(c) FROM Camion c WHERE upper(c.immatriculation) = :i"
                + (saufId == null ? "" : " AND c.id <> :id"), Long.class).setParameter("i", immatriculation);
        if (saufId != null) {
            q.setParameter("id", saufId);
        }
        if (q.getSingleResult() > 0) {
            throw ApiException.conflict("IMMATRICULATION_DEJA_UTILISEE", "Un camion est déjà enregistré avec cette immatriculation.");
        }
        TypeCamion type = em.find(TypeCamion.class, r.typeCamionId());
        if (type == null || !type.isActif()) {
            throw ApiException.badRequest("TYPE_CAMION_INCONNU", "Type de camion inconnu ou désactivé.");
        }
        Ville ville = villeActive(r.villeActuelleId(), "La ville actuelle n'existe pas.");
        EtatCamion etat = r.etat() == null ? EtatCamion.ACTIF : EtatCamion.valueOf(r.etat());
        c.modifier(immatriculation, type, r.capaciteKg(), r.volumeM3(), ville, etat);
    }

    private static String resume(Camion c) {
        return c.getImmatriculation() + " — " + c.getType().getCode() + ", " + c.getCapaciteKg().toPlainString()
                + " kg, " + c.getVolumeM3().toPlainString() + " m³, " + c.getVilleActuelle().getNom() + ", " + c.getEtat();
    }

    // ================================================================== disponibilités

    public List<DisponibiliteDto> mesDisponibilites(long utilisateurId) {
        Entreprise e = entrepriseTransporteur(utilisateurId);
        // Pas d'alias sur un JOIN FETCH : interdit par le mode JPA strict de WildFly.
        return em.createQuery("SELECT d FROM Disponibilite d JOIN FETCH d.camion JOIN FETCH d.villeDepart"
                        + " LEFT JOIN FETCH d.villeDestination WHERE d.camion.entreprise.id = :e"
                        + " ORDER BY d.dateDebut DESC, d.id DESC", Disponibilite.class)
                .setParameter("e", e.getId())
                .getResultStream().map(DisponibiliteDto::de).toList();
    }

    public DisponibiliteDto creerDisponibilite(long utilisateurId, DisponibiliteRequest r) {
        Disponibilite d = new Disponibilite(monCamion(utilisateurId, r.camionId()));
        appliquer(d, r);
        em.persist(d);
        em.flush();
        audit.enregistrer(utilisateur(utilisateurId), "CREATION_DISPONIBILITE", "DISPONIBILITE", d.getId(), resume(d));
        return DisponibiliteDto.de(d);
    }

    public DisponibiliteDto modifierDisponibilite(long utilisateurId, long id, DisponibiliteRequest r) {
        Disponibilite d = maDisponibilite(utilisateurId, id);
        if (!d.getCamion().getId().equals(r.camionId())) {
            throw ApiException.badRequest("CAMION_NON_MODIFIABLE", "Le camion d'une disponibilité ne peut pas être changé : créez-en une nouvelle.");
        }
        appliquer(d, r);
        audit.enregistrer(utilisateur(utilisateurId), "MODIFICATION_DISPONIBILITE", "DISPONIBILITE", id, resume(d));
        return DisponibiliteDto.de(d);
    }

    public void supprimerDisponibilite(long utilisateurId, long id) {
        Disponibilite d = maDisponibilite(utilisateurId, id);
        String resume = resume(d);
        em.remove(d);
        audit.enregistrer(utilisateur(utilisateurId), "SUPPRESSION_DISPONIBILITE", "DISPONIBILITE", id, resume);
    }

    private void appliquer(Disponibilite d, DisponibiliteRequest r) {
        Camion camion = d.getCamion();
        if (camion.getEtat() != EtatCamion.ACTIF) {
            throw ApiException.conflict("CAMION_INDISPONIBLE", "Le camion " + camion.getImmatriculation()
                    + " est marqué indisponible : impossible de publier une disponibilité.");
        }
        ReglesFlotte.verifierDisponibilite(r.dateDebut(), r.dateFin(), r.capaciteDisponibleKg(),
                camion.getCapaciteKg(), AppConfig.aujourdhui());
        Ville depart = villeActive(r.villeDepartId(), "La ville de départ n'existe pas.");
        Ville destination = r.villeDestinationId() == null ? null
                : villeActive(r.villeDestinationId(), "La ville de destination n'existe pas.");
        d.modifier(depart, destination, r.dateDebut(), r.dateFin(), r.capaciteDisponibleKg());
    }

    private static String resume(Disponibilite d) {
        return d.getCamion().getImmatriculation() + " : " + d.getVilleDepart().getNom()
                + (d.getVilleDestination() == null ? "" : " → " + d.getVilleDestination().getNom())
                + ", du " + d.getDateDebut() + " au " + d.getDateFin() + ", " + d.getCapaciteDisponibleKg().toPlainString() + " kg";
    }

    // ================================================================== commun

    private Camion monCamion(long utilisateurId, Long id) {
        Entreprise e = entrepriseTransporteur(utilisateurId);
        Camion c = id == null ? null : em.find(Camion.class, id);
        if (c == null || !c.getEntreprise().getId().equals(e.getId())) {
            throw ApiException.notFound("Camion introuvable.");
        }
        return c;
    }

    private Disponibilite maDisponibilite(long utilisateurId, long id) {
        Entreprise e = entrepriseTransporteur(utilisateurId);
        Disponibilite d = em.find(Disponibilite.class, id);
        if (d == null || !d.getCamion().getEntreprise().getId().equals(e.getId())) {
            throw ApiException.notFound("Disponibilité introuvable.");
        }
        return d;
    }

    private Ville villeActive(Long id, String message) {
        Ville v = id == null ? null : em.find(Ville.class, id);
        if (v == null || !v.isActif()) {
            throw ApiException.badRequest("VILLE_INCONNUE", message);
        }
        return v;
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
