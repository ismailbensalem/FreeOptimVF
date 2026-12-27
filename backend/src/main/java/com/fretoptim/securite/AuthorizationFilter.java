package com.fretoptim.securite;

import com.fretoptim.common.ErrorResponse;
import jakarta.annotation.Priority;
import jakarta.annotation.security.DenyAll;
import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ResourceInfo;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.ext.Provider;

import java.lang.reflect.Method;

/**
 * Contrôle des rôles sur chaque endpoint JAX-RS, côté serveur.
 * - @PermitAll : public ;
 * - @RolesAllowed : non connecté → 401, mauvais rôle → 403 ;
 * - aucune annotation (ou @DenyAll) : refusé par défaut (sécurité « fermée »).
 * Le contrôle de PROPRIÉTÉ des données (« est-ce bien mon entreprise ? ») est fait dans les services.
 */
@Provider
@Priority(Priorities.AUTHORIZATION)
public class AuthorizationFilter implements ContainerRequestFilter {

    @Context
    ResourceInfo resourceInfo;

    @Override
    public void filter(ContainerRequestContext requete) {
        Method methode = resourceInfo.getResourceMethod();
        Class<?> classe = resourceInfo.getResourceClass();
        if (methode == null || classe == null) {
            return; // aucune ressource trouvée : JAX-RS répondra 404/405
        }
        if (methode.isAnnotationPresent(DenyAll.class)) {
            refuser(requete, 403);
            return;
        }
        if (methode.isAnnotationPresent(PermitAll.class)) {
            return;
        }
        RolesAllowed roles = methode.getAnnotation(RolesAllowed.class);
        if (roles == null) {
            if (classe.isAnnotationPresent(PermitAll.class)) {
                return;
            }
            roles = classe.getAnnotation(RolesAllowed.class);
        }

        SecurityContext securite = requete.getSecurityContext();
        if (securite == null || securite.getUserPrincipal() == null) {
            refuser(requete, 401);
            return;
        }
        if (roles != null) {
            for (String role : roles.value()) {
                if (securite.isUserInRole(role)) {
                    return;
                }
            }
        }
        refuser(requete, 403);
    }

    private static void refuser(ContainerRequestContext requete, int statut) {
        ErrorResponse corps = statut == 401
                ? new ErrorResponse("NON_AUTHENTIFIE", "Authentification requise : connectez-vous.")
                : new ErrorResponse("ACCES_INTERDIT", "Vous n'avez pas les droits pour cette action.");
        requete.abortWith(Response.status(statut).type(MediaType.APPLICATION_JSON_TYPE).entity(corps).build());
    }
}
