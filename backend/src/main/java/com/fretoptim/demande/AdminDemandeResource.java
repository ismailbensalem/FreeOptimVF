package com.fretoptim.demande;

import com.fretoptim.common.PageDto;
import com.fretoptim.compte.Role;
import com.fretoptim.demande.DemandeDtos.DemandeDto;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.json.Json;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;

/** Supervision des demandes par l'administrateur. */
@Path("/admin/transport-requests")
@RequestScoped
@RolesAllowed(Role.N_ADMIN)
@Produces(MediaType.APPLICATION_JSON)
public class AdminDemandeResource {

    @Inject
    DemandeService service;

    @GET
    public PageDto<DemandeDto> lister(@QueryParam("statut") String statut,
                                      @QueryParam("page") @DefaultValue("0") int page,
                                      @QueryParam("size") @DefaultValue("20") int size) {
        return service.toutes(DemandeResource.statut(statut), page, size);
    }

    /** Lance immédiatement l'expiration (même traitement que le timer de 15 min) ; renvoie {"expirees": n}. */
    @POST
    @Path("/expire")
    public String expirerMaintenant() {
        return Json.createObjectBuilder().add("expirees", service.expirerEchues()).build().toString();
    }
}
