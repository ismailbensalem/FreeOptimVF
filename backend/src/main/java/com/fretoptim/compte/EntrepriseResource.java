package com.fretoptim.compte;

import com.fretoptim.compte.dto.ProfilDto;
import com.fretoptim.securite.Appelant;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;

@Path("/companies/me")
@RequestScoped
@RolesAllowed({Role.N_CHARGEUR, Role.N_TRANSPORTEUR})
@Produces(MediaType.APPLICATION_JSON)
public class EntrepriseResource {

    @Inject
    EntrepriseService service;

    @Context
    SecurityContext securite;

    /** POST /api/companies/me/resubmit : entreprise REFUSE → EN_ATTENTE (409 sinon). */
    @POST
    @Path("/resubmit")
    public ProfilDto resoumettre() {
        return service.resoumettre(Appelant.id(securite));
    }
}
