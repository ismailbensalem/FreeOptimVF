package com.fretoptim.flotte;

import com.fretoptim.common.RequestValidator;
import com.fretoptim.compte.Role;
import com.fretoptim.flotte.FlotteDtos.CamionDto;
import com.fretoptim.flotte.FlotteDtos.CamionRequest;
import com.fretoptim.flotte.FlotteDtos.ChauffeurDto;
import com.fretoptim.flotte.FlotteDtos.ChauffeurRequest;
import com.fretoptim.flotte.FlotteDtos.DisponibiliteDto;
import com.fretoptim.flotte.FlotteDtos.DisponibiliteRequest;
import com.fretoptim.securite.Appelant;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;

import java.util.List;

/**
 * Flotte du transporteur connecté (CONCEPTION.md, section 8.3) :
 * /api/trucks, /api/drivers, /api/availabilities. Réservé au rôle TRANSPORTEUR.
 */
@Path("/")
@RequestScoped
@RolesAllowed(Role.N_TRANSPORTEUR)
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class FlotteResource {

    @Inject
    FlotteService flotte;

    @Inject
    ChauffeurService chauffeurs;

    @Inject
    RequestValidator validator;

    @Context
    SecurityContext securite;

    // --- camions
    @GET
    @Path("trucks")
    public List<CamionDto> camions() {
        return flotte.mesCamions(moi());
    }

    @POST
    @Path("trucks")
    public Response creerCamion(CamionRequest r) {
        return cree(flotte.creerCamion(moi(), validator.valider(r)));
    }

    @GET
    @Path("trucks/{id}")
    public CamionDto camion(@PathParam("id") long id) {
        return flotte.camion(moi(), id);
    }

    @PUT
    @Path("trucks/{id}")
    public CamionDto modifierCamion(@PathParam("id") long id, CamionRequest r) {
        return flotte.modifierCamion(moi(), id, validator.valider(r));
    }

    // --- chauffeurs
    @GET
    @Path("drivers")
    public List<ChauffeurDto> chauffeurs() {
        return chauffeurs.mesChauffeurs(moi());
    }

    @POST
    @Path("drivers")
    public Response creerChauffeur(ChauffeurRequest r) {
        return cree(chauffeurs.creer(moi(), validator.valider(r)));
    }

    @GET
    @Path("drivers/{id}")
    public ChauffeurDto chauffeur(@PathParam("id") long id) {
        return chauffeurs.chauffeur(moi(), id);
    }

    @PUT
    @Path("drivers/{id}")
    public ChauffeurDto modifierChauffeur(@PathParam("id") long id, ChauffeurRequest r) {
        return chauffeurs.modifier(moi(), id, validator.valider(r));
    }

    // --- disponibilités
    @GET
    @Path("availabilities")
    public List<DisponibiliteDto> disponibilites() {
        return flotte.mesDisponibilites(moi());
    }

    @POST
    @Path("availabilities")
    public Response creerDisponibilite(DisponibiliteRequest r) {
        return cree(flotte.creerDisponibilite(moi(), validator.valider(r)));
    }

    @PUT
    @Path("availabilities/{id}")
    public DisponibiliteDto modifierDisponibilite(@PathParam("id") long id, DisponibiliteRequest r) {
        return flotte.modifierDisponibilite(moi(), id, validator.valider(r));
    }

    @DELETE
    @Path("availabilities/{id}")
    public Response supprimerDisponibilite(@PathParam("id") long id) {
        flotte.supprimerDisponibilite(moi(), id);
        return Response.noContent().build();
    }

    private long moi() {
        return Appelant.id(securite);
    }

    private static Response cree(Object entite) {
        return Response.status(Response.Status.CREATED).entity(entite).build();
    }
}
