package com.fretoptim.compte.dto;

import java.time.Instant;

/** Réponse de connexion : jeton à envoyer dans "Authorization: Bearer ..." et profil. */
public record ConnexionResponse(String token, Instant expireLe, ProfilDto utilisateur) {
}
