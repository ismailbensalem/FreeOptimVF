package com.fretoptim.referentiel;

import com.fretoptim.referentiel.ReferentielDtos.CategorieDto;
import com.fretoptim.referentiel.ReferentielDtos.TypeCamionDto;
import com.fretoptim.referentiel.ReferentielDtos.VilleDto;
import jakarta.annotation.security.PermitAll;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.util.List;

/**
 * Référentiels publics (éléments actifs seulement), utiles dès l'inscription et dans les formulaires :
 * GET /api/cities, GET /api/truck-types, GET /api/cargo-categories.
 */
@Path("/")
@RequestScoped
@PermitAll
@Produces(MediaType.APPLICATION_JSON)
public class ReferentielResource {

    @Inject
    ReferentielService service;

    @GET
    @Path("cities")
    public List<VilleDto> villes() {
        return service.villes(true);
    }

    @GET
    @Path("truck-types")
    public List<TypeCamionDto> typesCamion() {
        return service.typesCamion(true);
    }

    @GET
    @Path("cargo-categories")
    public List<CategorieDto> categories() {
        return service.categories(true);
    }
}
