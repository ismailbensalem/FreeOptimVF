package com.fretoptim.it;

import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.JsonObjectBuilder;
import jakarta.json.JsonReader;
import jakarta.json.JsonValue;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Demandes de transport : RM1, validations, isolation, modification, annulation (D7), expiration (D6). */
class DemandeIT {

    static final ZoneId CASA = ZoneId.of("Africa/Casablanca");
    static final LocalDate AUJOURDHUI = LocalDate.now(CASA);

    static String admin;
    static String chargeur;
    static String autreChargeur;      // entreprise validée, autre que la démo
    static String chargeurEnAttente;  // entreprise non validée
    static long agadir;
    static long casablanca;
    static long perissable;
    static long frigorifique;
    static long plateau;

    @BeforeAll
    static void preparer() {
        admin = Api.jeton(Api.ADMIN, Api.MDP_DEMO);
        chargeur = Api.jeton(Api.CHARGEUR, Api.MDP_DEMO);

        String s1 = Api.suffixeUnique();
        long e1 = Api.post("/auth/register", null, Api.inscription("CHARGEUR", s1, "MotDePasse2026"))
                .json().getJsonObject("entreprise").getJsonNumber("id").longValue();
        assertEquals(200, Api.post("/admin/companies/" + e1 + "/validate", admin, null).status());
        autreChargeur = Api.jeton("it." + s1 + "@test.fretoptim.local", "MotDePasse2026");

        String s2 = Api.suffixeUnique();
        assertEquals(201, Api.post("/auth/register", null, Api.inscription("CHARGEUR", s2, "MotDePasse2026")).status());
        chargeurEnAttente = Api.jeton("it." + s2 + "@test.fretoptim.local", "MotDePasse2026");

        JsonArray villes = FlotteIT.tableau(Api.get("/cities", null));
        agadir = FlotteIT.idPar(villes, "nom", "Agadir");
        casablanca = FlotteIT.idPar(villes, "nom", "Casablanca");
        JsonArray types = FlotteIT.tableau(Api.get("/truck-types", null));
        frigorifique = FlotteIT.idPar(types, "code", "FRIGORIFIQUE");
        plateau = FlotteIT.idPar(types, "code", "PLATEAU");
        try (JsonReader r = Json.createReader(new StringReader(Api.get("/cargo-categories", null).corps()))) {
            perissable = r.readArray().stream().map(v -> v.asJsonObject())
                    .filter(c -> c.getString("libelle").startsWith("Marchandise périssable"))
                    .findFirst().orElseThrow().getJsonNumber("id").longValue();
        }
    }

    /** Scénario de référence du cahier (1.3) : 12 t de tomates d'Agadir à Casablanca, camion frigorifique. */
    static JsonObjectBuilder tomates(LocalDate chargement) {
        return Json.createObjectBuilder()
                .add("categorieId", perissable).add("descriptionMarchandise", "Tomates fraîches")
                .add("poidsKg", 12000).add("villeDepartId", agadir).add("adresseDepart", "Coopérative, Agadir")
                .add("villeArriveeId", casablanca).add("dateChargement", chargement.toString())
                .add("dateLivraisonSouhaitee", chargement.plusDays(1).toString())
                .add("typeCamionRequisId", frigorifique).add("contraintes", "Température contrôlée");
    }

    static long publier(String jeton) {
        Api.Reponse r = Api.post("/transport-requests", jeton, tomates(AUJOURDHUI.plusDays(2)).build().toString());
        assertEquals(201, r.status(), r.corps());
        return r.json().getJsonNumber("id").longValue();
    }

    // ---------------------------------------------------------------- publication

    @Test
    void chargeurValidePublieUneDemande() {
        Api.Reponse r = Api.post("/transport-requests", chargeur, tomates(AUJOURDHUI.plusDays(2)).build().toString());
        assertEquals(201, r.status(), r.corps());
        JsonObject d = r.json();
        assertEquals("PUBLIEE", d.getString("statut"));
        assertTrue(d.getBoolean("modifiable") && d.getBoolean("annulable"));
        // D6 : expiration à minuit (fin du jour de chargement), heure de Casablanca
        Instant attendu = AUJOURDHUI.plusDays(3).atStartOfDay(CASA).toInstant();
        assertEquals(attendu, Instant.parse(d.getString("dateExpiration")));
        assertTrue(Api.get("/admin/audit?size=50", admin).corps().contains("PUBLICATION_DEMANDE"));
    }

    @Test
    void rm1EntrepriseNonValideeNePeutPasPublier() {
        Api.Reponse r = Api.post("/transport-requests", chargeurEnAttente, tomates(AUJOURDHUI.plusDays(2)).build().toString());
        assertEquals(403, r.status(), r.corps());
        assertEquals("ENTREPRISE_NON_VALIDEE", r.json().getString("code"));
    }

    @Test
    void seulLeChargeurPublie() {
        String transporteur = Api.jeton(Api.TRANSPORTEUR, Api.MDP_DEMO);
        String corps = tomates(AUJOURDHUI.plusDays(2)).build().toString();
        assertEquals(403, Api.post("/transport-requests", transporteur, corps).status());
        assertEquals(403, Api.post("/transport-requests", admin, corps).status());
        assertEquals(401, Api.post("/transport-requests", null, corps).status());
    }

    @Test
    void demandeInvalideRefusee() {
        Api.Reponse vide = Api.post("/transport-requests", chargeur, "{\"poidsKg\":-1}");
        assertEquals(400, vide.status());
        String details = vide.json().getJsonArray("details").toString();
        for (String champ : new String[]{"categorieId", "descriptionMarchandise", "poidsKg", "villeDepartId", "villeArriveeId", "dateChargement"}) {
            assertTrue(details.contains(champ), champ);
        }

        Api.Reponse passe = Api.post("/transport-requests", chargeur, tomates(AUJOURDHUI.minusDays(1)).build().toString());
        assertEquals("DATE_CHARGEMENT_PASSEE", passe.json().getString("code"));

        Api.Reponse dates = Api.post("/transport-requests", chargeur, tomates(AUJOURDHUI.plusDays(3))
                .add("dateLivraisonSouhaitee", AUJOURDHUI.plusDays(2).toString()).build().toString());
        assertEquals("DATES_INCOHERENTES", dates.json().getString("code"));

        // tomates en camion plateau : type non compatible avec la catégorie (RM2)
        Api.Reponse incompatible = Api.post("/transport-requests", chargeur, tomates(AUJOURDHUI.plusDays(2))
                .add("typeCamionRequisId", plateau).build().toString());
        assertEquals("TYPE_CAMION_INCOMPATIBLE", incompatible.json().getString("code"));

        Api.Reponse categorie = Api.post("/transport-requests", chargeur, tomates(AUJOURDHUI.plusDays(2))
                .add("categorieId", 999999999).build().toString());
        assertEquals("CATEGORIE_INCONNUE", categorie.json().getString("code"));
    }

    @Test
    void volumeEtTypeDeCamionFacultatifs() {
        Api.Reponse r = Api.post("/transport-requests", chargeur,
                tomates(AUJOURDHUI).add("typeCamionRequisId", JsonValue.NULL).build().toString());
        assertEquals(201, r.status(), r.corps());
        JsonObject d = r.json();
        assertTrue(!d.containsKey("typeCamionRequis") || d.isNull("typeCamionRequis"));
        assertTrue(!d.containsKey("volumeM3") || d.isNull("volumeM3"));
    }

    // ---------------------------------------------------------------- lecture et isolation

    @Test
    void chacunNeVoitQueSesDemandes() {
        long id = publier(chargeur);
        assertEquals(200, Api.get("/transport-requests/" + id, chargeur).status());
        assertTrue(Api.get("/transport-requests?size=100", chargeur).corps().contains("\"id\":" + id + ","));

        assertEquals(404, Api.get("/transport-requests/" + id, autreChargeur).status());
        assertEquals(404, Api.put("/transport-requests/" + id, autreChargeur, tomates(AUJOURDHUI.plusDays(2)).build().toString()).status());
        assertEquals(404, Api.post("/transport-requests/" + id + "/cancel", autreChargeur, null).status());
        assertFalse(Api.get("/transport-requests?size=100", autreChargeur).corps().contains("\"id\":" + id + ","));

        // supervision admin
        assertTrue(Api.get("/admin/transport-requests?statut=PUBLIEE&size=100", admin).corps().contains("\"id\":" + id + ","));
        assertEquals(403, Api.get("/admin/transport-requests", chargeur).status());
    }

    // ---------------------------------------------------------------- modification et annulation

    @Test
    void modificationPuisAnnulation() {
        long id = publier(chargeur);
        Api.Reponse maj = Api.put("/transport-requests/" + id, chargeur,
                tomates(AUJOURDHUI.plusDays(4)).add("poidsKg", 15000).build().toString());
        assertEquals(200, maj.status(), maj.corps());
        assertEquals(15000, maj.json().getJsonNumber("poidsKg").intValue());
        assertEquals(AUJOURDHUI.plusDays(5).atStartOfDay(CASA).toInstant(), Instant.parse(maj.json().getString("dateExpiration")),
                "l'expiration suit la nouvelle date de chargement");

        Api.Reponse annulee = Api.post("/transport-requests/" + id + "/cancel", chargeur, null);
        assertEquals(200, annulee.status());
        assertEquals("ANNULEE", annulee.json().getString("statut"));
        assertFalse(annulee.json().getBoolean("annulable"));

        assertEquals(409, Api.post("/transport-requests/" + id + "/cancel", chargeur, null).status());
        assertEquals(409, Api.put("/transport-requests/" + id, chargeur, tomates(AUJOURDHUI.plusDays(4)).build().toString()).status());
        assertTrue(Api.get("/admin/audit?size=50", admin).corps().contains("ANNULATION_DEMANDE"));
    }

    // ---------------------------------------------------------------- expiration (D6)

    @Test
    void demandeExpireeApresLaFinDuJourDeChargement() {
        long id = publier(chargeur);
        long autre = publier(chargeur);
        // On simule le passage du temps : la fin du jour de chargement est dépassée pour « id » seulement.
        assertEquals(1, BaseTest.executer("UPDATE demande_transport SET date_expiration = now() - interval '1 minute' WHERE id = ?", id));

        assertEquals(403, Api.post("/admin/transport-requests/expire", chargeur, null).status());
        Api.Reponse r = Api.post("/admin/transport-requests/expire", admin, null);
        assertEquals(200, r.status(), r.corps());
        assertTrue(r.json().getInt("expirees") >= 1);

        assertEquals("EXPIREE", Api.get("/transport-requests/" + id, chargeur).json().getString("statut"));
        assertEquals("PUBLIEE", Api.get("/transport-requests/" + autre, chargeur).json().getString("statut"));
        assertEquals(409, Api.post("/transport-requests/" + id + "/cancel", chargeur, null).status());
        assertTrue(Api.get("/admin/audit?size=50", admin).corps().contains("EXPIRATION_DEMANDE"));
    }

}
