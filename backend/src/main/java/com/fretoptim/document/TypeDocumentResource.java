package com.fretoptim.document;

import com.fretoptim.common.ApiException;
import com.fretoptim.compte.Role;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;

import java.util.List;
import java.util.Locale;

/** GET /api/document-types?cible=ENTREPRISE : types de pièces actifs (utilisateurs connectés). */
@Path("/document-types")
@RequestScoped
@RolesAllowed({Role.N_CHARGEUR, Role.N_TRANSPORTEUR, Role.N_ADMIN})
@Produces(MediaType.APPLICATION_JSON)
public class TypeDocumentResource {

    @Inject
    TypeDocumentService types;

    @GET
    public List<TypeDocumentDto> lister(@QueryParam("cible") String cible) {
        return types.listerActifs(cible(cible));
    }

    private static CibleDocument cible(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        try {
            return CibleDocument.valueOf(valeur.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("CIBLE_INCONNUE", "Cible inconnue : ENTREPRISE, CHAUFFEUR, CAMION ou MARCHANDISE.");
        }
    }
}
