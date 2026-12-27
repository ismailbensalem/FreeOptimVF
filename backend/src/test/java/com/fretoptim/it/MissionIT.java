package com.fretoptim.it;

import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Missions : cycle de vie, historique, chauffeur (H7), annulation (D7/H2), incidents, évaluation (RM6). */
class MissionIT {

    static String admin, chargeur, transporteur;

    @BeforeAll
    static void preparer() {
        Scenario.preparer();
        admin = Scenario.admin;
        chargeur = Scenario.chargeur;
        transporteur = Scenario.transporteur;
    }

    static Api.Reponse statut(String jeton, long mission, String statut) {
        return Api.post("/missions/" + mission + "/status", jeton, "{\"statut\":\"" + statut + "\",\"commentaire\":\"RAS\"}");
    }

    static Api.Reponse affecter(String jeton, long mission, long chauffeur) {
        return Api.put("/missions/" + mission + "/driver", jeton, "{\"chauffeurId\":" + chauffeur + "}");
    }

    @Test
    void cycleCompletJusquALEvaluation() {
        long[] m = Scenario.missionAcceptee(chargeur, transporteur);
        long id = m[0];

        // RM6 : pas d'évaluation avant la livraison
        assertEquals("EVALUATION_PREMATUREE", Api.post("/missions/" + id + "/review", chargeur, "{\"note\":5}").json().getString("code"));

        // H7 : chauffeur obligatoire et vérifié
        assertEquals("CHAUFFEUR_REQUIS", statut(transporteur, id, "CHARGEE").json().getString("code"));
        long nonVerifie = Api.post("/drivers", transporteur, FlotteIT.chauffeurJson("NV" + Api.suffixeUnique(), Scenario.J.plusYears(1)))
                .json().getJsonNumber("id").longValue();
        assertEquals("CHAUFFEUR_NON_VALIDE", affecter(transporteur, id, nonVerifie).json().getString("code"));
        Api.Reponse affecte = affecter(transporteur, id, Scenario.chauffeurValide(transporteur));
        assertEquals(200, affecte.status(), affecte.corps());

        // transitions : pas de saut, bon rôle uniquement
        assertEquals(409, statut(transporteur, id, "LIVREE").status());
        assertEquals(403, statut(chargeur, id, "CHARGEE").status());
        assertEquals(200, statut(transporteur, id, "CHARGEE").status());
        assertEquals(200, statut(transporteur, id, "EN_TRANSIT").status());
        assertEquals(409, statut(transporteur, id, "CHARGEE").status(), "pas de retour en arrière");
        assertEquals(200, statut(transporteur, id, "LIVREE").status());
        assertEquals(403, statut(transporteur, id, "CLOTUREE").status(), "la clôture appartient au chargeur (H3)");

        // RM6 : note de 1 à 5, par le chargeur, une seule fois
        assertEquals(400, Api.post("/missions/" + id + "/review", chargeur, "{\"note\":6}").status());
        assertEquals(400, Api.post("/missions/" + id + "/review", chargeur, "{\"note\":0}").status());
        assertEquals(403, Api.post("/missions/" + id + "/review", transporteur, "{\"note\":5}").status());
        Api.Reponse ev = Api.post("/missions/" + id + "/review", chargeur, "{\"note\":5,\"commentaire\":\"Livraison parfaite\"}");
        assertEquals(201, ev.status(), ev.corps());
        assertEquals("EVALUATION_DEJA_FAITE", Api.post("/missions/" + id + "/review", chargeur, "{\"note\":4}").json().getString("code"));

        assertEquals(200, statut(chargeur, id, "CLOTUREE").status());
        assertEquals("CLOTUREE", Api.get("/transport-requests/" + m[2], chargeur).json().getString("statut"));

        JsonArray historique = OffreIT.tableau(Api.get("/missions/" + id + "/history", transporteur));
        assertEquals(5, historique.size());
        String[] attendus = {"ATTRIBUEE", "CHARGEE", "EN_TRANSIT", "LIVREE", "CLOTUREE"};
        for (int i = 0; i < attendus.length; i++) {
            assertEquals(attendus[i], historique.getJsonObject(i).getString("statutApres"));
        }
        JsonObject detail = Api.get("/missions/" + id, chargeur).json();
        assertEquals(5, detail.getJsonObject("evaluation").getInt("note"));
        assertTrue(Api.get("/reviews/mine", transporteur).corps().contains("Livraison parfaite"), "évaluation reçue");
        assertTrue(Api.get("/reviews/mine", chargeur).corps().contains("Livraison parfaite"), "évaluation donnée");
    }

    @Test
    void annulationAvantChargementLibereLeCamion() {
        long[] m = Scenario.missionAcceptee(chargeur, transporteur);
        Api.Reponse r = Api.post("/transport-requests/" + m[2] + "/cancel", chargeur, null);
        assertEquals(200, r.status(), r.corps());
        assertEquals("ANNULEE", r.json().getString("statut"));
        assertEquals("ANNULEE", Api.get("/missions/" + m[0], chargeur).json().getString("statut"));

        // le camion est libre à nouveau sur la même période
        long d2 = Scenario.demande(chargeur, 2);
        long o2 = Scenario.offre(transporteur, d2, m[1], 4000);
        assertEquals(201, Api.post("/offers/" + o2 + "/accept", chargeur, null).status());
    }

    @Test
    void annulationImpossibleApresChargement() {
        long[] m = Scenario.missionAcceptee(chargeur, transporteur);
        affecter(transporteur, m[0], Scenario.chauffeurValide(transporteur));
        assertEquals(200, statut(transporteur, m[0], "CHARGEE").status());
        Api.Reponse r = Api.post("/transport-requests/" + m[2] + "/cancel", chargeur, null);
        assertEquals(409, r.status());
        assertEquals("ANNULATION_IMPOSSIBLE", r.json().getString("code"));
    }

    @Test
    void accesEntreEntreprises() {
        long[] m = Scenario.missionAcceptee(chargeur, transporteur);
        String autreChargeur = Scenario.chargeurValide();
        String autreTransporteur = Scenario.transporteurValide();
        assertEquals(404, Api.get("/missions/" + m[0], autreChargeur).status());
        assertEquals(404, Api.get("/missions/" + m[0], autreTransporteur).status());
        assertEquals(404, statut(autreTransporteur, m[0], "CHARGEE").status());
        assertEquals(404, Api.get("/missions/" + m[0] + "/history", autreChargeur).status());
        assertEquals(200, Api.get("/missions/" + m[0], admin).status());
        assertTrue(Api.get("/admin/supervision/missions?size=100", admin).corps().contains("\"id\":" + m[0] + ","));
        assertEquals(403, Api.get("/admin/supervision/missions", chargeur).status());
    }

    @Test
    void incidentsDeclaresSansResponsable() {
        long[] m = Scenario.missionAcceptee(chargeur, transporteur);
        String corps = Json.createObjectBuilder().add("description", "Retard dû à un contrôle routier")
                .add("dateHeureIncident", Instant.now().toString()).build().toString();
        Api.Reponse r = Api.post("/missions/" + m[0] + "/incidents", transporteur, corps);
        assertEquals(201, r.status(), r.corps());
        assertTrue(Api.get("/missions/" + m[0] + "/incidents", chargeur).corps().contains("contrôle routier"));
        assertTrue(Api.get("/admin/supervision/incidents?size=100", admin).corps().contains("contrôle routier"));
        assertEquals(403, Api.post("/missions/" + m[0] + "/incidents", admin, corps).status());
        assertEquals(400, Api.post("/missions/" + m[0] + "/incidents", chargeur, "{\"description\":\"\"}").status());
        assertTrue(Api.get("/missions/" + m[0], chargeur).json().getJsonNumber("nombreIncidents").longValue() >= 1);
    }
}
