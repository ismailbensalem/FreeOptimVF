package com.fretoptim.admin;

import com.fretoptim.common.RequestValidator;
import com.fretoptim.compte.Role;
import com.fretoptim.referentiel.ReferentielDtos.CategorieDto;
import com.fretoptim.referentiel.ReferentielDtos.CategorieRequest;
import com.fretoptim.referentiel.ReferentielDtos.TypeCamionCreation;
import com.fretoptim.referentiel.ReferentielDtos.TypeCamionDto;
import com.fretoptim.referentiel.ReferentielDtos.TypeCamionModification;
import com.fretoptim.referentiel.ReferentielDtos.VilleDto;
import com.fretoptim.referentiel.ReferentielDtos.VilleRequest;
import com.fretoptim.referentiel.ReferentielService;
import com.fretoptim.securite.Appelant;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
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
 * Gestion des référentiels par l'administrateur (actifs et désactivés).
 * Pas de suppression : un élément est désactivé (PUT avec "actif": false).
 */
@Path("/admin")
@RequestScoped
@RolesAllowed(Role.N_ADMIN)
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AdminReferentielResource {

    @Inject
    ReferentielService service;

    @Inject
    RequestValidator validator;

    @Context
    SecurityContext securite;

    // --- villes
    @GET
    @Path("cities")
    public List<VilleDto> villes() {
        return service.villes(false);
    }

    @POST
    @Path("cities")
    public Response creerVille(VilleRequest r) {
        return cree(service.creerVille(validator.valider(r), Appelant.id(securite)));
    }

    @PUT
    @Path("cities/{id}")
    public VilleDto modifierVille(@PathParam("id") long id, VilleRequest r) {
        return service.modifierVille(id, validator.valider(r), Appelant.id(securite));
    }

    // --- types de camion
    @GET
    @Path("truck-types")
    public List<TypeCamionDto> typesCamion() {
        return service.typesCamion(false);
    }

    @POST
    @Path("truck-types")
    public Response creerTypeCamion(TypeCamionCreation r) {
        return cree(service.creerTypeCamion(validator.valider(r), Appelant.id(securite)));
    }

    @PUT
    @Path("truck-types/{id}")
    public TypeCamionDto modifierTypeCamion(@PathParam("id") long id, TypeCamionModification r) {
        return service.modifierTypeCamion(id, validator.valider(r), Appelant.id(securite));
    }

    // --- catégories de marchandises
    @GET
    @Path("cargo-categories")
    public List<CategorieDto> categories() {
        return service.categories(false);
    }

    @POST
    @Path("cargo-categories")
    public Response creerCategorie(CategorieRequest r) {
        return cree(service.creerCategorie(validator.valider(r), Appelant.id(securite)));
    }

    @PUT
    @Path("cargo-categories/{id}")
    public CategorieDto modifierCategorie(@PathParam("id") long id, CategorieRequest r) {
        return service.modifierCategorie(id, validator.valider(r), Appelant.id(securite));
    }

    private static Response cree(Object entite) {
        return Response.status(Response.Status.CREATED).entity(entite).build();
    }
}
