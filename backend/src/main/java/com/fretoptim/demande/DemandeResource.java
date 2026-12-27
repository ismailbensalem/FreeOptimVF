package com.fretoptim.demande;

import com.fretoptim.common.ApiException;
import com.fretoptim.common.PageDto;
import com.fretoptim.common.RequestValidator;
import com.fretoptim.compte.Role;
import com.fretoptim.demande.DemandeDtos.DemandeDto;
import com.fretoptim.demande.DemandeDtos.DemandeRequest;
import com.fretoptim.matching.MatchingService;
import com.fretoptim.offre.OffreDtos;
import com.fretoptim.offre.OffreService;
import com.fretoptim.securite.Appelant;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DefaultValue;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

/** Demandes de transport du chargeur connecté (CONCEPTION.md, section 8.4). */
@Path("/transport-requests")
@RequestScoped
@RolesAllowed(Role.N_CHARGEUR)
@Produces(MediaType.APPLICATION_JSON)
public class DemandeResource {

    @Inject
    DemandeService service;

    @Inject
    RequestValidator validator;

    @Inject
    MatchingService matching;

    @Inject
    OffreService offres;

    @Context
    SecurityContext securite;

    /** POST /api/transport-requests : 201, 403 ENTREPRISE_NON_VALIDEE (RM1). */
    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    public Response publier(DemandeRequest r) {
        DemandeDto d = service.publier(Appelant.id(securite), validator.valider(r));
        return Response.status(Response.Status.CREATED).entity(d).build();
    }

    @GET
    public PageDto<DemandeDto> mesDemandes(@QueryParam("statut") String statut,
                                           @QueryParam("page") @DefaultValue("0") int page,
                                           @QueryParam("size") @DefaultValue("20") int size) {
        return service.mesDemandes(Appelant.id(securite), statut(statut), page, size);
    }

    /**
     * GET /api/transport-requests/compatible?villeDepartId=&dateChargement=&typeCamionId=&poidsMaxKg= (transporteur) :
     * demandes publiées pour lesquelles au moins un de ses camions est compatible (matching expliqué).
     */
    @GET
    @Path("/compatible")
    @RolesAllowed(Role.N_TRANSPORTEUR)
    public List<MatchingService.DemandeCompatibleDto> compatibles(@QueryParam("villeDepartId") Long villeDepartId,
                                                                  @QueryParam("dateChargement") String date,
                                                                  @QueryParam("typeCamionId") Long typeCamionId,
                                                                  @QueryParam("poidsMaxKg") BigDecimal poidsMaxKg) {
        LocalDate dateChargement = null;
        if (date != null && !date.isBlank()) {
            try {
                dateChargement = LocalDate.parse(date.trim());
            } catch (DateTimeParseException e) {
                throw ApiException.badRequest("DATE_INVALIDE", "Date invalide : format attendu AAAA-MM-JJ.");
            }
        }
        return matching.demandesCompatibles(Appelant.id(securite), villeDepartId, dateChargement, typeCamionId, poidsMaxKg);
    }

    @GET
    @Path("/{id:[0-9]+}")
    public DemandeDto detail(@PathParam("id") long id) {
        return service.maDemande(Appelant.id(securite), id);
    }

    /** POST /api/transport-requests/{id}/offers : offre d'un transporteur validé (RM1, RM2). */
    @POST
    @Path("/{id:[0-9]+}/offers")
    @RolesAllowed(Role.N_TRANSPORTEUR)
    @Consumes(MediaType.APPLICATION_JSON)
    public Response proposer(@PathParam("id") long id, OffreDtos.OffreRequest r) {
        return Response.status(Response.Status.CREATED).entity(offres.proposer(Appelant.id(securite), id, validator.valider(r))).build();
    }

    /** GET /api/transport-requests/{id}/offers : offres reçues (chargeur propriétaire, admin), triées par prix. */
    @GET
    @Path("/{id:[0-9]+}/offers")
    @RolesAllowed({Role.N_CHARGEUR, Role.N_ADMIN})
    public List<OffreDtos.OffreDto> offresRecues(@PathParam("id") long id) {
        return offres.offresDeDemande(Appelant.id(securite), id);
    }

    @PUT
    @Path("/{id:[0-9]+}")
    @Consumes(MediaType.APPLICATION_JSON)
    public DemandeDto modifier(@PathParam("id") long id, DemandeRequest r) {
        return service.modifier(Appelant.id(securite), id, validator.valider(r));
    }

    /** POST /api/transport-requests/{id}/cancel : annulation (D7), 409 si elle n'est plus possible. */
    @POST
    @Path("/{id:[0-9]+}/cancel")
    public DemandeDto annuler(@PathParam("id") long id) {
        return service.annuler(Appelant.id(securite), id);
    }

    static StatutDemande statut(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        try {
            return StatutDemande.valueOf(valeur.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("STATUT_INCONNU", "Statut inconnu : PUBLIEE, ATTRIBUEE, EXPIREE, ANNULEE ou CLOTUREE.");
        }
    }
}
