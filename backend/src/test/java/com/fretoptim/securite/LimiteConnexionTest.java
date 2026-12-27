package com.fretoptim.securite;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LimiteConnexionTest {

    static final Instant T0 = Instant.parse("2026-12-25T10:00:00Z");

    @Test
    void bloqueApresCinqEchecsPuisLibereApresLaFenetre() {
        LimiteConnexion l = new LimiteConnexion();
        for (int i = 0; i < 4; i++) {
            l.echec("a@b.ma", T0.plusSeconds(i));
        }
        assertFalse(l.bloque("a@b.ma", T0.plusSeconds(10)), "4 échecs : pas encore bloqué");
        l.echec("a@b.ma", T0.plusSeconds(11));
        assertTrue(l.bloque("a@b.ma", T0.plusSeconds(12)), "5 échecs : bloqué");
        assertFalse(l.bloque("autre@b.ma", T0.plusSeconds(12)), "les autres comptes ne sont pas touchés");
        assertFalse(l.bloque("a@b.ma", T0.plus(LimiteConnexion.FENETRE).plusSeconds(1)), "débloqué après 15 min");
    }

    @Test
    void unSuccesRemetLeCompteurAZero() {
        LimiteConnexion l = new LimiteConnexion();
        for (int i = 0; i < 4; i++) {
            l.echec("a@b.ma", T0);
        }
        l.succes("a@b.ma");
        l.echec("a@b.ma", T0);
        assertFalse(l.bloque("a@b.ma", T0));
    }
}
