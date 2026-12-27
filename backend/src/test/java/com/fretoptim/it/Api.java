package com.fretoptim.it;

import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;
import jakarta.json.JsonStructure;

import java.io.IOException;
import java.io.StringReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** Petit client HTTP pour les tests d'intégration (application réellement déployée sur WildFly). */
final class Api {

    static final String BASE = System.getProperty("it.baseUrl", "http://localhost:8080/fretoptim") + "/api";
    static final String MDP_DEMO = "ENSIASD2026";
    static final String ADMIN = "ENSIASD@admin.com";
    static final String CHARGEUR = "ENSIASD@CHARGEUR.com";
    static final String TRANSPORTEUR = "ENSIASD@TRANSPORTEUR.com";

    private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    record Reponse(int status, String corps) {
        JsonObject json() {
            try (JsonReader r = Json.createReader(new StringReader(corps))) {
                JsonStructure s = r.read();
                return s.asJsonObject();
            }
        }
    }

    private Api() {
    }

    static Reponse get(String chemin, String jeton) {
        return envoyer(HttpRequest.newBuilder(URI.create(BASE + chemin)).GET(), jeton);
    }

    static Reponse post(String chemin, String jeton, String json) {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(BASE + chemin))
                .POST(json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json));
        if (json != null) {
            b.header("Content-Type", "application/json");
        }
        return envoyer(b, jeton);
    }

    static Reponse patch(String chemin, String jeton, String json) {
        return envoyer(HttpRequest.newBuilder(URI.create(BASE + chemin))
                .method("PATCH", HttpRequest.BodyPublishers.ofString(json)).header("Content-Type", "application/json"), jeton);
    }

    static Reponse delete(String chemin, String jeton) {
        return envoyer(HttpRequest.newBuilder(URI.create(BASE + chemin)).DELETE(), jeton);
    }

    static Reponse put(String chemin, String jeton, String json) {
        return envoyer(HttpRequest.newBuilder(URI.create(BASE + chemin))
                .PUT(HttpRequest.BodyPublishers.ofString(json)).header("Content-Type", "application/json"), jeton);
    }

    /** Envoi multipart/form-data : champs texte + un fichier (champ « fichier »). */
    static Reponse multipart(String chemin, String jeton, java.util.Map<String, String> champs,
                             String nomFichier, byte[] contenu) {
        String frontiere = "----fretoptim" + System.nanoTime();
        java.io.ByteArrayOutputStream corps = new java.io.ByteArrayOutputStream();
        java.nio.charset.Charset utf8 = java.nio.charset.StandardCharsets.UTF_8;
        champs.forEach((nom, valeur) -> corps.writeBytes(("--" + frontiere + "\r\nContent-Disposition: form-data; name=\""
                + nom + "\"\r\n\r\n" + valeur + "\r\n").getBytes(utf8)));
        if (contenu != null) {
            corps.writeBytes(("--" + frontiere + "\r\nContent-Disposition: form-data; name=\"fichier\"; filename=\""
                    + nomFichier + "\"\r\nContent-Type: application/octet-stream\r\n\r\n").getBytes(utf8));
            corps.writeBytes(contenu);
            corps.writeBytes("\r\n".getBytes(utf8));
        }
        corps.writeBytes(("--" + frontiere + "--\r\n").getBytes(utf8));
        return envoyer(HttpRequest.newBuilder(URI.create(BASE + chemin))
                .header("Content-Type", "multipart/form-data; boundary=" + frontiere)
                .POST(HttpRequest.BodyPublishers.ofByteArray(corps.toByteArray())), jeton);
    }

    /** Téléchargement binaire : statut, octets et en-têtes. */
    static HttpResponse<byte[]> telecharger(String chemin, String jeton) {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(BASE + chemin)).GET().timeout(Duration.ofSeconds(30));
        if (jeton != null) {
            b.header("Authorization", "Bearer " + jeton);
        }
        try {
            return CLIENT.send(b.build(), HttpResponse.BodyHandlers.ofByteArray());
        } catch (IOException e) {
            throw new IllegalStateException("Serveur injoignable sur " + BASE, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private static Reponse envoyer(HttpRequest.Builder b, String jeton) {
        b.header("Accept", "application/json").timeout(Duration.ofSeconds(30));
        if (jeton != null) {
            b.header("Authorization", "Bearer " + jeton);
        }
        try {
            HttpResponse<String> r = CLIENT.send(b.build(), HttpResponse.BodyHandlers.ofString());
            return new Reponse(r.statusCode(), r.body());
        } catch (IOException e) {
            throw new IllegalStateException("Serveur injoignable sur " + BASE + " (WildFly démarré ?)", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    static Reponse connexion(String email, String motDePasse) {
        return post("/auth/login", null, Json.createObjectBuilder()
                .add("email", email).add("motDePasse", motDePasse).build().toString());
    }

    /** Jeton de connexion ; échoue si la connexion ne renvoie pas 200. */
    static String jeton(String email, String motDePasse) {
        Reponse r = connexion(email, motDePasse);
        if (r.status() != 200) {
            throw new AssertionError("Connexion de " + email + " : HTTP " + r.status() + " " + r.corps());
        }
        return r.json().getString("token");
    }

    /** Corps d'inscription avec des valeurs uniques (e-mail et RC). */
    static String inscription(String type, String suffixe, String motDePasse) {
        return Json.createObjectBuilder()
                .add("typeEntreprise", type)
                .add("raisonSociale", "IT " + type + " " + suffixe)
                .add("numeroRC", "IT-RC-" + suffixe)
                .add("telephone", "+212 600 000 000")
                .add("adresse", "1 rue des tests")
                .add("villeId", premiereVille())
                .add("nomComplet", "Testeur " + suffixe)
                .add("email", "it." + suffixe + "@test.fretoptim.local")
                .add("motDePasse", motDePasse)
                .build().toString();
    }

    static long premiereVille() {
        Reponse r = get("/cities", null);
        if (r.status() != 200) {
            throw new AssertionError("GET /cities : HTTP " + r.status());
        }
        try (JsonReader reader = Json.createReader(new StringReader(r.corps()))) {
            return reader.readArray().getJsonObject(0).getJsonNumber("id").longValue();
        }
    }

    /**
     * Rend facultatives les pièces obligatoires d'une cible (base de TEST uniquement) : les autres classes de tests
     * en créent, ce qui rendrait sinon tout camion incompatible (critère C6) dans les tests de matching et d'offres.
     */
    static void neutraliserPiecesObligatoires(String jetonAdmin, String cible) {
        Reponse r = get("/admin/document-types", jetonAdmin);
        try (JsonReader reader = Json.createReader(new StringReader(r.corps()))) {
            for (jakarta.json.JsonValue v : reader.readArray()) {
                JsonObject t = v.asJsonObject();
                if (cible.equals(t.getString("cible")) && t.getBoolean("obligatoire") && t.getBoolean("actif")) {
                    put("/admin/document-types/" + t.getJsonNumber("id"), jetonAdmin, Json.createObjectBuilder()
                            .add("libelle", t.getString("libelle")).add("obligatoire", false).add("actif", true).build().toString());
                }
            }
        }
    }

    static String suffixeUnique() {
        return Long.toString(System.nanoTime(), 36);
    }
}
