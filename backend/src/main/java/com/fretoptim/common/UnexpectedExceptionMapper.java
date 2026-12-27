package com.fretoptim.common;

import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

import java.util.logging.Level;
import java.util.logging.Logger;

/** Toute erreur imprévue : 500 avec un message générique ; le détail reste dans les logs du serveur. */
@Provider
public class UnexpectedExceptionMapper implements ExceptionMapper<Throwable> {

    private static final Logger LOG = Logger.getLogger(UnexpectedExceptionMapper.class.getName());

    @Override
    public Response toResponse(Throwable e) {
        // Une ApiException levée dans un EJB peut arriver enveloppée : on la retrouve.
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof ApiException api) {
                return new ApiExceptionMapper().toResponse(api);
            }
            // Corps JSON du mauvais type (ex. un tableau au lieu d'un objet) : JsonbException enveloppée par RESTEasy.
            if (t instanceof jakarta.json.bind.JsonbException) {
                return new JsonbExceptionMapper().toResponse((jakarta.json.bind.JsonbException) t);
            }
            // Conflit de concurrence : verrou optimiste (@Version), verrou pessimiste, ou contrainte PostgreSQL
            // (23505 unicité, 23P01 exclusion = double réservation d'un camion).
            boolean conflit = t instanceof jakarta.persistence.OptimisticLockException
                    || t instanceof jakarta.persistence.PessimisticLockException
                    || t instanceof jakarta.persistence.LockTimeoutException
                    || (t instanceof java.sql.SQLException sql && ("23505".equals(sql.getSQLState()) || "23P01".equals(sql.getSQLState())));
            if (conflit) {
                LOG.log(Level.INFO, "Conflit de concurrence transformé en 409", e);
                return Response.status(409).type(MediaType.APPLICATION_JSON_TYPE)
                        .entity(new ErrorResponse("CONFLIT", "Opération impossible : une autre opération concurrente l'a rendue invalide. Réessayez.")).build();
            }
        }
        LOG.log(Level.SEVERE, "Erreur interne non prévue", e);
        return Response.status(500)
                .type(MediaType.APPLICATION_JSON_TYPE)
                .entity(new ErrorResponse("ERREUR_INTERNE", "Erreur interne du serveur."))
                .build();
    }
}
