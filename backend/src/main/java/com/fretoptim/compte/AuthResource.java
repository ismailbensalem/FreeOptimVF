package com.fretoptim.compte;

import com.fretoptim.common.RequestValidator;
import com.fretoptim.compte.dto.ConnexionRequest;
import com.fretoptim.compte.dto.ConnexionResponse;
import com.fretoptim.compte.dto.InscriptionRequest;
import com.fretoptim.compte.dto.ProfilDto;
import com.fretoptim.securite.Appelant;
import com.fretoptim.securite.JwtAuthenticationMechanism;
import com.fretoptim.securite.JwtCodec;
import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;

/** Inscription, connexion, déconnexion et profil (CONCEPTION.md, section 8.1). */
@Path("/auth")
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class AuthResource {

    @Inject
    InscriptionService inscriptionService;

    @Inject
    AuthService authService;

    @Inject
    SessionService sessionService;

    @Inject
    RequestValidator validator;

    @Context
    SecurityContext securite;

    @Context
    HttpServletRequest requeteHttp;

    /** POST /api/auth/register : 201 + profil ; entreprise créée au statut EN_ATTENTE. */
    @POST
    @Path("/register")
    @PermitAll
    @Consumes(MediaType.APPLICATION_JSON)
    public Response inscrire(InscriptionRequest requete) {
        ProfilDto profil = inscriptionService.inscrire(validator.valider(requete));
        return Response.status(Response.Status.CREATED).entity(profil).build();
    }

    /** POST /api/auth/login : 200 + jeton, 401 si identifiants incorrects (e-mail insensible à la casse). */
    @POST
    @Path("/login")
    @PermitAll
    @Consumes(MediaType.APPLICATION_JSON)
    public ConnexionResponse connecter(ConnexionRequest requete) {
        return authService.connecter(validator.valider(requete));
    }

    /** POST /api/auth/logout : 204 ; le jeton utilisé est révoqué côté serveur. */
    @POST
    @Path("/logout")
    @RolesAllowed({Role.N_CHARGEUR, Role.N_TRANSPORTEUR, Role.N_ADMIN})
    public Response deconnecter() {
        Object claims = requeteHttp.getAttribute(JwtAuthenticationMechanism.ATTR_CLAIMS);
        if (claims instanceof JwtCodec.Claims c) {
            sessionService.revoquer(c);
        }
        return Response.noContent().build();
    }

    /** GET /api/auth/me : profil et statut de l'entreprise. */
    @GET
    @Path("/me")
    @RolesAllowed({Role.N_CHARGEUR, Role.N_TRANSPORTEUR, Role.N_ADMIN})
    public ProfilDto profil() {
        return authService.profil(Appelant.id(securite));
    }
}
