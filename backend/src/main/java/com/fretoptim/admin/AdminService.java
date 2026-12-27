package com.fretoptim.admin;

import com.fretoptim.audit.JournalAuditService;
import com.fretoptim.common.ApiException;
import com.fretoptim.common.PageDto;
import com.fretoptim.compte.Utilisateur;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Tableau de bord statistique et gestion des utilisateurs (cahier 3.4). */
@Stateless
public class AdminService {

    @PersistenceContext
    EntityManager em;

    @Inject
    JournalAuditService audit;

    public record TableauDeBord(Map<String, Long> entreprisesParStatut, Map<String, Long> entreprisesParType,
                                Map<String, Long> demandesParStatut, Map<String, Long> offresParStatut,
                                Map<String, Long> missionsParStatut, long totalDemandes, long demandesAttribuees,
                                /** Demandes attribuées ou clôturées / demandes publiées hors annulées, en %. */
                                Double tauxAttribution, long utilisateursActifs, long camions, long chauffeursEnAttente,
                                long documentsEnAttente, long incidents, Double noteMoyenne, long evaluations,
                                long notifications) {
    }

    public record UtilisateurDto(Long id, String email, String nomComplet, String role, String entreprise,
                                 String statutEntreprise, boolean actif) {
    }

    public TableauDeBord tableauDeBord() {
        Map<String, Long> demandes = groupes("SELECT d.statut, COUNT(d) FROM DemandeTransport d GROUP BY d.statut");
        long total = demandes.values().stream().mapToLong(Long::longValue).sum();
        long attribuees = demandes.getOrDefault("ATTRIBUEE", 0L) + demandes.getOrDefault("CLOTUREE", 0L);
        long horsAnnulees = total - demandes.getOrDefault("ANNULEE", 0L);
        Double taux = horsAnnulees == 0 ? null : Math.round(attribuees * 1000.0 / horsAnnulees) / 10.0;
        Object[] notes = em.createQuery("SELECT AVG(e.note), COUNT(e) FROM Evaluation e", Object[].class).getSingleResult();
        return new TableauDeBord(
                groupes("SELECT e.statut, COUNT(e) FROM Entreprise e GROUP BY e.statut"),
                groupes("SELECT e.type, COUNT(e) FROM Entreprise e GROUP BY e.type"),
                demandes,
                groupes("SELECT o.statut, COUNT(o) FROM Offre o GROUP BY o.statut"),
                groupes("SELECT m.statut, COUNT(m) FROM Mission m GROUP BY m.statut"),
                total, attribuees, taux,
                compter("SELECT COUNT(u) FROM Utilisateur u WHERE u.actif = true"),
                compter("SELECT COUNT(c) FROM Camion c"),
                compter("SELECT COUNT(c) FROM Chauffeur c WHERE c.statut = com.fretoptim.compte.StatutValidation.EN_ATTENTE"),
                compter("SELECT COUNT(d) FROM Document d WHERE d.statut = com.fretoptim.compte.StatutValidation.EN_ATTENTE"),
                compter("SELECT COUNT(i) FROM Incident i"),
                notes[0] == null ? null : Math.round(((Number) notes[0]).doubleValue() * 10) / 10.0,
                ((Number) notes[1]).longValue(),
                compter("SELECT COUNT(n) FROM NotificationEnvoyee n"));
    }

    public PageDto<UtilisateurDto> utilisateurs(int page, int size) {
        int p = PageDto.page(page);
        int s = PageDto.size(size);
        List<UtilisateurDto> items = em.createQuery("SELECT u FROM Utilisateur u LEFT JOIN FETCH u.entreprise ORDER BY u.id", Utilisateur.class)
                .setFirstResult(p * s).setMaxResults(s).getResultStream()
                .map(u -> new UtilisateurDto(u.getId(), u.getEmail(), u.getNomComplet(), u.getRole().name(),
                        u.getEntreprise() == null ? null : u.getEntreprise().getRaisonSociale(),
                        u.getEntreprise() == null ? null : u.getEntreprise().getStatut().name(), u.isActif()))
                .toList();
        return new PageDto<>(items, compter("SELECT COUNT(u) FROM Utilisateur u"), p, s);
    }

    /** Active ou désactive un utilisateur (un compte désactivé ne peut plus se connecter, ses jetons sont refusés). */
    public UtilisateurDto activer(long adminId, long id, boolean actif) {
        if (adminId == id && !actif) {
            throw ApiException.conflict("AUTO_DESACTIVATION", "Vous ne pouvez pas désactiver votre propre compte.");
        }
        Utilisateur u = em.find(Utilisateur.class, id);
        if (u == null) {
            throw ApiException.notFound("Utilisateur introuvable.");
        }
        u.setActif(actif);
        audit.enregistrer(em.find(Utilisateur.class, adminId), actif ? "ACTIVATION_UTILISATEUR" : "DESACTIVATION_UTILISATEUR",
                "UTILISATEUR", id, u.getEmail());
        return new UtilisateurDto(u.getId(), u.getEmail(), u.getNomComplet(), u.getRole().name(),
                u.getEntreprise() == null ? null : u.getEntreprise().getRaisonSociale(),
                u.getEntreprise() == null ? null : u.getEntreprise().getStatut().name(), u.isActif());
    }

    private Map<String, Long> groupes(String jpql) {
        Map<String, Long> m = new LinkedHashMap<>();
        for (Object[] ligne : em.createQuery(jpql, Object[].class).getResultList()) {
            m.put(String.valueOf(ligne[0]), ((Number) ligne[1]).longValue());
        }
        return m;
    }

    private long compter(String jpql) {
        return em.createQuery(jpql, Long.class).getSingleResult();
    }
}
