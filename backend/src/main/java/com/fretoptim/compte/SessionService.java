package com.fretoptim.compte;

import com.fretoptim.securite.JwtCodec;
import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.time.Instant;
import java.util.Optional;

/** Vérification et révocation des sessions (jetons). */
@Stateless
public class SessionService {

    @PersistenceContext
    EntityManager em;

    /**
     * Rôle actuel de l'utilisateur si sa session est valide : compte existant et actif, jeton non révoqué.
     * Le rôle est relu en base pour ne jamais faire confiance à un rôle périmé dans le jeton.
     */
    public Optional<Role> roleSiSessionValide(JwtCodec.Claims claims) {
        if (em.find(JetonRevoque.class, claims.jti()) != null) {
            return Optional.empty();
        }
        Utilisateur u = em.find(Utilisateur.class, claims.userId());
        if (u == null || !u.isActif()) {
            return Optional.empty();
        }
        return Optional.of(u.getRole());
    }

    /** Déconnexion : le jeton est refusé jusqu'à son expiration. Les révocations expirées sont purgées. */
    public void revoquer(JwtCodec.Claims claims) {
        em.createQuery("DELETE FROM JetonRevoque j WHERE j.expiration < :maintenant")
                .setParameter("maintenant", Instant.now())
                .executeUpdate();
        if (em.find(JetonRevoque.class, claims.jti()) == null) {
            em.persist(new JetonRevoque(claims.jti(), claims.expireLe()));
        }
    }
}
