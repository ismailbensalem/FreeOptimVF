package com.fretoptim.it;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Lot E : un échec d'e-mail ne bloque jamais l'opération métier.
 * Exécuté seulement avec scripts\run-integration-tests.ps1 -SmtpEnPanne (serveur SMTP injoignable).
 */
class NotificationEchecIT {

    @Test
    void lOperationReussitMemeSiLEmailEchoue() throws Exception {
        Assumptions.assumeTrue("smtp".equalsIgnoreCase(System.getenv("FRETOPTIM_MAIL_MODE")),
                "test réservé au mode -SmtpEnPanne");
        Scenario.preparer();
        long d = Scenario.demande(Scenario.chargeur, 2);
        Api.Reponse offre = Scenario.offrir(Scenario.transporteur, d, Scenario.camionDisponible(Scenario.transporteur), 4200);
        assertEquals(201, offre.status(), "l'offre est enregistrée malgré l'échec de l'e-mail : " + offre.corps());

        boolean echecTrace = false;
        for (int i = 0; i < 40 && !echecTrace; i++) {
            echecTrace = Api.get("/admin/supervision/notifications?size=20", Scenario.admin).corps().contains("\"statut\":\"ECHEC\"");
            if (!echecTrace) {
                Thread.sleep(500);
            }
        }
        assertTrue(echecTrace, "l'échec d'envoi doit être tracé (statut ECHEC)");
        assertEquals(1, OffreIT.tableau(Api.get("/transport-requests/" + d + "/offers", Scenario.chargeur)).size(),
                "l'offre est bien visible par le chargeur");
    }
}
