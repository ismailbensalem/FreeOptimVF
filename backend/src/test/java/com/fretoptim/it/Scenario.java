package com.fretoptim.it;

import jakarta.json.Json;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Briques réutilisables pour préparer offres et missions via l'API (scénario tomates Agadir → Casablanca). */
final class Scenario {

    static final LocalDate J = DemandeIT.AUJOURDHUI;
    static String admin, chargeur, transporteur;

    private Scenario() {
    }

    static synchronized void preparer() {
        if (admin != null) {
            return;
        }
        DemandeIT.preparer();
        FlotteIT.preparer();
        admin = DemandeIT.admin;
        chargeur = DemandeIT.chargeur;
        transporteur = FlotteIT.transporteur;
        Api.neutraliserPiecesObligatoires(admin, "CAMION");
    }

    /** Camion frigorifique de 20 t (transporteur donné) avec une disponibilité à Agadir de J à J+10. */
    static long camionDisponible(String jetonTransporteur) {
        long c = FlotteIT.creerCamion(jetonTransporteur, "20000");
        Api.Reponse d = Api.post("/availabilities", jetonTransporteur, FlotteIT.dispo(c, J, J.plusDays(10), 20000).build().toString());
        assertEquals(201, d.status(), d.corps());
        return c;
    }

    /** Nouveau transporteur dont l'entreprise est validée par l'admin ; renvoie son jeton. */
    static String transporteurValide() {
        String s = Api.suffixeUnique();
        long e = Api.post("/auth/register", null, Api.inscription("TRANSPORTEUR", s, "MotDePasse2026"))
                .json().getJsonObject("entreprise").getJsonNumber("id").longValue();
        assertEquals(200, Api.post("/admin/companies/" + e + "/validate", admin, null).status());
        return Api.jeton("it." + s + "@test.fretoptim.local", "MotDePasse2026");
    }

    /** Nouveau chargeur validé ; renvoie son jeton. */
    static String chargeurValide() {
        String s = Api.suffixeUnique();
        long e = Api.post("/auth/register", null, Api.inscription("CHARGEUR", s, "MotDePasse2026"))
                .json().getJsonObject("entreprise").getJsonNumber("id").longValue();
        assertEquals(200, Api.post("/admin/companies/" + e + "/validate", admin, null).status());
        return Api.jeton("it." + s + "@test.fretoptim.local", "MotDePasse2026");
    }

    /** Demande de tomates (chargement J+decalage, livraison le lendemain). */
    static long demande(String jetonChargeur, int decalage) {
        Api.Reponse r = Api.post("/transport-requests", jetonChargeur, DemandeIT.tomates(J.plusDays(decalage)).build().toString());
        assertEquals(201, r.status(), r.corps());
        return r.json().getJsonNumber("id").longValue();
    }

    static Api.Reponse offrir(String jetonTransporteur, long demande, long camion, int prix) {
        return Api.post("/transport-requests/" + demande + "/offers", jetonTransporteur, Json.createObjectBuilder()
                .add("camionId", camion).add("prix", prix).add("commentaire", "Départ le matin").build().toString());
    }

    static long offre(String jetonTransporteur, long demande, long camion, int prix) {
        Api.Reponse r = offrir(jetonTransporteur, demande, camion, prix);
        assertEquals(201, r.status(), r.corps());
        return r.json().getJsonNumber("id").longValue();
    }

    /** Demande + offre + acceptation : renvoie {missionId, camionId, demandeId}. */
    static long[] missionAcceptee(String jetonChargeur, String jetonTransporteur) {
        long camion = camionDisponible(jetonTransporteur);
        long d = demande(jetonChargeur, 2);
        long o = offre(jetonTransporteur, d, camion, 4500);
        Api.Reponse r = Api.post("/offers/" + o + "/accept", jetonChargeur, null);
        assertEquals(201, r.status(), r.corps());
        return new long[]{r.json().getJsonNumber("missionId").longValue(), camion, d};
    }

    /** Chauffeur du transporteur, validé par l'admin ; renvoie son id. */
    static long chauffeurValide(String jetonTransporteur) {
        long id = Api.post("/drivers", jetonTransporteur, FlotteIT.chauffeurJson("V" + Api.suffixeUnique(), J.plusYears(2)))
                .json().getJsonNumber("id").longValue();
        assertEquals(200, Api.post("/admin/drivers/" + id + "/validate", admin, null).status());
        return id;
    }
}
