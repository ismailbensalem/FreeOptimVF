package com.fretoptim.matching;

import com.fretoptim.compte.Role;
import com.fretoptim.securite.Appelant;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;


/** Matching par règles (cahier 3.5) : résultats expliqués, critère par critère. */
@Path("/matching")
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class MatchingResource {

    @Inject
    MatchingService service;

    @Context
    SecurityContext securite;

    /** GET /api/matching/requests/{id} : évaluation de chaque camion (transporteur : les siens ; admin : tous). */
    @GET
    @Path("/requests/{id}")
    @RolesAllowed({Role.N_TRANSPORTEUR, Role.N_ADMIN})
    public MatchingService.ResultatMatching evaluer(@PathParam("id") long id) {
        return service.evaluer(Appelant.id(securite), id);
    }
}
