package com.fretoptim.it;

import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;
import jakarta.json.JsonValue;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Offres et acceptation : RM1 à RM4, transaction unique, 409 en cas de conflit, concurrence. */
class OffreIT {

    static String admin, chargeur, transporteur, transporteur2;

    @BeforeAll
    static void preparer() {
        Scenario.preparer();
        admin = Scenario.admin;
        chargeur = Scenario.chargeur;
        transporteur = Scenario.transporteur;
        transporteur2 = Scenario.transporteurValide();
    }

    static JsonArray tableau(Api.Reponse r) {
        assertEquals(200, r.status(), r.corps());
        try (JsonReader reader = Json.createReader(new StringReader(r.corps()))) {
            return reader.readArray();
        }
    }

    static JsonObject offreDans(JsonArray offres, long id) {
        return offres.stream().map(JsonValue::asJsonObject).filter(o -> o.getJsonNumber("id").longValue() == id)
                .findFirst().orElseThrow(() -> new AssertionError("offre " + id + " absente"));
    }

    @Test
    void envoiEtComparaisonDesOffres() {
        long d = Scenario.demande(chargeur, 2);
        long a = Scenario.offre(transporteur, d, Scenario.camionDisponible(transporteur), 5000);
        long b = Scenario.offre(transporteur2, d, Scenario.camionDisponible(transporteur2), 4200);

        JsonArray recues = tableau(Api.get("/transport-requests/" + d + "/offers", chargeur));
        assertEquals(2, recues.size());
        assertEquals(b, recues.getJsonObject(0).getJsonNumber("id").longValue(), "triées par prix croissant pour comparer");
        JsonObject oa = offreDans(recues, a);
        assertEquals("EN_ATTENTE", oa.getString("statut"));
        assertTrue(oa.containsKey("immatriculation") && oa.containsKey("dateProposition") && oa.containsKey("commentaire"));

        assertTrue(Api.get("/offers/mine", transporteur).corps().contains("\"id\":" + a + ","));
        assertFalse(Api.get("/offers/mine", transporteur2).corps().contains("\"id\":" + a + ","));

        // H14 : une seule offre en attente par transporteur et par demande
        Api.Reponse doublon = Scenario.offrir(transporteur, d, Scenario.camionDisponible(transporteur), 4000);
        assertEquals(409, doublon.status());
        assertEquals("OFFRE_DEJA_ENVOYEE", doublon.json().getString("code"));

        // H16 : une demande qui a reçu des offres n'est plus modifiable
        Api.Reponse modif = Api.put("/transport-requests/" + d, chargeur, DemandeIT.tomates(Scenario.J.plusDays(2)).build().toString());
        assertEquals(409, modif.status());
        assertEquals("DEMANDE_AVEC_OFFRES", modif.json().getString("code"));
    }

    @Test
    void rm1TransporteurNonValideNePeutPasOffrir() {
        String nonValide = FlotteIT.autreTransporteur;
        long camion = FlotteIT.creerCamion(nonValide, "20000");
        Api.Reponse r = Scenario.offrir(nonValide, Scenario.demande(chargeur, 2), camion, 3000);
        assertEquals(403, r.status(), r.corps());
        assertEquals("ENTREPRISE_NON_VALIDEE", r.json().getString("code"));
    }

    @Test
    void rm2CamionIncompatibleRefuseAvecLesMotifs() {
        long plateau = MatchingIT.creerPlateauPour(transporteur);
        Api.Reponse r = Scenario.offrir(transporteur, Scenario.demande(chargeur, 2), plateau, 3000);
        assertEquals(409, r.status());
        assertEquals("CAMION_INCOMPATIBLE", r.json().getString("code"));
        assertTrue(r.json().getJsonArray("details").toString().contains("C1"));
    }

    @Test
    void offresInterdites() {
        long d = Scenario.demande(chargeur, 2);
        long camionAutre = Scenario.camionDisponible(transporteur2);
        assertEquals(404, Scenario.offrir(transporteur, d, camionAutre, 3000).status(), "camion d'une autre entreprise");
        assertEquals(403, Scenario.offrir(chargeur, d, camionAutre, 3000).status());
        assertEquals(401, Scenario.offrir(null, d, camionAutre, 3000).status());
        Api.Reponse prix = Api.post("/transport-requests/" + d + "/offers", transporteur, "{\"camionId\":1,\"prix\":-5}");
        assertEquals(400, prix.status());

        assertEquals(200, Api.post("/transport-requests/" + d + "/cancel", chargeur, null).status());
        Api.Reponse fermee = Scenario.offrir(transporteur, d, Scenario.camionDisponible(transporteur), 3000);
        assertEquals("DEMANDE_FERMEE", fermee.json().getString("code"));
    }

    @Test
    void rm4AcceptationAtomique() {
        long d = Scenario.demande(chargeur, 2);
        long a = Scenario.offre(transporteur, d, Scenario.camionDisponible(transporteur), 5000);
        long b = Scenario.offre(transporteur2, d, Scenario.camionDisponible(transporteur2), 4800);

        assertEquals(403, Api.post("/offers/" + a + "/accept", transporteur, null).status());
        assertEquals(404, Api.post("/offers/" + a + "/accept", Scenario.chargeurValide(), null).status(), "chargeur d'une autre entreprise");

        Api.Reponse r = Api.post("/offers/" + a + "/accept", chargeur, null);
        assertEquals(201, r.status(), r.corps());
        assertEquals("ATTRIBUEE", r.json().getString("statut"));
        long mission = r.json().getJsonNumber("missionId").longValue();

        JsonArray offres = tableau(Api.get("/transport-requests/" + d + "/offers", chargeur));
        assertEquals("ACCEPTEE", offreDans(offres, a).getString("statut"));
        assertEquals(mission, offreDans(offres, a).getJsonNumber("missionId").longValue());
        assertEquals("NON_RETENUE", offreDans(offres, b).getString("statut"), "RM4 : les autres offres sont écartées");
        assertEquals("ATTRIBUEE", Api.get("/transport-requests/" + d, chargeur).json().getString("statut"));

        Api.Reponse seconde = Api.post("/offers/" + b + "/accept", chargeur, null);
        assertEquals(409, seconde.status(), "une seule offre acceptée par demande");
        assertEquals(409, Api.post("/offers/" + a + "/accept", chargeur, null).status());

        assertTrue(Api.get("/admin/audit?size=50", admin).corps().contains("ACCEPTATION_OFFRE"));
        assertEquals(200, Api.get("/missions/" + mission, chargeur).status());
    }

    @Test
    void rm3CamionDejaReserveSurUnePeriodeQuiChevauche() {
        long camion = Scenario.camionDisponible(transporteur);
        long d1 = Scenario.demande(chargeur, 3);
        long d2 = Scenario.demande(chargeur, 4);   // J+4..J+5 touche J+3..J+4 (bornes incluses)
        long o1 = Scenario.offre(transporteur, d1, camion, 4000);
        long o2 = Scenario.offre(transporteur, d2, camion, 4000);
        assertEquals(201, Api.post("/offers/" + o1 + "/accept", chargeur, null).status());

        Api.Reponse r = Api.post("/offers/" + o2 + "/accept", chargeur, null);
        assertEquals(409, r.status(), r.corps());
        assertEquals("CAMION_DEJA_RESERVE", r.json().getString("code"));

        // le matching l'explique désormais (critère C5)
        JsonObject eval = MatchingIT.evaluation(Api.get("/matching/requests/" + d2, transporteur).json(), camion);
        assertFalse(MatchingIT.critere(eval, "C5").getBoolean("ok"));
    }

    /** Test de concurrence (cahier 11.2) : deux acceptations simultanées qui réservent le même camion. */
    @Test
    void deuxAcceptationsSimultaneesPourLeMemeCamion() throws Exception {
        for (int essai = 0; essai < 3; essai++) {
            long camion = Scenario.camionDisponible(transporteur);
            String chargeurB = Scenario.chargeurValide();
            long d1 = Scenario.demande(chargeur, 6);
            long d2 = Scenario.demande(chargeurB, 6);
            long o1 = Scenario.offre(transporteur, d1, camion, 4000);
            long o2 = Scenario.offre(transporteur, d2, camion, 4100);

            List<Integer> statuts = simultanement(
                    () -> Api.post("/offers/" + o1 + "/accept", chargeur, null).status(),
                    () -> Api.post("/offers/" + o2 + "/accept", chargeurB, null).status());
            assertEquals(1, statuts.stream().filter(s -> s == 201).count(), "exactement une acceptation réussit : " + statuts);
            assertEquals(1, statuts.stream().filter(s -> s == 409).count(), "l'autre reçoit 409 : " + statuts);
        }
    }

    /** Double clic : la même offre acceptée deux fois en même temps → une seule mission. */
    @Test
    void doubleClicSurLaMemeOffre() throws Exception {
        long d = Scenario.demande(chargeur, 2);
        long o = Scenario.offre(transporteur, d, Scenario.camionDisponible(transporteur), 4000);
        List<Integer> statuts = simultanement(
                () -> Api.post("/offers/" + o + "/accept", chargeur, null).status(),
                () -> Api.post("/offers/" + o + "/accept", chargeur, null).status());
        assertEquals(1, statuts.stream().filter(s -> s == 201).count(), statuts.toString());
        assertEquals(1, statuts.stream().filter(s -> s == 409).count(), statuts.toString());
    }

    @Test
    void notificationsJournaliseesEnModeLocal() throws Exception {
        long d = Scenario.demande(chargeur, 2);
        Scenario.offre(transporteur, d, Scenario.camionDisponible(transporteur), 3900);
        boolean trouvee = false;
        for (int i = 0; i < 20 && !trouvee; i++) {
            trouvee = Api.get("/admin/supervision/notifications?size=50", admin).corps().contains("Nouvelle offre pour votre demande");
            if (!trouvee) {
                Thread.sleep(250);
            }
        }
        assertTrue(trouvee, "la notification « nouvelle offre » doit être journalisée (mode log, sans envoi réel)");
        assertTrue(Api.get("/admin/supervision/notifications?size=50", admin).corps().contains("JOURNALISEE"));
        assertEquals(403, Api.get("/admin/supervision/notifications", chargeur).status());
    }

    @SafeVarargs
    static List<Integer> simultanement(Callable<Integer>... appels) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(appels.length);
        CountDownLatch depart = new CountDownLatch(1);
        try {
            List<Future<Integer>> futurs = new ArrayList<>();
            for (Callable<Integer> appel : appels) {
                futurs.add(pool.submit(() -> {
                    depart.await();
                    return appel.call();
                }));
            }
            depart.countDown();
            List<Integer> statuts = new ArrayList<>();
            for (Future<Integer> f : futurs) {
                statuts.add(f.get());
            }
            return statuts;
        } finally {
            pool.shutdownNow();
        }
    }
}
