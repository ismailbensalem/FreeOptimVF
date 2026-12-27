package com.fretoptim.mission;

import com.fretoptim.common.ApiException;
import com.fretoptim.compte.Role;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static com.fretoptim.mission.StatutMission.ANNULEE;
import static com.fretoptim.mission.StatutMission.ATTRIBUEE;
import static com.fretoptim.mission.StatutMission.CHARGEE;
import static com.fretoptim.mission.StatutMission.CLOTUREE;
import static com.fretoptim.mission.StatutMission.EN_TRANSIT;
import static com.fretoptim.mission.StatutMission.LIVREE;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ReglesMissionTest {

    @Test
    void cycleNormal() {
        assertDoesNotThrow(() -> ReglesMission.verifierTransition(ATTRIBUEE, CHARGEE, Role.TRANSPORTEUR, true));
        assertDoesNotThrow(() -> ReglesMission.verifierTransition(CHARGEE, EN_TRANSIT, Role.TRANSPORTEUR, true));
        assertDoesNotThrow(() -> ReglesMission.verifierTransition(EN_TRANSIT, LIVREE, Role.TRANSPORTEUR, true));
        assertDoesNotThrow(() -> ReglesMission.verifierTransition(LIVREE, CLOTUREE, Role.CHARGEUR, true));
    }

    @Test
    void sautsEtRetoursInterdits() {
        assertEquals(409, code(() -> ReglesMission.verifierTransition(ATTRIBUEE, EN_TRANSIT, Role.TRANSPORTEUR, true)));
        assertEquals(409, code(() -> ReglesMission.verifierTransition(ATTRIBUEE, LIVREE, Role.TRANSPORTEUR, true)));
        assertEquals(409, code(() -> ReglesMission.verifierTransition(EN_TRANSIT, CHARGEE, Role.TRANSPORTEUR, true)));
        assertEquals(409, code(() -> ReglesMission.verifierTransition(CLOTUREE, LIVREE, Role.CHARGEUR, true)));
        assertEquals(409, code(() -> ReglesMission.verifierTransition(ANNULEE, CHARGEE, Role.TRANSPORTEUR, true)));
    }

    @Test
    void mauvaisRole() {
        assertEquals(403, code(() -> ReglesMission.verifierTransition(ATTRIBUEE, CHARGEE, Role.CHARGEUR, true)));
        assertEquals(403, code(() -> ReglesMission.verifierTransition(LIVREE, CLOTUREE, Role.TRANSPORTEUR, true)));
    }

    @Test
    void chauffeurObligatoirePourCharger() {
        ApiException e = assertThrows(ApiException.class, () -> ReglesMission.verifierTransition(ATTRIBUEE, CHARGEE, Role.TRANSPORTEUR, false));
        assertEquals("CHAUFFEUR_REQUIS", e.getCode());
    }

    @Test
    void suivantPourChaqueRole() {
        assertEquals(CHARGEE, ReglesMission.suivantPour(ATTRIBUEE, Role.TRANSPORTEUR));
        assertNull(ReglesMission.suivantPour(ATTRIBUEE, Role.CHARGEUR));
        assertEquals(CLOTUREE, ReglesMission.suivantPour(LIVREE, Role.CHARGEUR));
        assertNull(ReglesMission.suivantPour(CLOTUREE, Role.CHARGEUR));
    }

    @Test
    void annulationSeulementAvantChargement() {
        assertDoesNotThrow(() -> ReglesMission.verifierAnnulation(ATTRIBUEE));
        for (StatutMission s : new StatutMission[]{CHARGEE, EN_TRANSIT, LIVREE, CLOTUREE, ANNULEE}) {
            assertEquals(409, code(() -> ReglesMission.verifierAnnulation(s)), s.name());
        }
    }

    @Test
    void evaluationApresLivraisonSeulement() {
        assertDoesNotThrow(() -> ReglesMission.verifierEvaluationPossible(LIVREE));
        assertDoesNotThrow(() -> ReglesMission.verifierEvaluationPossible(CLOTUREE));
        for (StatutMission s : new StatutMission[]{ATTRIBUEE, CHARGEE, EN_TRANSIT, ANNULEE}) {
            assertEquals(409, code(() -> ReglesMission.verifierEvaluationPossible(s)), s.name());
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 6, -1, 10})
    void noteHorsBornesRefusee(int note) {
        assertEquals(400, code(() -> ReglesMission.verifierNote(note)));
    }

    @Test
    void notesValides() {
        for (int n = 1; n <= 5; n++) {
            int note = n;
            assertDoesNotThrow(() -> ReglesMission.verifierNote(note));
        }
        assertEquals(400, code(() -> ReglesMission.verifierNote(null)));
    }

    private static int code(Runnable r) {
        return assertThrows(ApiException.class, r::run).getStatus();
    }
}
