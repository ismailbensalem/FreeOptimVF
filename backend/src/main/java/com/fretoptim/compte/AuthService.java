package com.fretoptim.compte;

import com.fretoptim.common.ApiException;
import com.fretoptim.compte.dto.ConnexionRequest;
import com.fretoptim.compte.dto.ConnexionResponse;
import com.fretoptim.compte.dto.ProfilDto;
import com.fretoptim.securite.JwtCodec;
import com.fretoptim.securite.JwtService;
import com.fretoptim.securite.PasswordService;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.util.Optional;

@Stateless
public class AuthService {

    /** Message identique pour un e-mail inconnu ou un mauvais mot de passe (ne révèle pas si le compte existe). */
    private static final String IDENTIFIANTS_INVALIDES = "E-mail ou mot de passe incorrect.";

    @PersistenceContext
    EntityManager em;

    @Inject
    PasswordService passwordService;

    @Inject
    JwtService jwtService;

    @Inject
    com.fretoptim.securite.LimiteConnexion limite;

    public ConnexionResponse connecter(ConnexionRequest requete) {
        String cle = Utilisateur.normaliserEmail(requete.email());
        if (limite.bloque(cle, java.time.Instant.now())) {
            throw new ApiException(429, "TROP_DE_TENTATIVES",
                    "Trop de tentatives de connexion échouées. Réessayez dans 15 minutes.", null);
        }
        Optional<Utilisateur> trouve = trouverParEmail(requete.email());
        String hash = trouve.map(Utilisateur::getMotDePasseHash).orElse(null);
        if (!passwordService.verifier(requete.motDePasse(), hash)) {
            limite.echec(cle, java.time.Instant.now());
            throw ApiException.unauthorized("IDENTIFIANTS_INVALIDES", IDENTIFIANTS_INVALIDES);
        }
        limite.succes(cle);
        Utilisateur u = trouve.get();
        if (!u.isActif()) {
            throw ApiException.forbidden("COMPTE_DESACTIVE", "Ce compte est désactivé.");
        }
        JwtCodec.Jeton jeton = jwtService.creer(u.getId(), u.getRole());
        return new ConnexionResponse(jeton.valeur(), jeton.expireLe(), ProfilDto.de(u));
    }

    public ProfilDto profil(long utilisateurId) {
        Utilisateur u = em.find(Utilisateur.class, utilisateurId);
        if (u == null) {
            throw ApiException.unauthorized("NON_AUTHENTIFIE", "Authentification requise : connectez-vous.");
        }
        return ProfilDto.de(u);
    }

    /** Recherche insensible à la casse (consignes ENSIASD, section 18.2). */
    public Optional<Utilisateur> trouverParEmail(String email) {
        return em.createQuery("SELECT u FROM Utilisateur u WHERE lower(u.email) = :email", Utilisateur.class)
                .setParameter("email", Utilisateur.normaliserEmail(email))
                .getResultStream()
                .findFirst();
    }
}
