package com.fretoptim.admin;

import com.fretoptim.common.PageDto;
import com.fretoptim.compte.Role;
import com.fretoptim.mission.MissionDtos.EvaluationDto;
import com.fretoptim.mission.MissionDtos.IncidentDto;
import com.fretoptim.mission.MissionDtos.MissionDto;
import com.fretoptim.mission.MissionService;
import com.fretoptim.notification.NotificationService;
import com.fretoptim.offre.OffreDtos.OffreDto;
import com.fretoptim.offre.OffreService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;


/** Supervision par l'administrateur : offres, missions, incidents, évaluations, notifications (CONCEPTION 8.6). */
@Path("/admin/supervision")
@RequestScoped
@RolesAllowed(Role.N_ADMIN)
@Produces(MediaType.APPLICATION_JSON)
public class AdminSupervisionResource {

    @Inject
    OffreService offres;

    @Inject
    MissionService missions;

    @Inject
    NotificationService notifications;

    @GET
    @Path("/offers")
    public PageDto<OffreDto> offres(@QueryParam("page") @DefaultValue("0") int page, @QueryParam("size") @DefaultValue("20") int size) {
        return offres.toutes(page, size);
    }

    @GET
    @Path("/missions")
    public PageDto<MissionDto> missions(@QueryParam("statut") String statut, @QueryParam("page") @DefaultValue("0") int page,
                                        @QueryParam("size") @DefaultValue("20") int size) {
        return missions.toutes(com.fretoptim.mission.MissionResource.statut(statut), page, size);
    }

    @GET
    @Path("/incidents")
    public PageDto<IncidentDto> incidents(@QueryParam("page") @DefaultValue("0") int page, @QueryParam("size") @DefaultValue("20") int size) {
        return missions.tousIncidents(page, size);
    }

    @GET
    @Path("/reviews")
    public PageDto<EvaluationDto> evaluations(@QueryParam("page") @DefaultValue("0") int page, @QueryParam("size") @DefaultValue("20") int size) {
        return missions.toutesEvaluations(page, size);
    }

    /** Notifications e-mail (en mode « log », c'est la preuve qu'elles auraient été envoyées). */
    @GET
    @Path("/notifications")
    public PageDto<NotificationService.NotificationDto> notifications(@QueryParam("page") @DefaultValue("0") int page,
                                                                      @QueryParam("size") @DefaultValue("20") int size) {
        return notifications.lister(page, size);
    }
}
