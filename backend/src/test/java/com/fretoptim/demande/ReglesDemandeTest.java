package com.fretoptim.demande;

import com.fretoptim.common.ApiException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReglesDemandeTest {

    static final ZoneId CASA = ZoneId.of("Africa/Casablanca");
    static final LocalDate AUJOURDHUI = LocalDate.of(2026, 12, 25);

    @Test
    void datesCoherentesAcceptees() {
        assertDoesNotThrow(() -> ReglesDemande.verifierDates(AUJOURDHUI, AUJOURDHUI, AUJOURDHUI));
        assertDoesNotThrow(() -> ReglesDemande.verifierDates(AUJOURDHUI.plusDays(2), AUJOURDHUI.plusDays(4), AUJOURDHUI));
    }

    @Test
    void chargementPasseRefuse() {
        ApiException e = assertThrows(ApiException.class,
                () -> ReglesDemande.verifierDates(AUJOURDHUI.minusDays(1), AUJOURDHUI, AUJOURDHUI));
        assertEquals("DATE_CHARGEMENT_PASSEE", e.getCode());
    }

    @Test
    void livraisonAvantChargementRefusee() {
        ApiException e = assertThrows(ApiException.class,
                () -> ReglesDemande.verifierDates(AUJOURDHUI.plusDays(3), AUJOURDHUI.plusDays(2), AUJOURDHUI));
        assertEquals("DATES_INCOHERENTES", e.getCode());
    }

    /** D6 : fin du jour de chargement à Casablanca (UTC+1 en hiver comme en été depuis 2018, hors ramadan). */
    @Test
    void expirationAMinuitHeureDeCasablanca() {
        Instant expiration = ReglesDemande.dateExpiration(AUJOURDHUI, CASA);
        assertEquals(LocalDate.of(2026, 12, 26).atStartOfDay(CASA).toInstant(), expiration);

        Instant juste_avant = expiration.minusSeconds(1);  // 25/12 à 23:59:59, heure de Casablanca
        assertFalse(ReglesDemande.estEchue(expiration, juste_avant));
        assertTrue(ReglesDemande.estEchue(expiration, expiration));
        assertTrue(ReglesDemande.estEchue(expiration, expiration.plusSeconds(3600)));
    }

    @Test
    void modificationEtAnnulationSeulementSiPubliee() {
        assertDoesNotThrow(() -> ReglesDemande.verifierModifiable(StatutDemande.PUBLIEE));
        assertDoesNotThrow(() -> ReglesDemande.verifierAnnulable(StatutDemande.PUBLIEE));
        for (StatutDemande s : new StatutDemande[]{StatutDemande.ATTRIBUEE, StatutDemande.EXPIREE, StatutDemande.ANNULEE, StatutDemande.CLOTUREE}) {
            assertEquals(409, assertThrows(ApiException.class, () -> ReglesDemande.verifierModifiable(s)).getStatus(), s.name());
            assertEquals(409, assertThrows(ApiException.class, () -> ReglesDemande.verifierAnnulable(s)).getStatus(), s.name());
        }
    }
}
