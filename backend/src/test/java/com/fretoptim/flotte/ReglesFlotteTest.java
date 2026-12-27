package com.fretoptim.flotte;

import com.fretoptim.common.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReglesFlotteTest {

    static final LocalDate AUJOURDHUI = LocalDate.of(2026, 12, 25);
    static final BigDecimal CAMION_20T = new BigDecimal("20000");

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "12345-A-6          | 12345-A-6",
            "  12345 - a - 6    | 12345-A-6",
            "12345   a   6      | 12345 A 6",
            "ww-123-ab          | WW-123-AB",
    })
    void immatriculationNormalisee(String brute, String attendue) {
        assertEquals(attendue, ReglesFlotte.normaliserImmatriculation(brute));
    }

    @Test
    void identifiantNormalise() {
        assertEquals("AB 123456", ReglesFlotte.normaliserIdentifiant("  ab   123456 "));
        assertEquals(null, ReglesFlotte.normaliserIdentifiant(null));
    }

    @Test
    void disponibiliteCoherenteAcceptee() {
        assertDoesNotThrow(() -> ReglesFlotte.verifierDisponibilite(AUJOURDHUI, AUJOURDHUI.plusDays(3),
                new BigDecimal("12000"), CAMION_20T, AUJOURDHUI));
        // un seul jour, aujourd'hui, capacité exactement égale à celle du camion
        assertDoesNotThrow(() -> ReglesFlotte.verifierDisponibilite(AUJOURDHUI, AUJOURDHUI,
                CAMION_20T, CAMION_20T, AUJOURDHUI));
        // commencée hier, se termine aujourd'hui : encore valable
        assertDoesNotThrow(() -> ReglesFlotte.verifierDisponibilite(AUJOURDHUI.minusDays(1), AUJOURDHUI,
                CAMION_20T, CAMION_20T, AUJOURDHUI));
    }

    @Test
    void finAvantDebutRefusee() {
        ApiException e = assertThrows(ApiException.class, () -> ReglesFlotte.verifierDisponibilite(
                AUJOURDHUI.plusDays(5), AUJOURDHUI.plusDays(4), CAMION_20T, CAMION_20T, AUJOURDHUI));
        assertEquals("DATES_INCOHERENTES", e.getCode());
        assertEquals(400, e.getStatus());
    }

    @Test
    void disponibiliteTermineeRefusee() {
        ApiException e = assertThrows(ApiException.class, () -> ReglesFlotte.verifierDisponibilite(
                AUJOURDHUI.minusDays(5), AUJOURDHUI.minusDays(1), CAMION_20T, CAMION_20T, AUJOURDHUI));
        assertEquals("DATES_PASSEES", e.getCode());
    }

    @Test
    void capaciteSuperieureAuCamionRefusee() {
        ApiException e = assertThrows(ApiException.class, () -> ReglesFlotte.verifierDisponibilite(
                AUJOURDHUI, AUJOURDHUI, new BigDecimal("20000.01"), CAMION_20T, AUJOURDHUI));
        assertEquals("CAPACITE_SUPERIEURE", e.getCode());
    }

    @Test
    void expiration() {
        assertTrue(ReglesFlotte.expiree(AUJOURDHUI.minusDays(1), AUJOURDHUI));
        assertFalse(ReglesFlotte.expiree(AUJOURDHUI, AUJOURDHUI));
    }
}
