package com.fretoptim.compte;

import com.fretoptim.audit.JournalAuditService;
import com.fretoptim.referentiel.Ville;
import com.fretoptim.securite.PasswordService;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Comptes de test imposés par l'ENSIASD (cahier des charges, section 18.2).
 * - créés une seule fois (recherche insensible à la casse : aucun doublon au redémarrage) ;
 * - CHARGEUR et TRANSPORTEUR rattachés à des entreprises de démonstration déjà VALIDE (RM1 respectée) ;
 * - désactivés quand le mode démonstration est coupé (FRETOPTIM_DEMO_ACCOUNTS=false).
 */
@Stateless
public class DemoDataService {

    private static final Logger LOG = Logger.getLogger(DemoDataService.class.getName());

    /** Mot de passe imposé, connu de tous : ces comptes ne doivent jamais être actifs en déploiement réel. */
    static final String MOT_DE_PASSE_DEMO = "ENSIASD2026";
    static final String EMAIL_ADMIN = "ENSIASD@admin.com";
    static final String EMAIL_CHARGEUR = "ENSIASD@CHARGEUR.com";
    static final String EMAIL_TRANSPORTEUR = "ENSIASD@TRANSPORTEUR.com";
    static final String VILLE_DEMO = "Agadir";

    private record CompteDemo(String email, String nom, Role role, String raisonSociale, String rc, TypeEntreprise type) {
    }

    private static final List<CompteDemo> COMPTES = List.of(
            new CompteDemo(EMAIL_ADMIN, "Administrateur (démo ENSIASD)", Role.ADMIN, null, null, null),
            new CompteDemo(EMAIL_CHARGEUR, "Chargeur (démo ENSIASD)", Role.CHARGEUR,
                    "[DÉMO] Coopérative chargeur ENSIASD", "DEMO-CHARGEUR-ENSIASD", TypeEntreprise.CHARGEUR),
            new CompteDemo(EMAIL_TRANSPORTEUR, "Transporteur (démo ENSIASD)", Role.TRANSPORTEUR,
                    "[DÉMO] Transports ENSIASD", "DEMO-TRANSPORTEUR-ENSIASD", TypeEntreprise.TRANSPORTEUR));

    @PersistenceContext
    EntityManager em;

    @Inject
    PasswordService passwordService;

    @Inject
    AuthService authService;

    @Inject
    JournalAuditService audit;

    public void creerOuActiver() {
        for (CompteDemo c : COMPTES) {
            Optional<Utilisateur> existant = authService.trouverParEmail(c.email());
            if (existant.isPresent()) {
                Utilisateur u = existant.get();
                if (!u.isActif()) {
                    u.setActif(true);
                    LOG.info("Compte de démonstration réactivé : " + c.email());
                }
                if (u.getEntreprise() != null && !u.getEntreprise().estValidee()) {
                    LOG.warning("L'entreprise du compte de démonstration " + c.email()
                            + " n'est pas VALIDE (statut " + u.getEntreprise().getStatut() + ").");
                }
                continue;
            }
            Entreprise entreprise = c.type() == null ? null : entrepriseDemo(c);
            Utilisateur u = new Utilisateur(c.email(), passwordService.hacher(MOT_DE_PASSE_DEMO), c.nom(), c.role(), entreprise);
            em.persist(u);
            em.flush();
            audit.enregistrer(null, "CREATION_COMPTE_DEMO", "UTILISATEUR", u.getId(), "Compte de démonstration ENSIASD : " + c.email());
            LOG.info("Compte de démonstration créé : " + c.email() + " (" + c.role() + ")");
        }
    }

    public void desactiver() {
        for (CompteDemo c : COMPTES) {
            authService.trouverParEmail(c.email()).filter(Utilisateur::isActif).ifPresent(u -> {
                u.setActif(false);
                LOG.info("Mode démonstration désactivé : compte " + c.email() + " désactivé.");
            });
        }
    }

    private Entreprise entrepriseDemo(CompteDemo c) {
        Optional<Entreprise> existante = em.createQuery("SELECT e FROM Entreprise e WHERE e.numeroRC = :rc", Entreprise.class)
                .setParameter("rc", c.rc())
                .getResultStream()
                .findFirst();
        if (existante.isPresent()) {
            return existante.get();
        }
        Ville ville = em.createQuery("SELECT v FROM Ville v WHERE v.nom = :nom", Ville.class)
                .setParameter("nom", VILLE_DEMO)
                .getSingleResult();
        Entreprise e = new Entreprise(c.raisonSociale(), c.rc(), "+212 000 000 000", null,
                "Adresse de démonstration", ville, c.type());
        e.forcerStatutDemo(StatutValidation.VALIDE);
        em.persist(e);
        return e;
    }
}
