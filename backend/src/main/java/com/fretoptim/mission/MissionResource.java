package com.fretoptim.mission;

import com.fretoptim.common.ApiException;
import com.fretoptim.common.RequestValidator;
import com.fretoptim.compte.Role;
import com.fretoptim.mission.MissionDtos.AffectationRequest;
import com.fretoptim.mission.MissionDtos.ChangementStatutRequest;
import com.fretoptim.mission.MissionDtos.EvaluationDto;
import com.fretoptim.mission.MissionDtos.EvaluationRequest;
import com.fretoptim.mission.MissionDtos.HistoriqueDto;
import com.fretoptim.mission.MissionDtos.IncidentDto;
import com.fretoptim.mission.MissionDtos.IncidentRequest;
import com.fretoptim.mission.MissionDtos.MissionDto;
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
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;

import java.util.List;
import java.util.Locale;

/** Missions (CONCEPTION 8.5) : visibles par le chargeur et le transporteur concernés, et par l'admin. */
@Path("/missions")
@RequestScoped
@RolesAllowed({Role.N_CHARGEUR, Role.N_TRANSPORTEUR, Role.N_ADMIN})
@Produces(MediaType.APPLICATION_JSON)
public class MissionResource {

    @Inject
    MissionService service;

    @Inject
    RequestValidator validator;

    @Context
    SecurityContext securite;

    @GET
    @RolesAllowed({Role.N_CHARGEUR, Role.N_TRANSPORTEUR})
    public List<MissionDto> mesMissions(@QueryParam("statut") String statut) {
        return service.mesMissions(moi(), statut(statut));
    }

    @GET
    @Path("/{id}")
    public MissionDto detail(@PathParam("id") long id) {
        return service.mission(moi(), id);
    }

    @GET
    @Path("/{id}/history")
    public List<HistoriqueDto> historique(@PathParam("id") long id) {
        return service.historique(moi(), id);
    }

    @PUT
    @Path("/{id}/driver")
    @RolesAllowed(Role.N_TRANSPORTEUR)
    @Consumes(MediaType.APPLICATION_JSON)
    public MissionDto affecter(@PathParam("id") long id, AffectationRequest r) {
        return service.affecterChauffeur(moi(), id, validator.valider(r).chauffeurId());
    }

    /** POST /api/missions/{id}/status {"statut": "CHARGEE", "commentaire": "..."} */
    @POST
    @Path("/{id}/status")
    @RolesAllowed({Role.N_CHARGEUR, Role.N_TRANSPORTEUR})
    @Consumes(MediaType.APPLICATION_JSON)
    public MissionDto changerStatut(@PathParam("id") long id, ChangementStatutRequest r) {
        ChangementStatutRequest v = validator.valider(r);
        return service.changerStatut(moi(), id, v.statut(), v.commentaire());
    }

    @GET
    @Path("/{id}/incidents")
    public List<IncidentDto> incidents(@PathParam("id") long id) {
        return service.incidents(moi(), id);
    }

    @POST
    @Path("/{id}/incidents")
    @RolesAllowed({Role.N_CHARGEUR, Role.N_TRANSPORTEUR})
    @Consumes(MediaType.APPLICATION_JSON)
    public Response declarerIncident(@PathParam("id") long id, IncidentRequest r) {
        IncidentRequest v = validator.valider(r);
        return Response.status(Response.Status.CREATED).entity(service.declarerIncident(moi(), id, v.description(), v.dateHeureIncident())).build();
    }

    /** POST /api/missions/{id}/review {"note": 1..5, "commentaire": "..."} : RM6. */
    @POST
    @Path("/{id}/review")
    @RolesAllowed(Role.N_CHARGEUR)
    @Consumes(MediaType.APPLICATION_JSON)
    public Response evaluer(@PathParam("id") long id, EvaluationRequest r) {
        EvaluationRequest v = validator.valider(r);
        return Response.status(Response.Status.CREATED).entity(service.evaluer(moi(), id, v.note(), v.commentaire())).build();
    }

    private long moi() {
        return Appelant.id(securite);
    }

    public static StatutMission statut(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        try {
            return StatutMission.valueOf(valeur.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("STATUT_INCONNU", "Statut de mission inconnu.");
        }
    }

    /** GET /api/reviews/mine : chargeur → évaluations données ; transporteur → évaluations reçues. */
    @Path("/reviews")
    @RequestScoped
    @RolesAllowed({Role.N_CHARGEUR, Role.N_TRANSPORTEUR})
    @Produces(MediaType.APPLICATION_JSON)
    public static class EvaluationResource {

        @Inject
        MissionService service;

        @Context
        SecurityContext securite;

        @GET
        @Path("/mine")
        public List<EvaluationDto> mesEvaluations() {
            return service.mesEvaluations(Appelant.id(securite));
        }
    }
}
