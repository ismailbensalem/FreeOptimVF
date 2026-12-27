package com.fretoptim.admin;

import com.fretoptim.common.MotifJson;
import com.fretoptim.common.RequestValidator;
import com.fretoptim.compte.Role;
import com.fretoptim.document.DocumentDto;
import com.fretoptim.document.DocumentService;
import com.fretoptim.document.TypeDocumentDto;
import com.fretoptim.document.TypeDocumentService;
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

/** Administration des pièces justificatives : types paramétrables et décisions sur les documents. */
@Path("/admin")
@RequestScoped
@RolesAllowed(Role.N_ADMIN)
@Produces(MediaType.APPLICATION_JSON)
public class AdminDocumentResource {

    @Inject
    DocumentService documents;

    @Inject
    TypeDocumentService types;

    @Inject
    RequestValidator validator;

    @Context
    SecurityContext securite;

    /** GET /api/admin/document-types : tous les types, actifs ou désactivés. */
    @GET
    @Path("document-types")
    public List<TypeDocumentDto> types() {
        return types.listerTous();
    }

    @POST
    @Path("document-types")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response creerType(TypeDocumentDto.Creation requete) {
        TypeDocumentDto t = types.creer(validator.valider(requete), Appelant.id(securite));
        return Response.status(Response.Status.CREATED).entity(t).build();
    }

    /** PUT /api/admin/document-types/{id} : libellé, obligatoire, actif (désactiver plutôt que supprimer). */
    @PUT
    @Path("document-types/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    public TypeDocumentDto modifierType(@PathParam("id") long id, TypeDocumentDto.Modification requete) {
        return types.modifier(id, validator.valider(requete), Appelant.id(securite));
    }

    @POST
    @Path("documents/{id}/validate")
    public DocumentDto valider(@PathParam("id") long id) {
        return documents.valider(id, Appelant.id(securite));
    }

    /** Corps {"motif": "..."} obligatoire (400 MOTIF_OBLIGATOIRE sinon). */
    @POST
    @Path("documents/{id}/reject")
    public DocumentDto refuser(@PathParam("id") long id, String corps) {
        return documents.refuser(id, Appelant.id(securite), MotifJson.lire(corps));
    }
}
