package com.fretoptim.document;

import com.fretoptim.common.ApiException;
import com.fretoptim.compte.Role;
import com.fretoptim.config.AppConfig;
import com.fretoptim.securite.Appelant;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.FormParam;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.EntityPart;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Pièces justificatives de l'entreprise connectée (CONCEPTION.md, section 8.2). */
@Path("/documents")
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class DocumentResource {

    @Inject
    DocumentService documents;

    @Inject
    AppConfig config;

    @Context
    SecurityContext securite;

    /**
     * POST /api/documents (multipart/form-data) : champs « typeDocumentId », « fichier » et, selon la cible
     * de la pièce, « camionId » ou « chauffeurId ».
     * PDF, JPEG ou PNG, taille limitée (FRETOPTIM_UPLOAD_MAX_MB). 201 + document EN_ATTENTE.
     */
    @POST
    @RolesAllowed({Role.N_CHARGEUR, Role.N_TRANSPORTEUR})
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    public Response deposer(@FormParam("typeDocumentId") String typeDocumentId,
                            @FormParam("camionId") String camionId,
                            @FormParam("chauffeurId") String chauffeurId,
                            @FormParam("fichier") EntityPart fichier) {
        if (fichier == null) {
            throw ApiException.badRequest("FICHIER_REQUIS", "Le fichier est obligatoire (champ « fichier »).");
        }
        byte[] contenu = LectureLimitee.lire(fichier.getContent(), config.uploadMaxOctets());
        DocumentDto d = documents.deposer(Appelant.id(securite), id(typeDocumentId), id(camionId), id(chauffeurId),
                fichier.getFileName().orElse(null), contenu);
        return Response.status(Response.Status.CREATED).entity(d).build();
    }

    /** GET /api/documents : pièces déposées par mon entreprise (de la plus récente à la plus ancienne). */
    @GET
    @RolesAllowed({Role.N_CHARGEUR, Role.N_TRANSPORTEUR})
    public List<DocumentDto> mesDocuments() {
        return documents.mesDocuments(Appelant.id(securite));
    }

    /** GET /api/documents/{id}/file : téléchargement, réservé à l'entreprise propriétaire et à l'admin. */
    @GET
    @Path("/{id}/file")
    @Produces(MediaType.WILDCARD)
    @RolesAllowed({Role.N_CHARGEUR, Role.N_TRANSPORTEUR, Role.N_ADMIN})
    public Response telecharger(@PathParam("id") long id) {
        DocumentService.Fichier f = documents.fichier(Appelant.id(securite), id);
        return Response.ok(f.chemin().toFile(), f.typeMime())
                .header("Content-Disposition", contentDisposition(f.nomOriginal()))
                .header("X-Content-Type-Options", "nosniff")
                .header("Cache-Control", "no-store")
                .build();
    }

    /** attachment + nom ASCII de secours + nom UTF-8 (RFC 6266 / 5987). */
    static String contentDisposition(String nom) {
        String ascii = nom.replaceAll("[^A-Za-z0-9._ -]", "_");
        String utf8 = URLEncoder.encode(nom, StandardCharsets.UTF_8).replace("+", "%20");
        return "attachment; filename=\"" + ascii + "\"; filename*=UTF-8''" + utf8;
    }

    private static Long id(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(valeur.trim());
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("IDENTIFIANT_INVALIDE", "Identifiant invalide : " + valeur);
        }
    }

}
