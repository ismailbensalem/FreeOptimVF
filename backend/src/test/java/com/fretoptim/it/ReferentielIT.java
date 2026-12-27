package com.fretoptim.it;

import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;
import jakarta.json.JsonValue;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.StringReader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Référentiels : villes, types de camion, catégories de marchandises. */
class ReferentielIT {

    static String admin;

    @BeforeAll
    static void preparer() {
        admin = Api.jeton(Api.ADMIN, Api.MDP_DEMO);
    }

    static JsonArray tableau(Api.Reponse r) {
        assertEquals(200, r.status(), r.corps());
        try (JsonReader reader = Json.createReader(new StringReader(r.corps()))) {
            return reader.readArray();
        }
    }

    static boolean contientId(JsonArray liste, long id) {
        return liste.stream().anyMatch(v -> v.asJsonObject().getJsonNumber("id").longValue() == id);
    }

    static long creerTypeCamion(String suffixe) {
        Api.Reponse r = Api.post("/admin/truck-types", admin,
                "{\"code\":\"IT_CAMION_" + suffixe + "\",\"libelle\":\"Camion de test " + suffixe + "\"}");
        assertEquals(201, r.status(), r.corps());
        return r.json().getJsonNumber("id").longValue();
    }

    // ---------------------------------------------------------------- lecture publique

    @Test
    void referentielsPublicsSansConnexionAvecLesExemplesDuCahier() {
        JsonArray villes = tableau(Api.get("/cities", null));
        assertTrue(villes.toString().contains("Agadir") && villes.toString().contains("Casablanca"));

        JsonArray types = tableau(Api.get("/truck-types", null));
        assertTrue(types.toString().contains("FRIGORIFIQUE"));

        JsonArray categories = tableau(Api.get("/cargo-categories", null));
        JsonObject perissable = categories.stream().map(JsonValue::asJsonObject)
                .filter(c -> c.getString("libelle").startsWith("Marchandise périssable"))
                .findFirst().orElseThrow(() -> new AssertionError("catégorie périssable absente"));
        assertTrue(perissable.getJsonArray("typesCamion").toString().contains("FRIGORIFIQUE"),
                "tomates → camion frigorifique (exemple du cahier, section 1.3 et 4)");
    }

    // ---------------------------------------------------------------- droits

    @Test
    void seulLAdminModifieLesReferentiels() {
        String chargeur = Api.jeton(Api.CHARGEUR, Api.MDP_DEMO);
        String transporteur = Api.jeton(Api.TRANSPORTEUR, Api.MDP_DEMO);
        String ville = "{\"nom\":\"Interdite\",\"latitude\":30,\"longitude\":-9}";
        for (String jeton : new String[]{chargeur, transporteur}) {
            assertEquals(403, Api.post("/admin/cities", jeton, ville).status());
            assertEquals(403, Api.put("/admin/cities/1", jeton, ville).status());
            assertEquals(403, Api.post("/admin/truck-types", jeton, "{\"code\":\"X_X\",\"libelle\":\"x\"}").status());
            assertEquals(403, Api.post("/admin/cargo-categories", jeton, "{\"libelle\":\"x\",\"typesCamionIds\":[1]}").status());
            assertEquals(403, Api.get("/admin/cities", jeton).status());
        }
        assertEquals(401, Api.post("/admin/cities", null, ville).status());
        assertEquals(401, Api.get("/admin/cargo-categories", null).status());
    }

    // ---------------------------------------------------------------- villes

    @Test
    void creationModificationEtDesactivationDUneVille() {
        String nom = "Ville IT " + Api.suffixeUnique();
        Api.Reponse cree = Api.post("/admin/cities", admin,
                "{\"nom\":\"" + nom + "\",\"latitude\":31.508492,\"longitude\":-9.759000}");
        assertEquals(201, cree.status(), cree.corps());
        long id = cree.json().getJsonNumber("id").longValue();
        assertTrue(contientId(tableau(Api.get("/cities", null)), id));

        // doublon, sans tenir compte de la casse
        Api.Reponse doublon = Api.post("/admin/cities", admin,
                "{\"nom\":\"" + nom.toUpperCase() + "\",\"latitude\":31,\"longitude\":-9}");
        assertEquals(409, doublon.status());

        // désactivation : disparaît de la liste publique, reste visible pour l'admin
        Api.Reponse desactivee = Api.put("/admin/cities/" + id, admin,
                "{\"nom\":\"" + nom + "\",\"latitude\":31.508492,\"longitude\":-9.759000,\"actif\":false}");
        assertEquals(200, desactivee.status(), desactivee.corps());
        assertFalse(contientId(tableau(Api.get("/cities", null)), id));
        assertTrue(contientId(tableau(Api.get("/admin/cities", admin)), id));

        // une ville désactivée n'est plus acceptée à l'inscription
        String inscription = Api.inscription("CHARGEUR", Api.suffixeUnique(), "MotDePasse2026")
                .replaceAll("\"villeId\":\\d+", "\"villeId\":" + id);
        Api.Reponse r = Api.post("/auth/register", null, inscription);
        assertEquals(400, r.status(), r.corps());
        assertEquals("VILLE_INCONNUE", r.json().getString("code"));

        assertTrue(Api.get("/admin/audit?size=100", admin).corps().contains("MODIFICATION_VILLE"));
    }

    @Test
    void villeAvecCoordonneesInvalidesRefusee() {
        Api.Reponse r = Api.post("/admin/cities", admin, "{\"nom\":\"\",\"latitude\":95,\"longitude\":-181}");
        assertEquals(400, r.status());
        String details = r.json().getJsonArray("details").toString();
        assertTrue(details.contains("nom") && details.contains("latitude") && details.contains("longitude"), details);
        assertEquals(404, Api.put("/admin/cities/999999999", admin, "{\"nom\":\"X\",\"latitude\":1,\"longitude\":1}").status());
    }

    // ---------------------------------------------------------------- types de camion

    @Test
    void typesDeCamionCodeUniqueEtDesactivation() {
        String suffixe = Api.suffixeUnique().toUpperCase();
        long id = creerTypeCamion(suffixe);
        Api.Reponse doublon = Api.post("/admin/truck-types", admin,
                "{\"code\":\"IT_CAMION_" + suffixe + "\",\"libelle\":\"Autre\"}");
        assertEquals(409, doublon.status());
        assertEquals(400, Api.post("/admin/truck-types", admin, "{\"code\":\"minuscules\",\"libelle\":\"x\"}").status());

        assertEquals(200, Api.put("/admin/truck-types/" + id, admin, "{\"libelle\":\"Désactivé\",\"actif\":false}").status());
        assertFalse(contientId(tableau(Api.get("/truck-types", null)), id));
        assertTrue(contientId(tableau(Api.get("/admin/truck-types", admin)), id));
    }

    // ---------------------------------------------------------------- catégories

    @Test
    void categorieAvecTypesCompatiblesEtPiecesExigees() {
        String suffixe = Api.suffixeUnique().toUpperCase();
        long camion = creerTypeCamion(suffixe);
        Api.Reponse piece = Api.post("/admin/document-types", admin, "{\"code\":\"IT_MARCH_" + suffixe
                + "\",\"libelle\":\"Certificat de test " + suffixe + "\",\"cible\":\"MARCHANDISE\",\"obligatoire\":true}");
        long pieceId = piece.json().getJsonNumber("id").longValue();

        String libelle = "Catégorie IT " + suffixe;
        Api.Reponse cree = Api.post("/admin/cargo-categories", admin, Json.createObjectBuilder()
                .add("libelle", libelle).add("contraintes", "Contrainte de test")
                .add("typesCamionIds", Json.createArrayBuilder().add(camion))
                .add("piecesExigeesIds", Json.createArrayBuilder().add(pieceId))
                .build().toString());
        assertEquals(201, cree.status(), cree.corps());
        JsonObject c = cree.json();
        long id = c.getJsonNumber("id").longValue();
        assertEquals(1, c.getJsonArray("typesCamion").size());
        assertEquals(1, c.getJsonArray("piecesExigees").size());

        // doublon de libellé (casse différente)
        Api.Reponse doublon = Api.post("/admin/cargo-categories", admin,
                "{\"libelle\":\"" + libelle.toLowerCase() + "\",\"typesCamionIds\":[" + camion + "]}");
        assertEquals(409, doublon.status());

        // désactivation d'un type de camion : masqué dans la vue publique de la catégorie
        Api.put("/admin/truck-types/" + camion, admin, "{\"libelle\":\"Désactivé\",\"actif\":false}");
        JsonObject publique = tableau(Api.get("/cargo-categories", null)).stream().map(JsonValue::asJsonObject)
                .filter(x -> x.getJsonNumber("id").longValue() == id).findFirst().orElseThrow();
        assertEquals(0, publique.getJsonArray("typesCamion").size());

        assertTrue(Api.get("/admin/audit?size=100", admin).corps().contains("CREATION_CATEGORIE"));
    }

    @Test
    void categorieInvalideRefusee() {
        String suffixe = Api.suffixeUnique().toUpperCase();
        // aucun type de camion compatible
        Api.Reponse sansCamion = Api.post("/admin/cargo-categories", admin,
                "{\"libelle\":\"Sans camion " + suffixe + "\",\"typesCamionIds\":[]}");
        assertEquals(400, sansCamion.status());
        assertTrue(sansCamion.corps().contains("typesCamionIds"));

        // type de camion inconnu
        Api.Reponse inconnu = Api.post("/admin/cargo-categories", admin,
                "{\"libelle\":\"Inconnu " + suffixe + "\",\"typesCamionIds\":[999999999]}");
        assertEquals(400, inconnu.status());
        assertEquals("TYPE_CAMION_INCONNU", inconnu.json().getString("code"));

        // pièce qui n'est pas une pièce de marchandise
        long camion = creerTypeCamion(suffixe);
        Api.Reponse pieceEntreprise = Api.post("/admin/document-types", admin, "{\"code\":\"IT_ENT_" + suffixe
                + "\",\"libelle\":\"Pièce entreprise " + suffixe + "\",\"cible\":\"ENTREPRISE\",\"obligatoire\":false}");
        long pieceId = pieceEntreprise.json().getJsonNumber("id").longValue();
        Api.Reponse mauvaiseCible = Api.post("/admin/cargo-categories", admin,
                "{\"libelle\":\"Mauvaise cible " + suffixe + "\",\"typesCamionIds\":[" + camion + "],\"piecesExigeesIds\":[" + pieceId + "]}");
        assertEquals(400, mauvaiseCible.status());
        assertEquals("CIBLE_INCORRECTE", mauvaiseCible.json().getString("code"));
    }
}
