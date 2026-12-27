package com.fretoptim.it;

import jakarta.json.JsonObject;
import jakarta.json.JsonValue;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Droits d'administration et validation des entreprises, contre l'application déployée. */
class AdminEntrepriseIT {

    /** Inscrit une entreprise et renvoie son id. */
    private static long inscrire(String type, String suffixe) {
        Api.Reponse r = Api.post("/auth/register", null, Api.inscription(type, suffixe, "MotDePasse2026"));
        assertEquals(201, r.status(), r.corps());
        return r.json().getJsonObject("entreprise").getJsonNumber("id").longValue();
    }

    @Test
    void chargeurTransporteurEtAnonymeNePeuventPasUtiliserLesEndpointsAdmin() {
        long id = inscrire("CHARGEUR", Api.suffixeUnique());
        String chargeur = Api.jeton(Api.CHARGEUR, Api.MDP_DEMO);
        String transporteur = Api.jeton(Api.TRANSPORTEUR, Api.MDP_DEMO);

        for (String jeton : new String[]{chargeur, transporteur}) {
            assertEquals(403, Api.get("/admin/companies", jeton).status());
            assertEquals(403, Api.get("/admin/companies/" + id, jeton).status());
            assertEquals(403, Api.post("/admin/companies/" + id + "/validate", jeton, null).status());
            assertEquals(403, Api.post("/admin/companies/" + id + "/reject", jeton, "{\"motif\":\"test\"}").status());
            assertEquals(403, Api.get("/admin/audit", jeton).status());
        }
        assertEquals(401, Api.get("/admin/companies", null).status());
        assertEquals(401, Api.post("/admin/companies/" + id + "/validate", null, null).status());

        // L'entreprise n'a pas été modifiée par ces tentatives.
        String admin = Api.jeton(Api.ADMIN, Api.MDP_DEMO);
        assertEquals("EN_ATTENTE", Api.get("/admin/companies/" + id, admin).json().getString("statut"));
    }

    @Test
    void refusSansMotifImpossible() {
        long id = inscrire("TRANSPORTEUR", Api.suffixeUnique());
        String admin = Api.jeton(Api.ADMIN, Api.MDP_DEMO);

        for (String corps : new String[]{null, "{}", "{\"motif\":\"\"}", "{\"motif\":\"    \"}"}) {
            Api.Reponse r = Api.post("/admin/companies/" + id + "/reject", admin, corps);
            assertEquals(400, r.status(), "corps : " + corps + " → " + r.corps());
            assertEquals("MOTIF_OBLIGATOIRE", r.json().getString("code"));
        }
        assertEquals("EN_ATTENTE", Api.get("/admin/companies/" + id, admin).json().getString("statut"));
    }

    @Test
    void inscriptionPuisValidationParLAdministrateur() {
        String suffixe = Api.suffixeUnique();
        long id = inscrire("CHARGEUR", suffixe);
        String admin = Api.jeton(Api.ADMIN, Api.MDP_DEMO);
        String utilisateur = Api.jeton("it." + suffixe + "@test.fretoptim.local", "MotDePasse2026");

        // Visible dans la liste des entreprises en attente
        Api.Reponse enAttente = Api.get("/admin/companies?statut=EN_ATTENTE&size=100&q=IT-RC-" + suffixe, admin);
        assertEquals(200, enAttente.status());
        assertTrue(enAttente.json().getJsonArray("items").stream()
                        .anyMatch(v -> v.asJsonObject().getJsonNumber("id").longValue() == id),
                "entreprise absente de la liste EN_ATTENTE");
        assertEquals("EN_ATTENTE", Api.get("/auth/me", utilisateur).json().getJsonObject("entreprise").getString("statut"));

        // Validation
        Api.Reponse valide = Api.post("/admin/companies/" + id + "/validate", admin, null);
        assertEquals(200, valide.status(), valide.corps());
        assertEquals("VALIDE", valide.json().getString("statut"));
        assertEquals(Api.ADMIN, valide.json().getString("validateur"));
        assertEquals("VALIDE", Api.get("/auth/me", utilisateur).json().getJsonObject("entreprise").getString("statut"));

        // Décision déjà prise : une nouvelle décision est refusée
        assertEquals(409, Api.post("/admin/companies/" + id + "/validate", admin, null).status());
        assertEquals(409, Api.post("/admin/companies/" + id + "/reject", admin, "{\"motif\":\"trop tard\"}").status());

        // Trace dans le journal d'audit
        assertTrue(auditContient(admin, "VALIDATION_ENTREPRISE", id), "validation absente du journal d'audit");
    }

    @Test
    void refusAvecMotifEnregistreEtVisible() {
        String suffixe = Api.suffixeUnique();
        long id = inscrire("TRANSPORTEUR", suffixe);
        String admin = Api.jeton(Api.ADMIN, Api.MDP_DEMO);

        Api.Reponse r = Api.post("/admin/companies/" + id + "/reject", admin, "{\"motif\":\"  Numéro RC introuvable  \"}");
        assertEquals(200, r.status(), r.corps());
        assertEquals("REFUSE", r.json().getString("statut"));
        assertEquals("Numéro RC introuvable", r.json().getString("motifRefus"));

        JsonObject entreprise = Api.get("/auth/me", Api.jeton("it." + suffixe + "@test.fretoptim.local", "MotDePasse2026"))
                .json().getJsonObject("entreprise");
        assertEquals("REFUSE", entreprise.getString("statut"));
        assertEquals("Numéro RC introuvable", entreprise.getString("motifRefus"));

        assertTrue(auditContient(admin, "REFUS_ENTREPRISE", id), "refus absent du journal d'audit");
    }

    @Test
    void rechercheParRaisonSocialeOuNumeroRC() {
        String suffixe = Api.suffixeUnique();
        long id = inscrire("CHARGEUR", suffixe);
        String admin = Api.jeton(Api.ADMIN, Api.MDP_DEMO);
        for (String q : new String[]{"it chargeur " + suffixe, "IT-RC-" + suffixe.toUpperCase()}) {
            Api.Reponse r = Api.get("/admin/companies?q=" + java.net.URLEncoder.encode(q, java.nio.charset.StandardCharsets.UTF_8), admin);
            assertEquals(200, r.status());
            assertEquals(1, r.json().getJsonNumber("total").longValue(), q);
            assertEquals(id, r.json().getJsonArray("items").getJsonObject(0).getJsonNumber("id").longValue());
        }
        assertEquals(0, Api.get("/admin/companies?q=introuvable-xyz-" + suffixe, admin).json().getJsonNumber("total").longValue());
    }

    @Test
    void entrepriseInexistanteEtStatutInconnu() {
        String admin = Api.jeton(Api.ADMIN, Api.MDP_DEMO);
        assertEquals(404, Api.get("/admin/companies/999999999", admin).status());
        assertEquals(404, Api.post("/admin/companies/999999999/validate", admin, null).status());
        assertEquals(400, Api.get("/admin/companies?statut=INCONNU", admin).status());
    }

    private static boolean auditContient(String jetonAdmin, String action, long objetId) {
        Api.Reponse r = Api.get("/admin/audit?size=100", jetonAdmin);
        assertEquals(200, r.status());
        for (JsonValue v : r.json().getJsonArray("items")) {
            JsonObject ligne = v.asJsonObject();
            if (action.equals(ligne.getString("action")) && ligne.getJsonNumber("objetId").longValue() == objetId) {
                return true;
            }
        }
        return false;
    }
}
