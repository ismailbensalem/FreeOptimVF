package com.fretoptim.common;

import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/** Erreurs JAX-RS standard (404 route inconnue, 405, 415, JSON illisible...) au format JSON commun. */
@Provider
public class WebApplicationExceptionMapper implements ExceptionMapper<WebApplicationException> {

    @Override
    public Response toResponse(WebApplicationException e) {
        int status = e.getResponse() != null ? e.getResponse().getStatus() : 500;
        ErrorResponse body = switch (status) {
            case 400 -> new ErrorResponse("REQUETE_INVALIDE", "Requête invalide (JSON mal formé ou paramètre incorrect).");
            case 401 -> new ErrorResponse("NON_AUTHENTIFIE", "Authentification requise.");
            case 403 -> new ErrorResponse("ACCES_INTERDIT", "Accès interdit.");
            case 404 -> new ErrorResponse("INTROUVABLE", "Ressource introuvable.");
            case 405 -> new ErrorResponse("METHODE_NON_AUTORISEE", "Méthode HTTP non autorisée sur cette ressource.");
            case 406, 415 -> new ErrorResponse("FORMAT_NON_SUPPORTE", "Format non supporté : utiliser application/json.");
            default -> new ErrorResponse("ERREUR", "Erreur lors du traitement de la requête.");
        };
        return Response.status(status).type(MediaType.APPLICATION_JSON_TYPE).entity(body).build();
    }
}
