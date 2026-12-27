package com.fretoptim.securite;

import com.fretoptim.common.ApiException;
import jakarta.ws.rs.core.SecurityContext;

/** Identifiant de l'utilisateur connecté, lu dans le SecurityContext JAX-RS. */
public final class Appelant {

    private Appelant() {
    }

    public static long id(SecurityContext securite) {
        if (securite == null || securite.getUserPrincipal() == null) {
            throw ApiException.unauthorized("NON_AUTHENTIFIE", "Authentification requise : connectez-vous.");
        }
        return Long.parseLong(securite.getUserPrincipal().getName());
    }
}
