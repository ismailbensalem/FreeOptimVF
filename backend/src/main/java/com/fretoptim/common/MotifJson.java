package com.fretoptim.common;

import jakarta.json.Json;
import jakarta.json.JsonException;
import jakarta.json.JsonReader;
import jakarta.json.JsonString;
import jakarta.json.JsonValue;

import java.io.StringReader;

/**
 * Lecture du corps {"motif": "..."} des refus. Le corps est reçu comme texte brut, pour qu'un appel
 * sans corps (ou sans Content-Type) aboutisse à 400 MOTIF_OBLIGATOIRE plutôt qu'à 415.
 */
public final class MotifJson {

    private MotifJson() {
    }

    /** Motif lu, ou null s'il est absent (la vérification « obligatoire » est faite ensuite). */
    public static String lire(String corps) {
        if (corps == null || corps.isBlank()) {
            return null;
        }
        try (JsonReader reader = Json.createReader(new StringReader(corps))) {
            JsonValue valeur = reader.readObject().get("motif");
            return valeur instanceof JsonString s ? s.getString() : null;
        } catch (JsonException | IllegalStateException e) {
            throw ApiException.badRequest("JSON_INVALIDE", "Le corps doit être de la forme {\"motif\": \"...\"}.");
        }
    }
}
