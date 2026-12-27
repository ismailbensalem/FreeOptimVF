package com.fretoptim.compte;

import com.fretoptim.config.AppConfig;
import jakarta.annotation.PostConstruct;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.inject.Inject;

import java.util.logging.Level;
import java.util.logging.Logger;

/** Au démarrage : crée (ou réactive) les comptes ENSIASD en mode démonstration, les désactive sinon. */
@Singleton
@Startup
public class DemoDataInitializer {

    private static final Logger LOG = Logger.getLogger(DemoDataInitializer.class.getName());

    @Inject
    AppConfig config;

    @Inject
    DemoDataService demoDataService;

    @PostConstruct
    void initialiser() {
        try {
            if (config.demoAccounts()) {
                demoDataService.creerOuActiver();
            } else {
                demoDataService.desactiver();
            }
        } catch (RuntimeException e) {
            // Le démarrage de l'application ne doit pas échouer à cause des données de démonstration.
            LOG.log(Level.SEVERE, "Initialisation des comptes de démonstration impossible", e);
        }
    }
}
