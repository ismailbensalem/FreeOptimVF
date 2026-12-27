package com.fretoptim.it;

import jakarta.json.JsonObject;
import jakarta.json.JsonValue;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Administration : statistiques et gestion des utilisateurs. */
class AdminPilotageIT {

    static String admin;

    @BeforeAll
    static void preparer() {
        admin = Api.jeton(Api.ADMIN, Api.MDP_DEMO);
    }

    @Test
    void tableauDeBordStatistique() {
        Api.Reponse r = Api.get("/admin/pilotage/dashboard", admin);
        assertEquals(200, r.status(), r.corps());
        JsonObject t = r.json();
        assertTrue(t.getJsonNumber("totalDemandes").longValue() >= t.getJsonNumber("demandesAttribuees").longValue());
        assertTrue(t.getJsonObject("entreprisesParStatut").containsKey("VALIDE"), "au moins les entreprises de démonstration");
        assertTrue(t.containsKey("missionsParStatut") && t.containsKey("offresParStatut") && t.containsKey("demandesParStatut"));
        assertTrue(t.getJsonNumber("utilisateursActifs").longValue() >= 3);
        assertEquals(403, Api.get("/admin/pilotage/dashboard", Api.jeton(Api.CHARGEUR, Api.MDP_DEMO)).status());
        assertEquals(401, Api.get("/admin/pilotage/dashboard", null).status());
    }

    @Test
    void desactivationPuisReactivationDUnUtilisateur() {
        String s = Api.suffixeUnique();
        Api.post("/auth/register", null, Api.inscription("CHARGEUR", s, "MotDePasse2026"));
        String email = "it." + s + "@test.fretoptim.local";
        String jetonAvant = Api.jeton(email, "MotDePasse2026");
        long id = Api.get("/admin/pilotage/users?size=100&page=" + dernierePage(), admin).json().getJsonArray("items").stream()
                .map(JsonValue::asJsonObject).filter(u -> u.getString("email").equals(email)).findFirst()
                .orElseThrow().getJsonNumber("id").longValue();

        Api.Reponse off = Api.patch("/admin/pilotage/users/" + id, admin, "{\"actif\":false}");
        assertEquals(200, off.status(), off.corps());
        assertEquals(403, Api.connexion(email, "MotDePasse2026").status(), "compte désactivé : connexion refusée");
        assertEquals(401, Api.get("/auth/me", jetonAvant).status(), "les jetons existants sont refusés");

        assertEquals(200, Api.patch("/admin/pilotage/users/" + id, admin, "{\"actif\":true}").status());
        assertEquals(200, Api.connexion(email, "MotDePasse2026").status());
        assertTrue(Api.get("/admin/audit?size=50", admin).corps().contains("DESACTIVATION_UTILISATEUR"));
    }

    @Test
    void adminNePeutPasSeDesactiver() {
        long moi = Api.get("/auth/me", admin).json().getJsonNumber("id").longValue();
        assertEquals(409, Api.patch("/admin/pilotage/users/" + moi, admin, "{\"actif\":false}").status());
        assertEquals(403, Api.patch("/admin/pilotage/users/" + moi, Api.jeton(Api.TRANSPORTEUR, Api.MDP_DEMO), "{\"actif\":false}").status());
    }

    static int dernierePage() {
        long total = Api.get("/admin/pilotage/users?size=100", admin).json().getJsonNumber("total").longValue();
        return (int) Math.max(0, (total - 1) / 100);
    }
}
