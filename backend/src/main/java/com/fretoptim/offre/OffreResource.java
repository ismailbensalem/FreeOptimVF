package com.fretoptim.offre;

import com.fretoptim.compte.Role;
import com.fretoptim.offre.OffreDtos.MissionCreee;
import com.fretoptim.offre.OffreDtos.OffreDto;
import com.fretoptim.securite.Appelant;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;

import java.util.List;

@Path("/offers")
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class OffreResource {

    @Inject
    OffreService service;

    @Context
    SecurityContext securite;

    /** GET /api/offers/mine : offres envoyées par mon entreprise (transporteur). */
    @GET
    @Path("/mine")
    @RolesAllowed(Role.N_TRANSPORTEUR)
    public List<OffreDto> mesOffres() {
        return service.mesOffres(Appelant.id(securite));
    }

    /** POST /api/offers/{id}/accept : acceptation atomique (chargeur propriétaire) ; 201 + mission, 409 en cas de conflit. */
    @POST
    @Path("/{id}/accept")
    @RolesAllowed(Role.N_CHARGEUR)
    public Response accepter(@PathParam("id") long id) {
        MissionCreee m = service.accepter(Appelant.id(securite), id);
        return Response.status(Response.Status.CREATED).entity(m).build();
    }
}
