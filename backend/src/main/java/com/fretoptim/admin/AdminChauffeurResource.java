package com.fretoptim.admin;

import com.fretoptim.common.MotifJson;
import com.fretoptim.compte.Role;
import com.fretoptim.flotte.ChauffeurService;
import com.fretoptim.flotte.FlotteDtos.ChauffeurDto;
import com.fretoptim.securite.Appelant;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;

/** Vérification des chauffeurs (identité et permis) par l'administrateur. */
@Path("/admin/drivers")
@RequestScoped
@RolesAllowed(Role.N_ADMIN)
@Produces(MediaType.APPLICATION_JSON)
public class AdminChauffeurResource {

    @Inject
    ChauffeurService service;

    @Context
    SecurityContext securite;

    @POST
    @Path("/{id}/validate")
    public ChauffeurDto valider(@PathParam("id") long id) {
        return service.valider(id, Appelant.id(securite));
    }

    /** Corps {"motif": "..."} obligatoire (400 MOTIF_OBLIGATOIRE sinon). */
    @POST
    @Path("/{id}/reject")
    public ChauffeurDto refuser(@PathParam("id") long id, String corps) {
        return service.refuser(id, Appelant.id(securite), MotifJson.lire(corps));
    }
}
