package com.fretoptim.securite;

import jakarta.enterprise.context.ApplicationScoped;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limite les tentatives de connexion (protection contre le devinage de mot de passe) :
 * après {@value #MAX_ECHECS} échecs pour un même e-mail en {@code FENETRE}, nouvelles tentatives refusées (429)
 * jusqu'à la fin de la fenêtre. Une connexion réussie remet le compteur à zéro. Mémoire du serveur uniquement.
 */
@ApplicationScoped
public class LimiteConnexion {

    static final int MAX_ECHECS = 5;
    static final Duration FENETRE = Duration.ofMinutes(15);

    private record Compteur(int echecs, Instant debut) {
    }

    private final Map<String, Compteur> compteurs = new ConcurrentHashMap<>();

    /** true si l'e-mail est temporairement bloqué. */
    public boolean bloque(String email, Instant maintenant) {
        Compteur c = compteurs.get(email);
        if (c == null) {
            return false;
        }
        if (maintenant.isAfter(c.debut().plus(FENETRE))) {
            compteurs.remove(email);
            return false;
        }
        return c.echecs() >= MAX_ECHECS;
    }

    public void echec(String email, Instant maintenant) {
        compteurs.compute(email, (k, c) -> c == null || maintenant.isAfter(c.debut().plus(FENETRE))
                ? new Compteur(1, maintenant) : new Compteur(c.echecs() + 1, c.debut()));
    }

    public void succes(String email) {
        compteurs.remove(email);
    }
}
