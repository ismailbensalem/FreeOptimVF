package com.fretoptim.it;

import jakarta.json.Json;
import jakarta.json.JsonObject;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pièces justificatives : types paramétrables, dépôt sécurisé, accès, décisions de l'admin. */
class DocumentIT {

    static final byte[] PDF = ("%PDF-1.4\n1 0 obj << /Type /Catalog >> endobj\ntrailer << /Root 1 0 R >>\n%%EOF\n")
            .getBytes(StandardCharsets.ISO_8859_1);
    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F', 0, 1};
    static final byte[] EXE = {'M', 'Z', (byte) 0x90, 0, 3, 0, 0, 0, 4, 0};

    static String admin;
    static String transporteur;
    static String chargeur;
    static long typeEntreprise;

    @BeforeAll
    static void preparer() {
        admin = Api.jeton(Api.ADMIN, Api.MDP_DEMO);
        transporteur = Api.jeton(Api.TRANSPORTEUR, Api.MDP_DEMO);
        chargeur = Api.jeton(Api.CHARGEUR, Api.MDP_DEMO);
        typeEntreprise = creerType("ENTREPRISE", true);
    }

    /** Crée un type de pièce (code unique) et renvoie son id. */
    static long creerType(String cible, boolean obligatoire) {
        String code = "IT_" + cible + "_" + Api.suffixeUnique().toUpperCase();
        Api.Reponse r = Api.post("/admin/document-types", admin, Json.createObjectBuilder()
                .add("code", code).add("libelle", "Pièce de test " + code).add("cible", cible)
                .add("obligatoire", obligatoire).build().toString());
        assertEquals(201, r.status(), r.corps());
        return r.json().getJsonNumber("id").longValue();
    }

    static Api.Reponse deposer(String jeton, long typeId, String nom, byte[] contenu) {
        return Api.multipart("/documents", jeton, Map.of("typeDocumentId", String.valueOf(typeId)), nom, contenu);
    }

    static long deposerPdf(String jeton) {
        Api.Reponse r = deposer(jeton, typeEntreprise, "registre commerce.pdf", PDF);
        assertEquals(201, r.status(), r.corps());
        return r.json().getJsonNumber("id").longValue();
    }

    // ---------------------------------------------------------------- types de pièces

    @Test
    void seulLAdminGereLesTypesDePieces() {
        String corps = "{\"code\":\"IT_INTERDIT\",\"libelle\":\"x\",\"cible\":\"ENTREPRISE\",\"obligatoire\":false}";
        assertEquals(403, Api.post("/admin/document-types", transporteur, corps).status());
        assertEquals(403, Api.post("/admin/document-types", chargeur, corps).status());
        assertEquals(401, Api.post("/admin/document-types", null, corps).status());
        assertEquals(403, Api.get("/admin/document-types", chargeur).status());

        Api.Reponse liste = Api.get("/document-types?cible=ENTREPRISE", transporteur);
        assertEquals(200, liste.status());
        assertTrue(liste.corps().contains("\"id\":" + typeEntreprise + ","), "type actif visible par les entreprises");
    }

    @Test
    void creationDeTypeValideeEtCodeUnique() {
        Api.Reponse invalide = Api.post("/admin/document-types", admin,
                "{\"code\":\"minuscules\",\"libelle\":\"\",\"cible\":\"AUTRE\"}");
        assertEquals(400, invalide.status());
        String details = invalide.json().getJsonArray("details").toString();
        assertTrue(details.contains("code") && details.contains("libelle") && details.contains("cible"), details);

        String code = "IT_DOUBLON_" + Api.suffixeUnique().toUpperCase();
        String corps = "{\"code\":\"" + code + "\",\"libelle\":\"Doublon\",\"cible\":\"ENTREPRISE\",\"obligatoire\":false}";
        assertEquals(201, Api.post("/admin/document-types", admin, corps).status());
        assertEquals(409, Api.post("/admin/document-types", admin, corps).status());
    }

    @Test
    void typeDesactiveNAcceptePlusDeDepot() {
        long type = creerType("ENTREPRISE", false);
        Api.Reponse maj = Api.put("/admin/document-types/" + type, admin,
                "{\"libelle\":\"Désactivé\",\"obligatoire\":false,\"actif\":false}");
        assertEquals(200, maj.status(), maj.corps());
        assertFalse(maj.json().getBoolean("actif"));

        Api.Reponse r = deposer(transporteur, type, "a.pdf", PDF);
        assertEquals(400, r.status());
        assertEquals("TYPE_DOCUMENT_INCONNU", r.json().getString("code"));
    }

    // ---------------------------------------------------------------- dépôt

    @Test
    void depotValideEnAttenteEtVisibleDansMesDocuments() {
        Api.Reponse r = deposer(transporteur, typeEntreprise, "Registré du commerce.pdf", PDF);
        assertEquals(201, r.status(), r.corps());
        JsonObject d = r.json();
        assertEquals("EN_ATTENTE", d.getString("statut"));
        assertEquals("application/pdf", d.getString("typeMime"));
        assertEquals(PDF.length, d.getJsonNumber("tailleOctets").intValue());
        assertEquals("Registré du commerce.pdf", d.getString("nomOriginal"));
        assertFalse(r.corps().contains("nomStockage"), "le nom de stockage ne doit jamais être exposé");

        Api.Reponse mes = Api.get("/documents", transporteur);
        assertEquals(200, mes.status());
        assertTrue(mes.corps().contains("\"id\":" + d.getJsonNumber("id") + ","));
    }

    @Test
    void fichierTropGrosRefuse() {
        byte[] gros = Arrays.copyOf(PDF, 5 * 1024 * 1024 + 1); // 5 Mo + 1 octet, signature PDF valide
        Api.Reponse r = deposer(transporteur, typeEntreprise, "gros.pdf", gros);
        assertEquals(400, r.status(), r.corps());
        assertEquals("FICHIER_TROP_GROS", r.json().getString("code"));
    }

    @Test
    void fichierExactementALaLimiteAccepte() {
        byte[] limite = Arrays.copyOf(PDF, 5 * 1024 * 1024);
        assertEquals(201, deposer(transporteur, typeEntreprise, "limite.pdf", limite).status());
    }

    @Test
    void typeDeFichierInterditRefuse() {
        Api.Reponse exeRenomme = deposer(transporteur, typeEntreprise, "facture.pdf", EXE);
        assertEquals(400, exeRenomme.status());
        assertEquals("TYPE_FICHIER_INTERDIT", exeRenomme.json().getString("code"));

        Api.Reponse mauvaiseExtension = deposer(transporteur, typeEntreprise, "registre.exe", PDF);
        assertEquals(400, mauvaiseExtension.status());
        assertEquals("TYPE_FICHIER_INTERDIT", mauvaiseExtension.json().getString("code"));

        Api.Reponse vide = deposer(transporteur, typeEntreprise, "vide.pdf", new byte[0]);
        assertEquals(400, vide.status());
    }

    @Test
    void depotSansFichierOuSansTypeRefuse() {
        Api.Reponse sansFichier = Api.multipart("/documents", transporteur,
                Map.of("typeDocumentId", String.valueOf(typeEntreprise)), null, null);
        assertEquals(400, sansFichier.status(), sansFichier.corps());

        Api.Reponse sansType = Api.multipart("/documents", transporteur, Map.of(), "a.pdf", PDF);
        assertEquals(400, sansType.status(), sansType.corps());
    }

    @Test
    void cibleNonDisponibleALaCeStade() {
        // Les pièces de marchandise se déposeront avec les demandes de transport (lot suivant).
        long typeMarchandise = creerType("MARCHANDISE", false);
        Api.Reponse r = deposer(transporteur, typeMarchandise, "certificat.pdf", PDF);
        assertEquals(400, r.status());
        assertEquals("CIBLE_NON_DISPONIBLE", r.json().getString("code"));
    }

    @Test
    void adminEtAnonymeNePeuventPasDeposer() {
        assertEquals(403, deposer(admin, typeEntreprise, "a.pdf", PDF).status());
        assertEquals(401, deposer(null, typeEntreprise, "a.pdf", PDF).status());
    }

    // ---------------------------------------------------------------- accès aux fichiers

    @Test
    void seulsLeProprietaireEtLAdminPeuventTelecharger() {
        long id = deposerPdf(transporteur);

        HttpResponse<byte[]> proprietaire = Api.telecharger("/documents/" + id + "/file", transporteur);
        assertEquals(200, proprietaire.statusCode());
        assertArrayEquals(PDF, proprietaire.body());
        assertEquals("application/pdf", proprietaire.headers().firstValue("Content-Type").orElse(""));
        assertTrue(proprietaire.headers().firstValue("Content-Disposition").orElse("").startsWith("attachment"));
        assertEquals("nosniff", proprietaire.headers().firstValue("X-Content-Type-Options").orElse(""));

        assertEquals(200, Api.telecharger("/documents/" + id + "/file", admin).statusCode());
        assertEquals(404, Api.telecharger("/documents/" + id + "/file", chargeur).statusCode(),
                "une autre entreprise ne doit même pas savoir que le document existe");
        assertEquals(401, Api.telecharger("/documents/" + id + "/file", null).statusCode());
        assertEquals(404, Api.telecharger("/documents/999999999/file", admin).statusCode());

        assertFalse(Api.get("/documents", chargeur).corps().contains("\"id\":" + id + ","),
                "le document ne doit pas apparaître dans la liste d'une autre entreprise");
    }

    // ---------------------------------------------------------------- décisions de l'admin

    @Test
    void refusSansMotifImpossiblePuisRefusEtValidationTraces() {
        long aRefuser = deposerPdf(transporteur);
        for (String corps : new String[]{null, "{}", "{\"motif\":\"   \"}"}) {
            Api.Reponse r = Api.post("/admin/documents/" + aRefuser + "/reject", admin, corps);
            assertEquals(400, r.status(), String.valueOf(corps));
            assertEquals("MOTIF_OBLIGATOIRE", r.json().getString("code"));
        }

        Api.Reponse refus = Api.post("/admin/documents/" + aRefuser + "/reject", admin, "{\"motif\":\"Document illisible\"}");
        assertEquals(200, refus.status(), refus.corps());
        assertEquals("REFUSE", refus.json().getString("statut"));
        assertEquals("Document illisible", refus.json().getString("motif"));
        assertEquals(409, Api.post("/admin/documents/" + aRefuser + "/validate", admin, null).status());

        long aValider = deposerPdf(transporteur);
        Api.Reponse validation = Api.post("/admin/documents/" + aValider + "/validate", admin, null);
        assertEquals(200, validation.status());
        assertEquals("VALIDE", validation.json().getString("statut"));
        assertEquals(Api.ADMIN, validation.json().getString("validateur"));

        String audit = Api.get("/admin/audit?size=100", admin).corps();
        assertTrue(audit.contains("REFUS_DOCUMENT") && audit.contains("VALIDATION_DOCUMENT") && audit.contains("DEPOT_DOCUMENT"));
    }

    @Test
    void entreprisesNePeuventPasDeciderSurUnDocument() {
        long id = deposerPdf(transporteur);
        assertEquals(403, Api.post("/admin/documents/" + id + "/validate", transporteur, null).status());
        assertEquals(403, Api.post("/admin/documents/" + id + "/reject", chargeur, "{\"motif\":\"x\"}").status());
    }

    @Test
    void ficheAdminAfficheDocumentsEtPiecesObligatoiresManquantes() {
        String suffixe = Api.suffixeUnique();
        Api.Reponse inscription = Api.post("/auth/register", null, Api.inscription("CHARGEUR", suffixe, "MotDePasse2026"));
        long entreprise = inscription.json().getJsonObject("entreprise").getJsonNumber("id").longValue();
        String utilisateur = Api.jeton("it." + suffixe + "@test.fretoptim.local", "MotDePasse2026");

        JsonObject avant = Api.get("/admin/companies/" + entreprise, admin).json();
        assertTrue(avant.getJsonArray("piecesObligatoiresManquantes").toString().contains("Pièce de test"),
                "la pièce obligatoire de test doit être signalée manquante");

        Api.Reponse depot = deposer(utilisateur, typeEntreprise, "rc.pdf", PDF);
        long doc = depot.json().getJsonNumber("id").longValue();
        assertEquals(200, Api.post("/admin/documents/" + doc + "/validate", admin, null).status());

        JsonObject apres = Api.get("/admin/companies/" + entreprise, admin).json();
        assertEquals(1, apres.getJsonArray("documents").size());
        String typeLibelle = depot.json().getString("typeLibelle");
        assertFalse(apres.getJsonArray("piecesObligatoiresManquantes").toString().contains(typeLibelle),
                "la pièce validée ne doit plus être signalée manquante");
    }

    // ---------------------------------------------------------------- nouvelle soumission (H15)

    @Test
    void entrepriseRefuseePeutEtreSoumiseANouveau() {
        String suffixe = Api.suffixeUnique();
        Api.Reponse inscription = Api.post("/auth/register", null, Api.inscription("TRANSPORTEUR", suffixe, "MotDePasse2026"));
        long entreprise = inscription.json().getJsonObject("entreprise").getJsonNumber("id").longValue();
        String utilisateur = Api.jeton("it." + suffixe + "@test.fretoptim.local", "MotDePasse2026");

        assertEquals(409, Api.post("/companies/me/resubmit", utilisateur, null).status(), "pas de nouvelle soumission en attente");
        assertEquals(200, Api.post("/admin/companies/" + entreprise + "/reject", admin, "{\"motif\":\"RC manquant\"}").status());

        Api.Reponse r = Api.post("/companies/me/resubmit", utilisateur, null);
        assertEquals(200, r.status(), r.corps());
        assertEquals("EN_ATTENTE", r.json().getJsonObject("entreprise").getString("statut"));
        assertEquals(409, Api.post("/companies/me/resubmit", utilisateur, null).status());

        assertEquals(403, Api.post("/companies/me/resubmit", admin, null).status());
        assertTrue(Api.get("/admin/audit?size=100", admin).corps().contains("RESOUMISSION_ENTREPRISE"));
    }
}
