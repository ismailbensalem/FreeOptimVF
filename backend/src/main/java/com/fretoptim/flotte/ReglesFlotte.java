package com.fretoptim.flotte;

import com.fretoptim.common.ApiException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;

/**
 * Contrôles de cohérence de la flotte (cahier, prompt 6 : formats, valeurs positives, dates cohérentes).
 * Classe pure, testée unitairement (ReglesFlotteTest).
 */
public final class ReglesFlotte {

    private ReglesFlotte() {
    }

    /**
     * Immatriculation normalisée : majuscules, espaces multiples réduits, espaces autour des tirets retirés.
     * « 12345 - a - 6 » et « 12345-A-6 » donnent la même valeur (unicité fiable).
     */
    public static String normaliserImmatriculation(String brute) {
        if (brute == null) {
            return null;
        }
        return brute.trim()
                .toUpperCase(Locale.ROOT)
                .replaceAll("\\s*-\\s*", "-")
                .replaceAll("\\s+", " ");
    }

    /** Même chose pour un numéro de permis ou d'identité. */
    public static String normaliserIdentifiant(String brut) {
        return brut == null ? null : brut.trim().toUpperCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    /**
     * Disponibilité cohérente :
     * - fin ≥ début ;
     * - fin non passée (une disponibilité terminée n'a pas de sens à la création ou à la modification) ;
     * - capacité disponible ≤ capacité utile du camion.
     */
    public static void verifierDisponibilite(LocalDate debut, LocalDate fin, BigDecimal capaciteDisponible,
                                             BigDecimal capaciteCamion, LocalDate aujourdhui) {
        if (fin.isBefore(debut)) {
            throw ApiException.badRequest("DATES_INCOHERENTES", "La date de fin doit être égale ou postérieure à la date de début.");
        }
        if (fin.isBefore(aujourdhui)) {
            throw ApiException.badRequest("DATES_PASSEES", "La disponibilité est déjà terminée (date de fin passée).");
        }
        if (capaciteDisponible.compareTo(capaciteCamion) > 0) {
            throw ApiException.badRequest("CAPACITE_SUPERIEURE",
                    "La capacité disponible (" + capaciteDisponible.stripTrailingZeros().toPlainString()
                            + " kg) dépasse la capacité du camion (" + capaciteCamion.stripTrailingZeros().toPlainString() + " kg).");
        }
    }

    /** Une disponibilité est expirée quand sa date de fin est passée. */
    public static boolean expiree(LocalDate fin, LocalDate aujourdhui) {
        return fin.isBefore(aujourdhui);
    }
}
