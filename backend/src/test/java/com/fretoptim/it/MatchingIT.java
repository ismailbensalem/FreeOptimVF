package com.fretoptim.it;

import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;
import jakarta.json.JsonValue;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Matching par règles, expliqué, contre l'application déployée (scénario tomates Agadir → Casablanca). */
class MatchingIT {

    static final LocalDate J = DemandeIT.AUJOURDHUI;
    static String admin, chargeur, transporteur, autreTransporteur;
    static long frigo, plateauCamion, demande;

    @BeforeAll
    static void preparer() {
        DemandeIT.preparer();
        FlotteIT.preparer();
        admin = DemandeIT.admin;
        chargeur = DemandeIT.chargeur;
        transporteur = FlotteIT.transporteur;
        autreTransporteur = FlotteIT.autreTransporteur;
        Api.neutraliserPiecesObligatoires(admin, "CAMION");

        frigo = FlotteIT.creerCamion(transporteur, "20000");
        assertEquals(201, Api.post("/availabilities", transporteur,
                FlotteIT.dispo(frigo, J, J.plusDays(5), 20000).build().toString()).status());
        plateauCamion = creerPlateau();
        assertEquals(201, Api.post("/availabilities", transporteur,
                FlotteIT.dispo(plateauCamion, J, J.plusDays(5), 20000).build().toString()).status());
        demande = DemandeIT.publier(chargeur);
    }

    static long creerPlateau() {
        return creerPlateauPour(transporteur);
    }

    static long creerPlateauPour(String jeton) {
        Api.Reponse r = Api.post("/trucks", jeton, FlotteIT.camionJson(FlotteIT.immatriculationUnique(), "20000")
                .replace("\"typeCamionId\":" + FlotteIT.frigorifique, "\"typeCamionId\":" + DemandeIT.plateau));
        assertEquals(201, r.status(), r.corps());
        return r.json().getJsonNumber("id").longValue();
    }

    static JsonObject evaluation(JsonObject resultat, long camion) {
        return resultat.getJsonArray("evaluations").stream().map(JsonValue::asJsonObject)
                .filter(e -> e.getJsonNumber("camionId").longValue() == camion).findFirst()
                .orElseThrow(() -> new AssertionError("camion " + camion + " absent du résultat"));
    }

    static JsonObject critere(JsonObject evaluation, String code) {
        return evaluation.getJsonArray("criteres").stream().map(JsonValue::asJsonObject)
                .filter(c -> c.getString("code").equals(code)).findFirst().orElseThrow();
    }

    @Test
    void camionFrigorifiqueCompatibleAvecLesRaisons() {
        Api.Reponse r = Api.get("/matching/requests/" + demande, transporteur);
        assertEquals(200, r.status(), r.corps());
        JsonObject e = evaluation(r.json(), frigo);
        assertTrue(e.getBoolean("compatible"), e.toString());
        assertEquals(6, e.getJsonArray("criteres").size());
        assertTrue(e.getJsonArray("criteres").stream().allMatch(c -> c.asJsonObject().getBoolean("ok")));
        assertTrue(critere(e, "C2").getString("detail").contains("12000 kg"));
    }

    @Test
    void camionPlateauExcluAvecLeMotif() {
        JsonObject e = evaluation(Api.get("/matching/requests/" + demande, transporteur).json(), plateauCamion);
        assertFalse(e.getBoolean("compatible"));
        assertFalse(critere(e, "C1").getBoolean("ok"));
        assertTrue(critere(e, "C1").getString("detail").contains("n'est pas compatible"));
        assertTrue(critere(e, "C2").getBoolean("ok"), "les autres critères restent évalués");
    }

    @Test
    void demandesCompatiblesDuTransporteur() {
        Api.Reponse r = Api.get("/transport-requests/compatible", transporteur);
        assertEquals(200, r.status(), r.corps());
        JsonObject trouvee = tableau(r).stream().map(JsonValue::asJsonObject)
                .filter(x -> x.getJsonObject("demande").getJsonNumber("id").longValue() == demande).findFirst()
                .orElseThrow(() -> new AssertionError("demande compatible absente"));
        assertTrue(trouvee.getJsonArray("camionsCompatibles").stream()
                .anyMatch(c -> c.asJsonObject().getJsonNumber("camionId").longValue() == frigo));
        assertFalse(trouvee.getJsonArray("camionsCompatibles").stream()
                .anyMatch(c -> c.asJsonObject().getJsonNumber("camionId").longValue() == plateauCamion));

        // filtres : autre ville de départ, poids maximal trop faible
        assertFalse(contient(Api.get("/transport-requests/compatible?villeDepartId=" + DemandeIT.casablanca, transporteur), demande));
        assertFalse(contient(Api.get("/transport-requests/compatible?poidsMaxKg=5000", transporteur), demande));
        assertTrue(contient(Api.get("/transport-requests/compatible?dateChargement=" + J.plusDays(2), transporteur), demande));

        // un transporteur sans camion compatible ne la voit pas
        assertFalse(contient(Api.get("/transport-requests/compatible", autreTransporteur), demande));
    }

    @Test
    void droitsSurLeMatching() {
        assertEquals(403, Api.get("/matching/requests/" + demande, chargeur).status());
        assertEquals(401, Api.get("/matching/requests/" + demande, null).status());
        assertEquals(403, Api.get("/transport-requests/compatible", chargeur).status());

        Api.Reponse adminVue = Api.get("/matching/requests/" + demande, admin);
        assertEquals(200, adminVue.status());
        evaluation(adminVue.json(), frigo); // l'admin voit tous les camions
        // un autre transporteur ne voit que ses propres camions
        assertTrue(Api.get("/matching/requests/" + demande, autreTransporteur).json().getJsonArray("evaluations").stream()
                .noneMatch(e -> e.asJsonObject().getJsonNumber("camionId").longValue() == frigo));
    }

    @Test
    void demandeAnnuleeNonProposee() {
        long annulee = DemandeIT.publier(chargeur);
        assertEquals(200, Api.post("/transport-requests/" + annulee + "/cancel", chargeur, null).status());
        assertEquals(404, Api.get("/matching/requests/" + annulee, transporteur).status());
        assertFalse(contient(Api.get("/transport-requests/compatible", transporteur), annulee));
        assertEquals(200, Api.get("/matching/requests/" + annulee, admin).status(), "l'admin garde la vue complète");
    }

    static JsonArray tableau(Api.Reponse r) {
        try (JsonReader reader = Json.createReader(new StringReader(r.corps()))) {
            return reader.readArray();
        }
    }

    static boolean contient(Api.Reponse r, long demandeId) {
        assertEquals(200, r.status(), r.corps());
        return tableau(r).stream().anyMatch(x -> x.asJsonObject().getJsonObject("demande").getJsonNumber("id").longValue() == demandeId);
    }
}
