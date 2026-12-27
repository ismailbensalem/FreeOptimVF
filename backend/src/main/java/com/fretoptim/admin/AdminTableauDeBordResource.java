package com.fretoptim.admin;

import com.fretoptim.common.PageDto;
import com.fretoptim.compte.Role;
import com.fretoptim.securite.Appelant;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.json.JsonObject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;

/** GET /api/admin/dashboard, GET /api/admin/users, PATCH /api/admin/users/{id} {"actif": false}. */
@Path("/admin/pilotage")
@RequestScoped
@RolesAllowed(Role.N_ADMIN)
@Produces(MediaType.APPLICATION_JSON)
public class AdminTableauDeBordResource {

    @Inject
    AdminService service;

    @Context
    SecurityContext securite;

    @GET
    @Path("/dashboard")
    public AdminService.TableauDeBord tableauDeBord() {
        return service.tableauDeBord();
    }

    @GET
    @Path("/users")
    public PageDto<AdminService.UtilisateurDto> utilisateurs(@QueryParam("page") @DefaultValue("0") int page,
                                                            @QueryParam("size") @DefaultValue("50") int size) {
        return service.utilisateurs(page, size);
    }

    @PATCH
    @Path("/users/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    public AdminService.UtilisateurDto activer(@PathParam("id") long id, JsonObject corps) {
        boolean actif = corps != null && corps.containsKey("actif") && corps.getBoolean("actif");
        return service.activer(Appelant.id(securite), id, actif);
    }
}
