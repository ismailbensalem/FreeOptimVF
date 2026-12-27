package com.fretoptim.compte;

import com.fretoptim.audit.JournalAuditService;
import com.fretoptim.common.ApiException;
import com.fretoptim.compte.dto.InscriptionRequest;
import com.fretoptim.compte.dto.ProfilDto;
import com.fretoptim.referentiel.Ville;
import com.fretoptim.securite.PasswordService;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/**
 * Inscription d'une entreprise CHARGEUR ou TRANSPORTEUR et de son premier utilisateur.
 * L'entreprise démarre au statut EN_ATTENTE : elle doit être validée par l'admin (RM1).
 */
@Stateless
public class InscriptionService {

    @PersistenceContext
    EntityManager em;

    @Inject
    PasswordService passwordService;

    @Inject
    AuthService authService;

    @Inject
    JournalAuditService audit;

    public ProfilDto inscrire(InscriptionRequest r) {
        // Le DTO n'accepte que CHARGEUR ou TRANSPORTEUR : jamais ADMIN.
        TypeEntreprise type = TypeEntreprise.valueOf(r.typeEntreprise());

        if (authService.trouverParEmail(r.email()).isPresent()) {
            throw ApiException.conflict("EMAIL_DEJA_UTILISE", "Un compte existe déjà avec cet e-mail.");
        }
        String numeroRC = r.numeroRC().trim();
        Long rcExistant = em.createQuery("SELECT COUNT(e) FROM Entreprise e WHERE lower(e.numeroRC) = :rc", Long.class)
                .setParameter("rc", numeroRC.toLowerCase(java.util.Locale.ROOT))
                .getSingleResult();
        if (rcExistant > 0) {
            throw ApiException.conflict("RC_DEJA_UTILISE", "Une entreprise est déjà inscrite avec ce numéro RC.");
        }
        Ville ville = em.find(Ville.class, r.villeId());
        if (ville == null || !ville.isActif()) {
            throw ApiException.badRequest("VILLE_INCONNUE", "La ville choisie n'existe pas.");
        }

        Entreprise entreprise = new Entreprise(r.raisonSociale().trim(), numeroRC, r.telephone().trim(),
                vide(r.emailEntreprise()), vide(r.adresse()), ville, type);
        em.persist(entreprise);

        Utilisateur utilisateur = new Utilisateur(r.email().trim(), passwordService.hacher(r.motDePasse()),
                r.nomComplet().trim(), type.roleUtilisateur(), entreprise);
        em.persist(utilisateur);
        em.flush();

        audit.enregistrer(utilisateur, "INSCRIPTION_ENTREPRISE", "ENTREPRISE", entreprise.getId(),
                "Inscription " + type + " : " + entreprise.getRaisonSociale());
        return ProfilDto.de(utilisateur);
    }

    private static String vide(String valeur) {
        return valeur == null || valeur.isBlank() ? null : valeur.trim();
    }
}
