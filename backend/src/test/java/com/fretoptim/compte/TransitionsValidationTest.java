package com.fretoptim.compte;

import com.fretoptim.common.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TransitionsValidationTest {

    @Test
    void decisionPossibleSeulementEnAttente() {
        assertDoesNotThrow(() -> TransitionsValidation.verifierDecisionPossible(StatutValidation.EN_ATTENTE));

        ApiException dejaValidee = assertThrows(ApiException.class,
                () -> TransitionsValidation.verifierDecisionPossible(StatutValidation.VALIDE));
        assertEquals(409, dejaValidee.getStatus());
        assertEquals("TRANSITION_INTERDITE", dejaValidee.getCode());

        ApiException dejaRefusee = assertThrows(ApiException.class,
                () -> TransitionsValidation.verifierDecisionPossible(StatutValidation.REFUSE));
        assertEquals(409, dejaRefusee.getStatus());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t\n"})
    void refusSansMotifImpossible(String motif) {
        ApiException e = assertThrows(ApiException.class, () -> TransitionsValidation.motifObligatoire(motif));
        assertEquals(400, e.getStatus());
        assertEquals("MOTIF_OBLIGATOIRE", e.getCode());
    }

    @Test
    void motifNettoyeEtLimite() {
        assertEquals("RC illisible", TransitionsValidation.motifObligatoire("  RC illisible  "));

        ApiException e = assertThrows(ApiException.class,
                () -> TransitionsValidation.motifObligatoire("x".repeat(TransitionsValidation.MOTIF_MAX + 1)));
        assertEquals("MOTIF_TROP_LONG", e.getCode());
    }
}
