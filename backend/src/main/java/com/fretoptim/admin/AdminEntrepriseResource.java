package com.fretoptim.admin;

import com.fretoptim.common.ApiException;
import com.fretoptim.common.PageDto;
import com.fretoptim.compte.Role;
import com.fretoptim.compte.StatutValidation;
import com.fretoptim.securite.Appelant;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.RequestScoped;
import com.fretoptim.common.MotifJson;
import jakarta.inject.Inject;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;

/** Validation des entreprises par l'administrateur (CONCEPTION.md, section 8.6). */
@Path("/admin/companies")
@RequestScoped
@RolesAllowed(Role.N_ADMIN)
@Produces(MediaType.APPLICATION_JSON)
public class AdminEntrepriseResource {

    @Inject
    ValidationEntrepriseService service;

    @Context
    SecurityContext securite;

    /** GET /api/admin/companies?statut=EN_ATTENTE&page=0&size=20 (statut facultatif). */
    @GET
    public PageDto<EntrepriseAdminDto> lister(@QueryParam("statut") String statut,
                                              @QueryParam("q") String recherche,
                                              @QueryParam("page") @DefaultValue("0") int page,
                                              @QueryParam("size") @DefaultValue("20") int size) {
        return service.lister(statut(statut), recherche, page, size);
    }

    @GET
    @Path("/{id}")
    public EntrepriseAdminDto detail(@PathParam("id") long id) {
        return service.detail(id);
    }

    @POST
    @Path("/{id}/validate")
    public EntrepriseAdminDto valider(@PathParam("id") long id) {
        return service.valider(id, Appelant.id(securite));
    }

    /**
     * Corps attendu : {"motif": "..."}. Le corps est lu comme texte pour qu'un appel sans corps
     * (ou sans Content-Type) aboutisse à 400 MOTIF_OBLIGATOIRE plutôt qu'à 415.
     */
    @POST
    @Path("/{id}/reject")
    public EntrepriseAdminDto refuser(@PathParam("id") long id, String corps) {
        return service.refuser(id, Appelant.id(securite), MotifJson.lire(corps));
    }

    private static StatutValidation statut(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        try {
            return StatutValidation.valueOf(valeur.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("STATUT_INCONNU", "Statut inconnu : utiliser EN_ATTENTE, VALIDE ou REFUSE.");
        }
    }
}
