package com.fretoptim.it;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lot H : en-têtes de sécurité, limite de connexion, validation des entrées, absence d'erreur 500. */
class SecuriteIT {

    @Test
    void enTetesDeSecuriteSurLesReponses() throws Exception {
        HttpResponse<String> r = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create(Api.BASE + "/auth/me")).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(401, r.statusCode());
        assertEquals("nosniff", r.headers().firstValue("X-Content-Type-Options").orElse(""));
        assertEquals("DENY", r.headers().firstValue("X-Frame-Options").orElse(""));
        assertEquals("no-store", r.headers().firstValue("Cache-Control").orElse(""));
        assertTrue(r.headers().firstValue("Content-Security-Policy").orElse("").contains("default-src 'none'"));
        assertFalse(r.body().contains("Exception") || r.body().contains("at com."), "aucune trace technique dans la réponse");
    }

    @Test
    void connexionBloqueeApresCinqEchecs() {
        String s = Api.suffixeUnique();
        Api.post("/auth/register", null, Api.inscription("CHARGEUR", s, "MotDePasse2026"));
        String email = "it." + s + "@test.fretoptim.local";
        for (int i = 0; i < 5; i++) {
            assertEquals(401, Api.connexion(email, "Mauvais" + i).status());
        }
        Api.Reponse bloquee = Api.connexion(email, "MotDePasse2026");
        assertEquals(429, bloquee.status(), "même le bon mot de passe est refusé pendant le blocage");
        assertEquals("TROP_DE_TENTATIVES", bloquee.json().getString("code"));
        assertEquals(429, Api.connexion(email.toUpperCase(), "MotDePasse2026").status(), "insensible à la casse");
        assertEquals(200, Api.connexion(Api.CHARGEUR, Api.MDP_DEMO).status(), "les autres comptes ne sont pas touchés");
    }

    @Test
    void entreesInvalidesRefuseesSansErreurServeur() {
        String admin = Api.jeton(Api.ADMIN, Api.MDP_DEMO);
        String chargeur = Api.jeton(Api.CHARGEUR, Api.MDP_DEMO);
        assertEquals(400, Api.get("/admin/supervision/missions?statut=PIRATE", admin).status());
        assertEquals(400, Api.get("/admin/transport-requests?statut=PIRATE", admin).status());
        assertEquals(400, Api.get("/transport-requests?statut=PIRATE", chargeur).status());
        assertEquals(400, Api.get("/missions?statut=PIRATE", chargeur).status());
        assertEquals(404, Api.get("/transport-requests/abc", chargeur).status());
        assertEquals(404, Api.get("/missions/abc", chargeur).status());
        assertEquals(400, Api.post("/transport-requests", chargeur, "{ceci n'est pas du json").status());
        assertEquals(400, Api.post("/auth/login", null, "[]").status());

        // tentative d'injection SQL dans la recherche : traitée comme un simple texte
        String injection = URLEncoder.encode("' OR 1=1 --", StandardCharsets.UTF_8);
        Api.Reponse r = Api.get("/admin/companies?q=" + injection, admin);
        assertEquals(200, r.status());
        assertEquals(0, r.json().getJsonNumber("total").longValue());
    }

    @Test
    void contenuHtmlStockeCommeTexte() {
        String s = Api.suffixeUnique();
        Api.Reponse r = Api.post("/auth/register", null, Api.inscription("TRANSPORTEUR", s, "MotDePasse2026")
                .replace("\"raisonSociale\":\"IT TRANSPORTEUR " + s + "\"", "\"raisonSociale\":\"<script>alert(1)</script> " + s + "\""));
        assertEquals(201, r.status(), r.corps());
        // L'API renvoie le texte tel quel dans du JSON ; l'interface React l'affiche comme du texte (jamais interprété).
        assertTrue(r.json().getJsonObject("entreprise").getString("raisonSociale").startsWith("<script>"));
    }
}
