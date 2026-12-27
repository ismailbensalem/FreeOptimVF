package com.fretoptim.securite;

import com.fretoptim.compte.Role;
import com.fretoptim.compte.SessionService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.security.enterprise.AuthenticationStatus;
import jakarta.security.enterprise.authentication.mechanism.http.HttpAuthenticationMechanism;
import jakarta.security.enterprise.authentication.mechanism.http.HttpMessageContext;
import jakarta.security.enterprise.CallerPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.util.Optional;
import java.util.Set;

/**
 * Mécanisme d'authentification Jakarta Security : lit "Authorization: Bearer <jeton>".
 * Jeton valide + session active → l'appelant est connecté avec son rôle (lu en base).
 * Sinon → appel anonyme ; les endpoints protégés répondent alors 401 (AuthorizationFilter).
 */
@ApplicationScoped
public class JwtAuthenticationMechanism implements HttpAuthenticationMechanism {

    /** Attribut de requête contenant les claims vérifiés (utilisé par la déconnexion). */
    public static final String ATTR_CLAIMS = "fretoptim.jwt.claims";
    private static final String PREFIXE = "Bearer ";

    @Inject
    JwtService jwtService;

    @Inject
    SessionService sessionService;

    @Override
    public AuthenticationStatus validateRequest(HttpServletRequest request, HttpServletResponse response,
                                                HttpMessageContext context) {
        String entete = request.getHeader("Authorization");
        if (entete == null || !entete.regionMatches(true, 0, PREFIXE, 0, PREFIXE.length())) {
            return context.doNothing();
        }
        Optional<JwtCodec.Claims> claims = jwtService.verifier(entete.substring(PREFIXE.length()).trim());
        if (claims.isEmpty()) {
            return context.doNothing();
        }
        // Compte toujours actif, jeton non révoqué, rôle actuel en base.
        Optional<Role> role = sessionService.roleSiSessionValide(claims.get());
        if (role.isEmpty()) {
            return context.doNothing();
        }
        request.setAttribute(ATTR_CLAIMS, claims.get());
        return context.notifyContainerAboutLogin(
                new CallerPrincipal(String.valueOf(claims.get().userId())), Set.of(role.get().name()));
    }
}
