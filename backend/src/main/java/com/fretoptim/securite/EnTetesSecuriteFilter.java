package com.fretoptim.securite;

import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.ext.Provider;

/** En-têtes de sécurité ajoutés à toutes les réponses de l'API (cahier 11.1). */
@Provider
public class EnTetesSecuriteFilter implements ContainerResponseFilter {

    @Override
    public void filter(ContainerRequestContext requete, ContainerResponseContext reponse) {
        MultivaluedMap<String, Object> h = reponse.getHeaders();
        h.putSingle("X-Content-Type-Options", "nosniff");
        h.putSingle("X-Frame-Options", "DENY");
        h.putSingle("Referrer-Policy", "no-referrer");
        h.putSingle("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'");
        // Données personnelles et métier : jamais en cache (navigateur ou proxy).
        h.putIfAbsent("Cache-Control", java.util.List.of("no-store"));
    }
}
