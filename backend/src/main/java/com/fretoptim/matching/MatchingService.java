package com.fretoptim.matching;

import com.fretoptim.common.ApiException;
import com.fretoptim.compte.Entreprise;
import com.fretoptim.compte.Role;
import com.fretoptim.compte.StatutValidation;
import com.fretoptim.compte.Utilisateur;
import com.fretoptim.config.AppConfig;
import com.fretoptim.demande.DemandeDtos.DemandeDto;
import com.fretoptim.demande.DemandeTransport;
import com.fretoptim.demande.ReglesDemande;
import com.fretoptim.demande.StatutDemande;
import com.fretoptim.document.CibleDocument;
import com.fretoptim.document.TypeDocument;
import com.fretoptim.flotte.Camion;
import com.fretoptim.flotte.Disponibilite;
import com.fretoptim.flotte.EtatCamion;
import com.fretoptim.matching.MoteurMatching.Evaluation;
import com.fretoptim.matching.MoteurMatching.Periode;
import com.fretoptim.mission.Mission;
import com.fretoptim.mission.StatutMission;
import com.fretoptim.referentiel.TypeCamion;
import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Charge les données depuis la base et applique le {@link MoteurMatching}.
 * Les données des camions (disponibilités, missions, pièces) sont chargées en quelques requêtes groupées,
 * puis toutes les évaluations sont faites en mémoire (aucune requête par paire demande × camion).
 */
@Stateless
public class MatchingService {

    @PersistenceContext
    EntityManager em;

    /** Résultat expliqué pour un camion. */
    public record EvaluationDto(Long camionId, String immatriculation, String typeCamion, BigDecimal capaciteKg,
                                String entreprise, boolean compatible, Long disponibiliteId,
                                List<MoteurMatching.Critere> criteres) {
    }

    public record ResultatMatching(DemandeDto demande, List<EvaluationDto> evaluations) {
    }

    public record DemandeCompatibleDto(DemandeDto demande, List<EvaluationDto> camionsCompatibles) {
    }

    /** Mission réservant un camion : période et demande concernée. */
    private record Reservation(LocalDate debut, LocalDate fin, Long demandeId) {
    }

    /** Données d'un camion utiles au matching, chargées une seule fois. */
    private record Instantane(Camion camion, List<MoteurMatching.Dispo> dispos, List<Reservation> reservations,
                              List<String> piecesManquantes) {
    }

    // ================================================================== API

    /**
     * GET /api/matching/requests/{id} :
     * - transporteur : ses camions, pour une demande encore ouverte aux offres (sinon 404) ;
     * - admin : tous les camions, quel que soit le statut.
     */
    public ResultatMatching evaluer(long utilisateurId, long demandeId) {
        Utilisateur u = em.find(Utilisateur.class, utilisateurId);
        DemandeTransport d = em.find(DemandeTransport.class, demandeId);
        if (d == null) {
            throw ApiException.notFound("Demande introuvable.");
        }
        List<Camion> camions;
        if (u.getRole() == Role.ADMIN) {
            camions = em.createQuery("SELECT c FROM Camion c ORDER BY c.immatriculation", Camion.class).getResultList();
        } else if (u.getRole() == Role.TRANSPORTEUR) {
            if (!ouverteAuxOffres(d)) {
                throw ApiException.notFound("Demande introuvable ou plus ouverte aux offres.");
            }
            camions = camionsDe(u.getEntreprise().getId());
        } else {
            throw ApiException.forbidden("ACCES_INTERDIT", "Action réservée aux transporteurs et à l'administrateur.");
        }
        return new ResultatMatching(DemandeDto.de(d), evaluerTous(d, instantanes(camions)));
    }

    /** Demandes PUBLIEE (non échues) pour lesquelles au moins un camion du transporteur est compatible. */
    public List<DemandeCompatibleDto> demandesCompatibles(long utilisateurId, Long villeDepartId, LocalDate dateChargement,
                                                          Long typeCamionId, BigDecimal poidsMaxKg) {
        Utilisateur u = em.find(Utilisateur.class, utilisateurId);
        if (u == null || u.getRole() != Role.TRANSPORTEUR || u.getEntreprise() == null) {
            throw ApiException.forbidden("ACCES_INTERDIT", "Action réservée aux transporteurs.");
        }
        List<Camion> camions = camionsDe(u.getEntreprise().getId());
        if (camions.isEmpty()) {
            return List.of();
        }
        List<Instantane> instantanes = instantanes(camions);
        List<DemandeTransport> demandes = em.createQuery("SELECT d FROM DemandeTransport d WHERE d.statut = :s"
                        + " AND d.dateExpiration > :maintenant ORDER BY d.dateChargement, d.id", DemandeTransport.class)
                .setParameter("s", StatutDemande.PUBLIEE)
                .setParameter("maintenant", Instant.now())
                .getResultList();
        List<DemandeCompatibleDto> resultat = new ArrayList<>();
        for (DemandeTransport d : demandes) {
            if (villeDepartId != null && !Objects.equals(d.getVilleDepart().getId(), villeDepartId)) continue;
            if (dateChargement != null && !d.getDateChargement().equals(dateChargement)) continue;
            if (poidsMaxKg != null && d.getPoidsKg().compareTo(poidsMaxKg) > 0) continue;
            List<EvaluationDto> compatibles = evaluerTous(d, instantanes).stream()
                    .filter(EvaluationDto::compatible)
                    .filter(e -> typeCamionId == null || camions.stream()
                            .anyMatch(c -> c.getId().equals(e.camionId()) && c.getType().getId().equals(typeCamionId)))
                    .toList();
            if (!compatibles.isEmpty()) {
                resultat.add(new DemandeCompatibleDto(DemandeDto.de(d), compatibles));
            }
        }
        return resultat;
    }

    /** Entreprises de transport ayant au moins un camion compatible (notification « nouvelle demande compatible »). */
    public Set<Entreprise> entreprisesCompatibles(DemandeTransport d) {
        List<Camion> camions = em.createQuery("SELECT c FROM Camion c WHERE c.etat = :actif", Camion.class)
                .setParameter("actif", EtatCamion.ACTIF).getResultList();
        MoteurMatching.Demande demande = versDemande(d);
        LocalDate aujourdhui = AppConfig.aujourdhui();
        Set<Entreprise> resultat = new LinkedHashSet<>();
        for (Instantane i : instantanes(camions)) {
            if (!resultat.contains(i.camion().getEntreprise())
                    && MoteurMatching.evaluer(demande, versCamion(i, d), aujourdhui).compatible()) {
                resultat.add(i.camion().getEntreprise());
            }
        }
        return resultat;
    }

    /** Évaluation d'un seul camion (utilisée à l'envoi d'une offre). */
    public Evaluation evaluerCamion(DemandeTransport d, Camion c) {
        return MoteurMatching.evaluer(versDemande(d), versCamion(instantanes(List.of(c)).get(0), d), AppConfig.aujourdhui());
    }

    /** Une demande reçoit des offres tant qu'elle est PUBLIEE et que la fin du jour de chargement n'est pas passée. */
    public static boolean ouverteAuxOffres(DemandeTransport d) {
        return d.getStatut() == StatutDemande.PUBLIEE && !ReglesDemande.estEchue(d.getDateExpiration(), Instant.now());
    }

    // ================================================================== chargement groupé

    private List<Instantane> instantanes(List<Camion> camions) {
        if (camions.isEmpty()) {
            return List.of();
        }
        List<Long> ids = camions.stream().map(Camion::getId).toList();

        Map<Long, List<MoteurMatching.Dispo>> dispos = new HashMap<>();
        for (Disponibilite d : em.createQuery("SELECT d FROM Disponibilite d WHERE d.camion.id IN :ids ORDER BY d.dateDebut, d.id",
                Disponibilite.class).setParameter("ids", ids).getResultList()) {
            dispos.computeIfAbsent(d.getCamion().getId(), k -> new ArrayList<>()).add(new MoteurMatching.Dispo(d.getId(),
                    d.getVilleDepart().getId(), d.getVilleDestination() == null ? null : d.getVilleDestination().getId(),
                    d.getDateDebut(), d.getDateFin(), d.getCapaciteDisponibleKg()));
        }

        Map<Long, List<Reservation>> reservations = new HashMap<>();
        for (Mission m : em.createQuery("SELECT m FROM Mission m WHERE m.camion.id IN :ids AND m.statut <> :annulee", Mission.class)
                .setParameter("ids", ids).setParameter("annulee", StatutMission.ANNULEE).getResultList()) {
            reservations.computeIfAbsent(m.getCamion().getId(), k -> new ArrayList<>())
                    .add(new Reservation(m.getDateDebut(), m.getDateFin(), m.getDemande().getId()));
        }

        // Pièces CAMION obligatoires (actives) et pièces validées de chaque camion.
        List<TypeDocument> obligatoires = em.createQuery("SELECT t FROM TypeDocument t WHERE t.actif = true AND t.obligatoire = true"
                + " AND t.cible = :c ORDER BY t.libelle", TypeDocument.class).setParameter("c", CibleDocument.CAMION).getResultList();
        Map<Long, Set<Long>> validees = new HashMap<>();
        if (!obligatoires.isEmpty()) {
            for (Object[] ligne : em.createQuery("SELECT d.camion.id, d.type.id FROM Document d WHERE d.camion.id IN :ids"
                    + " AND d.statut = :v", Object[].class).setParameter("ids", ids).setParameter("v", StatutValidation.VALIDE).getResultList()) {
                validees.computeIfAbsent((Long) ligne[0], k -> new HashSet<>()).add((Long) ligne[1]);
            }
        }

        List<Instantane> resultat = new ArrayList<>();
        for (Camion c : camions) {
            Set<Long> ok = validees.getOrDefault(c.getId(), Set.of());
            List<String> manquantes = obligatoires.stream().filter(t -> !ok.contains(t.getId())).map(TypeDocument::getLibelle).toList();
            resultat.add(new Instantane(c, dispos.getOrDefault(c.getId(), List.of()),
                    reservations.getOrDefault(c.getId(), List.of()), manquantes));
        }
        return resultat;
    }

    private List<EvaluationDto> evaluerTous(DemandeTransport d, List<Instantane> instantanes) {
        MoteurMatching.Demande demande = versDemande(d);
        LocalDate aujourdhui = AppConfig.aujourdhui();
        return instantanes.stream().map(i -> {
            Camion c = i.camion();
            Evaluation e = MoteurMatching.evaluer(demande, versCamion(i, d), aujourdhui);
            return new EvaluationDto(c.getId(), c.getImmatriculation(), c.getType().getLibelle(), c.getCapaciteKg(),
                    c.getEntreprise().getRaisonSociale(), e.compatible(), e.disponibiliteId(), e.criteres());
        }).sorted((a, b) -> Boolean.compare(b.compatible(), a.compatible())).toList();
    }

    private static MoteurMatching.Demande versDemande(DemandeTransport d) {
        Set<Long> types = d.getCategorie().getTypesCamion().stream()
                .filter(TypeCamion::isActif).map(TypeCamion::getId).collect(Collectors.toSet());
        return new MoteurMatching.Demande(d.getCategorie().getId(), types,
                d.getTypeCamionRequis() == null ? null : d.getTypeCamionRequis().getId(),
                d.getPoidsKg(), d.getVolumeM3(), d.getVilleDepart().getId(), d.getVilleArrivee().getId(),
                d.getDateChargement(), d.getDateLivraisonSouhaitee());
    }

    /** Les missions de la demande évaluée elle-même ne comptent pas comme un conflit (RM3). */
    private static MoteurMatching.Camion versCamion(Instantane i, DemandeTransport demande) {
        Camion c = i.camion();
        List<Periode> periodes = i.reservations().stream()
                .filter(r -> !r.demandeId().equals(demande.getId()))
                .map(r -> new Periode(r.debut(), r.fin())).toList();
        return new MoteurMatching.Camion(c.getId(), c.getType().getId(), c.getType().getLibelle(), c.getCapaciteKg(),
                c.getVolumeM3(), c.getEtat() == EtatCamion.ACTIF, c.getEntreprise().estValidee(),
                i.piecesManquantes(), i.dispos(), periodes);
    }

    private List<Camion> camionsDe(long entrepriseId) {
        return em.createQuery("SELECT c FROM Camion c JOIN FETCH c.type WHERE c.entreprise.id = :e ORDER BY c.immatriculation", Camion.class)
                .setParameter("e", entrepriseId).getResultList();
    }
}
