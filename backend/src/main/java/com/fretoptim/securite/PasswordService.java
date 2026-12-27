package com.fretoptim.securite;

import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.security.enterprise.identitystore.Pbkdf2PasswordHash;

import java.util.Map;

/**
 * Hachage des mots de passe avec Pbkdf2PasswordHash (fourni par Jakarta Security).
 * Aucun mot de passe n'est jamais stocké ni journalisé en clair.
 */
@ApplicationScoped
public class PasswordService {

    @Inject
    Pbkdf2PasswordHash pbkdf2;

    /** Hash de référence pour garder un temps de réponse identique quand l'e-mail est inconnu. */
    private String hashFactice;

    @PostConstruct
    void init() {
        pbkdf2.initialize(Map.of(
                "Pbkdf2PasswordHash.Algorithm", "PBKDF2WithHmacSHA256",
                "Pbkdf2PasswordHash.Iterations", "210000",
                "Pbkdf2PasswordHash.SaltSizeBytes", "32",
                "Pbkdf2PasswordHash.KeySizeBytes", "32"));
        hashFactice = pbkdf2.generate("mot-de-passe-factice-fretoptim".toCharArray());
    }

    public String hacher(String motDePasse) {
        return pbkdf2.generate(motDePasse.toCharArray());
    }

    /** Vérifie le mot de passe. Si aucun hash n'est connu, compare au hash factice (même durée) et refuse. */
    public boolean verifier(String motDePasse, String hashStocke) {
        if (motDePasse == null) {
            return false;
        }
        if (hashStocke == null) {
            pbkdf2.verify(motDePasse.toCharArray(), hashFactice);
            return false;
        }
        return pbkdf2.verify(motDePasse.toCharArray(), hashStocke);
    }
}
