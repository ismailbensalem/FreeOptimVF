package com.fretoptim.demande;

import jakarta.ejb.Schedule;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.inject.Inject;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Expiration automatique des demandes (D6), toutes les 15 minutes (H11).
 * La vérification est aussi refaite au moment d'accepter une offre (lot des offres).
 */
@Singleton
@Startup
public class ExpirationDemandesTimer {

    private static final Logger LOG = Logger.getLogger(ExpirationDemandesTimer.class.getName());

    @Inject
    DemandeService demandes;

    @Schedule(minute = "*/15", hour = "*", persistent = false, info = "Expiration des demandes de transport")
    void expirer() {
        try {
            demandes.expirerEchues();
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Expiration des demandes impossible", e);
        }
    }
}
