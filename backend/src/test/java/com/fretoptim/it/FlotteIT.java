package com.fretoptim.it;

import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.JsonObjectBuilder;
import jakarta.json.JsonReader;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Flotte : camions, chauffeurs, disponibilités, pièces des camions et chauffeurs. */
class FlotteIT {

    static final LocalDate AUJOURDHUI = LocalDate.now(ZoneId.of("Africa/Casablanca"));

    static String admin;
    static String transporteur;
    static String chargeur;
    static String autreTransporteur;
    static long agadir;
    static long casablanca;
    static long frigorifique;

    @BeforeAll
    static void preparer() {
        admin = Api.jeton(Api.ADMIN, Api.MDP_DEMO);
        transporteur = Api.jeton(Api.TRANSPORTEUR, Api.MDP_DEMO);
        chargeur = Api.jeton(Api.CHARGEUR, Api.MDP_DEMO);

        String suffixe = Api.suffixeUnique();
        assertEquals(201, Api.post("/auth/register", null, Api.inscription("TRANSPORTEUR", suffixe, "MotDePasse2026")).status());
        autreTransporteur = Api.jeton("it." + suffixe + "@test.fretoptim.local", "MotDePasse2026");

        JsonArray villes = tableau(Api.get("/cities", null));
        agadir = idPar(villes, "nom", "Agadir");
        casablanca = idPar(villes, "nom", "Casablanca");
        frigorifique = idPar(tableau(Api.get("/truck-types", null)), "code", "FRIGORIFIQUE");
    }

    static JsonArray tableau(Api.Reponse r) {
        assertEquals(200, r.status(), r.corps());
        try (JsonReader reader = Json.createReader(new StringReader(r.corps()))) {
            return reader.readArray();
        }
    }

    static long idPar(JsonArray liste, String champ, String valeur) {
        return liste.stream().map(v -> v.asJsonObject()).filter(o -> valeur.equals(o.getString(champ)))
                .findFirst().orElseThrow(() -> new AssertionError(valeur + " absent")).getJsonNumber("id").longValue();
    }

    static String camionJson(String immatriculation, String capacite) {
        return Json.createObjectBuilder().add("immatriculation", immatriculation).add("typeCamionId", frigorifique)
                .add("capaciteKg", Double.parseDouble(capacite)).add("volumeM3", 60).add("villeActuelleId", agadir)
                .build().toString();
    }

    static String immatriculationUnique() {
        String s = Api.suffixeUnique().toUpperCase();
        return s.substring(Math.max(0, s.length() - 6)) + "-A-6";
    }

    static long creerCamion(String jeton, String capacite) {
        Api.Reponse r = Api.post("/trucks", jeton, camionJson(immatriculationUnique(), capacite));
        assertEquals(201, r.status(), r.corps());
        return r.json().getJsonNumber("id").longValue();
    }

    static JsonObjectBuilder dispo(long camion, LocalDate debut, LocalDate fin, double capacite) {
        return Json.createObjectBuilder().add("camionId", camion).add("villeDepartId", agadir)
                .add("dateDebut", debut.toString()).add("dateFin", fin.toString()).add("capaciteDisponibleKg", capacite);
    }

    static String chauffeurJson(String permis, LocalDate expiration) {
        return Json.createObjectBuilder().add("nom", "Alaoui").add("prenom", "Youssef").add("numeroIdentite", "JB" + permis)
                .add("numeroPermis", permis).add("categoriePermis", "ce").add("expirationPermis", expiration.toString())
                .build().toString();
    }

    // ---------------------------------------------------------------- camions

    @Test
    void transporteurGereSesCamions() {
        String immat = immatriculationUnique();
        Api.Reponse cree = Api.post("/trucks", transporteur, camionJson("  " + immat.toLowerCase().replace("-", " - ") + " ", "20000"));
        assertEquals(201, cree.status(), cree.corps());
        JsonObject c = cree.json();
        long id = c.getJsonNumber("id").longValue();
        assertEquals(immat, c.getString("immatriculation"), "immatriculation normalisée");
        assertEquals("ACTIF", c.getString("etat"));
        assertEquals("FRIGORIFIQUE", c.getString("typeCamionCode"));

        assertTrue(Api.get("/trucks", transporteur).corps().contains("\"immatriculation\":\"" + immat + "\""));
        assertEquals(200, Api.get("/trucks/" + id, transporteur).status());

        Api.Reponse maj = Api.put("/trucks/" + id, transporteur, Json.createObjectBuilder().add("immatriculation", immat)
                .add("typeCamionId", frigorifique).add("capaciteKg", 18000).add("volumeM3", 55).add("villeActuelleId", casablanca)
                .add("etat", "INDISPONIBLE").build().toString());
        assertEquals(200, maj.status(), maj.corps());
        assertEquals("INDISPONIBLE", maj.json().getString("etat"));
        assertEquals("Casablanca", maj.json().getJsonObject("villeActuelle").getString("libelle"));

        // même immatriculation écrite autrement → doublon
        assertEquals(409, Api.post("/trucks", autreTransporteur, camionJson(immat.replace("-", " - ").toLowerCase(), "1000")).status());
    }

    @Test
    void camionInvalideRefuse() {
        Api.Reponse r = Api.post("/trucks", transporteur, "{\"immatriculation\":\"\",\"capaciteKg\":-5,\"volumeM3\":0}");
        assertEquals(400, r.status());
        String details = r.json().getJsonArray("details").toString();
        for (String champ : new String[]{"immatriculation", "capaciteKg", "volumeM3", "typeCamionId", "villeActuelleId"}) {
            assertTrue(details.contains(champ), champ + " absent de " + details);
        }
        Api.Reponse typeInconnu = Api.post("/trucks", transporteur, camionJson(immatriculationUnique(), "1000")
                .replace("\"typeCamionId\":" + frigorifique, "\"typeCamionId\":999999999"));
        assertEquals(400, typeInconnu.status());
        assertEquals("TYPE_CAMION_INCONNU", typeInconnu.json().getString("code"));
    }

    @Test
    void seulLeTransporteurAccedeALaFlotte() {
        for (String chemin : new String[]{"/trucks", "/drivers", "/availabilities"}) {
            assertEquals(403, Api.get(chemin, chargeur).status(), chemin);
            assertEquals(403, Api.get(chemin, admin).status(), chemin);
            assertEquals(401, Api.get(chemin, null).status(), chemin);
        }
        assertEquals(403, Api.post("/trucks", chargeur, camionJson(immatriculationUnique(), "1000")).status());
    }

    @Test
    void unTransporteurNeVoitNiNeModifieLaFlotteDUnAutre() {
        long camion = creerCamion(transporteur, "20000");
        assertEquals(404, Api.get("/trucks/" + camion, autreTransporteur).status());
        assertEquals(404, Api.put("/trucks/" + camion, autreTransporteur, camionJson(immatriculationUnique(), "1000")).status());
        assertFalse(Api.get("/trucks", autreTransporteur).corps().contains("\"id\":" + camion + ","));

        // disponibilité sur le camion d'un autre
        Api.Reponse dispo = Api.post("/availabilities", autreTransporteur,
                dispo(camion, AUJOURDHUI, AUJOURDHUI.plusDays(2), 1000).build().toString());
        assertEquals(404, dispo.status());

        long chauffeur = Api.post("/drivers", transporteur, chauffeurJson("P" + Api.suffixeUnique(), AUJOURDHUI.plusYears(2)))
                .json().getJsonNumber("id").longValue();
        assertEquals(404, Api.get("/drivers/" + chauffeur, autreTransporteur).status());
    }

    // ---------------------------------------------------------------- chauffeurs

    @Test
    void chauffeurVerifieParLAdmin() {
        String permis = "P" + Api.suffixeUnique().toUpperCase();
        Api.Reponse cree = Api.post("/drivers", transporteur, chauffeurJson(permis, AUJOURDHUI.plusYears(3)));
        assertEquals(201, cree.status(), cree.corps());
        JsonObject c = cree.json();
        long id = c.getJsonNumber("id").longValue();
        assertEquals("EN_ATTENTE", c.getString("statut"));
        assertEquals("CE", c.getString("categoriePermis"), "catégorie normalisée");
        assertFalse(c.getBoolean("permisExpire"));

        // même permis dans la même entreprise → doublon
        assertEquals(409, Api.post("/drivers", transporteur, chauffeurJson(permis.toLowerCase(), AUJOURDHUI.plusYears(3))).status());

        // seuls les admins décident ; motif obligatoire
        assertEquals(403, Api.post("/admin/drivers/" + id + "/validate", transporteur, null).status());
        Api.Reponse sansMotif = Api.post("/admin/drivers/" + id + "/reject", admin, "{\"motif\":\" \"}");
        assertEquals(400, sansMotif.status());
        assertEquals("MOTIF_OBLIGATOIRE", sansMotif.json().getString("code"));

        Api.Reponse valide = Api.post("/admin/drivers/" + id + "/validate", admin, null);
        assertEquals(200, valide.status(), valide.corps());
        assertEquals("VALIDE", valide.json().getString("statut"));
        assertEquals(409, Api.post("/admin/drivers/" + id + "/validate", admin, null).status());

        // changement du nom seul : reste validé ; changement du permis : à vérifier de nouveau
        String memePermisAutreNom = chauffeurJson(permis, AUJOURDHUI.plusYears(3)).replace("Alaoui", "Alaoui-Bennani");
        assertEquals("VALIDE", Api.put("/drivers/" + id, transporteur, memePermisAutreNom).json().getString("statut"));
        Api.Reponse nouveauPermis = Api.put("/drivers/" + id, transporteur, chauffeurJson(permis, AUJOURDHUI.plusYears(5)));
        assertEquals("EN_ATTENTE", nouveauPermis.json().getString("statut"));

        String audit = Api.get("/admin/audit?size=100", admin).corps();
        assertTrue(audit.contains("VALIDATION_CHAUFFEUR") && audit.contains("CREATION_CHAUFFEUR"));
    }

    @Test
    void permisExpireSignale() {
        Api.Reponse r = Api.post("/drivers", transporteur, chauffeurJson("EXP" + Api.suffixeUnique(), AUJOURDHUI.minusDays(1)));
        assertEquals(201, r.status());
        assertTrue(r.json().getBoolean("permisExpire"));
    }

    // ---------------------------------------------------------------- disponibilités

    @Test
    void disponibiliteCreeeModifieeSupprimee() {
        long camion = creerCamion(transporteur, "20000");
        Api.Reponse cree = Api.post("/availabilities", transporteur,
                dispo(camion, AUJOURDHUI, AUJOURDHUI.plusDays(5), 20000).build().toString());
        assertEquals(201, cree.status(), cree.corps());
        JsonObject d = cree.json();
        long id = d.getJsonNumber("id").longValue();
        assertFalse(d.containsKey("villeDestination") && !d.isNull("villeDestination"), "destination facultative (D5)");
        assertFalse(d.getBoolean("expiree"));
        Api.Reponse liste = Api.get("/availabilities", transporteur);
        assertEquals(200, liste.status(), liste.corps());
        assertTrue(liste.corps().contains("\"id\":" + id + ","), "la disponibilité doit apparaître dans la liste");
        assertFalse(Api.get("/availabilities", autreTransporteur).corps().contains("\"id\":" + id + ","));

        Api.Reponse maj = Api.put("/availabilities/" + id, transporteur,
                dispo(camion, AUJOURDHUI, AUJOURDHUI.plusDays(6), 12000).add("villeDestinationId", casablanca).build().toString());
        assertEquals(200, maj.status(), maj.corps());
        assertEquals("Casablanca", maj.json().getJsonObject("villeDestination").getString("libelle"));

        assertEquals(204, Api.delete("/availabilities/" + id, transporteur).status());
        assertEquals(404, Api.delete("/availabilities/" + id, transporteur).status());
    }

    @Test
    void disponibiliteIncoherenteRefusee() {
        long camion = creerCamion(transporteur, "20000");
        Api.Reponse dates = Api.post("/availabilities", transporteur,
                dispo(camion, AUJOURDHUI.plusDays(3), AUJOURDHUI.plusDays(1), 1000).build().toString());
        assertEquals(400, dates.status());
        assertEquals("DATES_INCOHERENTES", dates.json().getString("code"));

        Api.Reponse passee = Api.post("/availabilities", transporteur,
                dispo(camion, AUJOURDHUI.minusDays(5), AUJOURDHUI.minusDays(1), 1000).build().toString());
        assertEquals("DATES_PASSEES", passee.json().getString("code"));

        Api.Reponse capacite = Api.post("/availabilities", transporteur,
                dispo(camion, AUJOURDHUI, AUJOURDHUI.plusDays(1), 20000.5).build().toString());
        assertEquals("CAPACITE_SUPERIEURE", capacite.json().getString("code"));

        Api.Reponse negative = Api.post("/availabilities", transporteur,
                dispo(camion, AUJOURDHUI, AUJOURDHUI.plusDays(1), -1).build().toString());
        assertEquals(400, negative.status());
    }

    @Test
    void pasDeDisponibilitePourUnCamionIndisponible() {
        long camion = creerCamion(transporteur, "20000");
        String immat = Api.get("/trucks/" + camion, transporteur).json().getString("immatriculation");
        Api.put("/trucks/" + camion, transporteur, Json.createObjectBuilder().add("immatriculation", immat)
                .add("typeCamionId", frigorifique).add("capaciteKg", 20000).add("volumeM3", 60).add("villeActuelleId", agadir)
                .add("etat", "INDISPONIBLE").build().toString());
        Api.Reponse r = Api.post("/availabilities", transporteur, dispo(camion, AUJOURDHUI, AUJOURDHUI.plusDays(1), 1000).build().toString());
        assertEquals(409, r.status());
        assertEquals("CAMION_INDISPONIBLE", r.json().getString("code"));
    }

    // ---------------------------------------------------------------- pièces des camions et chauffeurs

    @Test
    void piecesDesCamionsEtDesChauffeurs() {
        String s = Api.suffixeUnique().toUpperCase();
        long typeCamion = Api.post("/admin/document-types", admin, "{\"code\":\"IT_CG_" + s
                + "\",\"libelle\":\"Carte grise " + s + "\",\"cible\":\"CAMION\",\"obligatoire\":true}").json().getJsonNumber("id").longValue();
        long typeChauffeur = Api.post("/admin/document-types", admin, "{\"code\":\"IT_PERMIS_" + s
                + "\",\"libelle\":\"Permis " + s + "\",\"cible\":\"CHAUFFEUR\",\"obligatoire\":true}").json().getJsonNumber("id").longValue();
        long camion = creerCamion(transporteur, "20000");
        long chauffeur = Api.post("/drivers", transporteur, chauffeurJson("DOC" + s, AUJOURDHUI.plusYears(2)))
                .json().getJsonNumber("id").longValue();

        assertTrue(Api.get("/trucks/" + camion, transporteur).json().getJsonArray("piecesObligatoiresManquantes")
                .toString().contains("Carte grise " + s));

        // pièce camion : camion requis, camion de l'entreprise uniquement
        Api.Reponse sansCamion = Api.multipart("/documents", transporteur, Map.of("typeDocumentId", "" + typeCamion), "cg.pdf", DocumentIT.PDF);
        assertEquals("CAMION_REQUIS", sansCamion.json().getString("code"));
        Api.Reponse autre = Api.multipart("/documents", autreTransporteur,
                Map.of("typeDocumentId", "" + typeCamion, "camionId", "" + camion), "cg.pdf", DocumentIT.PDF);
        assertEquals(404, autre.status());

        Api.Reponse depot = Api.multipart("/documents", transporteur,
                Map.of("typeDocumentId", "" + typeCamion, "camionId", "" + camion), "carte grise.pdf", DocumentIT.PDF);
        assertEquals(201, depot.status(), depot.corps());
        assertEquals("CAMION", depot.json().getString("cible"));
        assertEquals(camion, depot.json().getJsonNumber("camionId").longValue());
        long doc = depot.json().getJsonNumber("id").longValue();

        // une fois validée, la pièce n'est plus manquante
        assertEquals(200, Api.post("/admin/documents/" + doc + "/validate", admin, null).status());
        assertFalse(Api.get("/trucks/" + camion, transporteur).json().getJsonArray("piecesObligatoiresManquantes")
                .toString().contains("Carte grise " + s));

        // pièce chauffeur
        Api.Reponse permis = Api.multipart("/documents", transporteur,
                Map.of("typeDocumentId", "" + typeChauffeur, "chauffeurId", "" + chauffeur), "permis.jpg", DocumentIT.JPEG);
        assertEquals(201, permis.status(), permis.corps());
        assertEquals("Youssef Alaoui", permis.json().getString("chauffeurNom"));

        // incohérences de cible
        long typeEntreprise = Api.post("/admin/document-types", admin, "{\"code\":\"IT_ENTR_" + s
                + "\",\"libelle\":\"Pièce entreprise " + s + "\",\"cible\":\"ENTREPRISE\",\"obligatoire\":false}").json().getJsonNumber("id").longValue();
        Api.Reponse entrepriseAvecCamion = Api.multipart("/documents", transporteur,
                Map.of("typeDocumentId", "" + typeEntreprise, "camionId", "" + camion), "rc.pdf", DocumentIT.PDF);
        assertEquals("CIBLE_INCOHERENTE", entrepriseAvecCamion.json().getString("code"));
    }

    @Test
    void ficheAdminAfficheCamionsEtChauffeurs() {
        long camion = creerCamion(transporteur, "20000");
        long entreprise = Api.get("/auth/me", transporteur).json().getJsonObject("entreprise").getJsonNumber("id").longValue();
        JsonObject fiche = Api.get("/admin/companies/" + entreprise, admin).json();
        assertTrue(fiche.getJsonArray("camions").stream().anyMatch(v -> v.asJsonObject().getJsonNumber("id").longValue() == camion));
        assertTrue(fiche.containsKey("chauffeurs"));
    }
}
