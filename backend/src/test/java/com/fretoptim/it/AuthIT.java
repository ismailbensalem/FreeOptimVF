package com.fretoptim.it;

import jakarta.json.Json;
import jakarta.json.JsonObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Connexion, profil, déconnexion et inscription, contre l'application déployée. */
class AuthIT {

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource({
            "ENSIASD@admin.com,        ADMIN",
            "ENSIASD@CHARGEUR.com,     CHARGEUR",
            "ENSIASD@TRANSPORTEUR.com, TRANSPORTEUR",
            "ensiasd@ADMIN.COM,        ADMIN",          // login insensible à la casse
            "Ensiasd@chargeur.com,     CHARGEUR",
            "'  ENSIASD@transporteur.COM ', TRANSPORTEUR" // espaces autour ignorés
    })
    void connexionDesComptesImposes(String email, String roleAttendu) {
        Api.Reponse r = Api.connexion(email, Api.MDP_DEMO);
        assertEquals(200, r.status(), r.corps());
        JsonObject corps = r.json();
        assertNotNull(corps.getString("token"));
        assertEquals(roleAttendu, corps.getJsonObject("utilisateur").getString("role"));
    }

    @Test
    void comptesChargeurEtTransporteurRattachesAUneEntrepriseValidee() {
        for (String email : new String[]{Api.CHARGEUR, Api.TRANSPORTEUR}) {
            Api.Reponse me = Api.get("/auth/me", Api.jeton(email, Api.MDP_DEMO));
            assertEquals(200, me.status());
            assertEquals("VALIDE", me.json().getJsonObject("entreprise").getString("statut"), email);
        }
        Api.Reponse meAdmin = Api.get("/auth/me", Api.jeton(Api.ADMIN, Api.MDP_DEMO));
        assertFalse(meAdmin.json().containsKey("entreprise") && !meAdmin.json().isNull("entreprise"),
                "un ADMIN n'a pas d'entreprise");
    }

    @Test
    void mauvaisMotDePasseRefuse() {
        Api.Reponse r = Api.connexion(Api.ADMIN, "MauvaisMotDePasse1");
        assertEquals(401, r.status());
        assertEquals("IDENTIFIANTS_INVALIDES", r.json().getString("code"));
        assertFalse(r.corps().contains("token"));
    }

    @Test
    void emailInconnuRefuseAvecLeMemeMessage() {
        Api.Reponse inconnu = Api.connexion("personne@nulle-part.ma", Api.MDP_DEMO);
        Api.Reponse mauvais = Api.connexion(Api.ADMIN, "MauvaisMotDePasse1");
        assertEquals(401, inconnu.status());
        assertEquals(mauvais.json().getString("message"), inconnu.json().getString("message"));
    }

    @Test
    void connexionSansChampsRefusee() {
        Api.Reponse r = Api.post("/auth/login", null, "{}");
        assertEquals(400, r.status());
        assertEquals("VALIDATION", r.json().getString("code"));
    }

    @Test
    void profilExigeUnJetonValide() {
        assertEquals(401, Api.get("/auth/me", null).status());
        assertEquals(401, Api.get("/auth/me", "jeton.invalide.xyz").status());
    }

    @Test
    void deconnexionInvalideLeJeton() {
        String jeton = Api.jeton(Api.CHARGEUR, Api.MDP_DEMO);
        assertEquals(200, Api.get("/auth/me", jeton).status());

        assertEquals(204, Api.post("/auth/logout", jeton, null).status());
        assertEquals(401, Api.get("/auth/me", jeton).status(), "le jeton révoqué ne doit plus fonctionner");
        assertEquals(401, Api.post("/auth/logout", null, null).status());
    }

    @Test
    void inscriptionCreeUneEntrepriseEnAttenteEtLeMotDePasseFonctionne() {
        String suffixe = Api.suffixeUnique();
        Api.Reponse r = Api.post("/auth/register", null, Api.inscription("TRANSPORTEUR", suffixe, "MotDePasse2026"));
        assertEquals(201, r.status(), r.corps());
        JsonObject profil = r.json();
        assertEquals("TRANSPORTEUR", profil.getString("role"));
        assertEquals("EN_ATTENTE", profil.getJsonObject("entreprise").getString("statut"));
        assertFalse(r.corps().contains("MotDePasse2026"), "le mot de passe ne doit jamais être renvoyé");

        String email = "IT." + suffixe.toUpperCase() + "@TEST.FRETOPTIM.LOCAL";
        assertEquals(200, Api.connexion(email, "MotDePasse2026").status(), "connexion insensible à la casse");
    }

    @Test
    void inscriptionCommeAdminImpossible() {
        Api.Reponse r = Api.post("/auth/register", null, Api.inscription("ADMIN", Api.suffixeUnique(), "MotDePasse2026"));
        assertEquals(400, r.status(), r.corps());
        assertTrue(r.corps().contains("typeEntreprise"));
    }

    @Test
    void inscriptionAvecChampsInvalides() {
        String corps = Json.createObjectBuilder()
                .add("typeEntreprise", "CHARGEUR")
                .add("email", "pas-un-email")
                .add("motDePasse", "court")
                .build().toString();
        Api.Reponse r = Api.post("/auth/register", null, corps);
        assertEquals(400, r.status());
        String details = r.json().getJsonArray("details").toString();
        assertTrue(details.contains("email") && details.contains("motDePasse") && details.contains("raisonSociale"), details);
    }

    @Test
    void inscriptionAvecEmailDejaUtiliseRefusee() {
        String suffixe = Api.suffixeUnique();
        String corps = Api.inscription("CHARGEUR", suffixe, "MotDePasse2026");
        assertEquals(201, Api.post("/auth/register", null, corps).status());

        String memeEmailAutreRc = corps.replace("IT-RC-" + suffixe, "IT-RC2-" + suffixe);
        Api.Reponse r = Api.post("/auth/register", null, memeEmailAutreRc);
        assertEquals(409, r.status());
        assertEquals("EMAIL_DEJA_UTILISE", r.json().getString("code"));

        Api.Reponse emailDemo = Api.post("/auth/register", null,
                Api.inscription("CHARGEUR", Api.suffixeUnique(), "MotDePasse2026")
                        .replaceAll("\"email\":\"[^\"]+\"", "\"email\":\"ensiasd@admin.com\""));
        assertEquals(409, emailDemo.status(), "même e-mail qu'un compte existant, casse différente");
    }
}
