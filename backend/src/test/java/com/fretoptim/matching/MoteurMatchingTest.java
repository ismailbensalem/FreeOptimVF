package com.fretoptim.matching;

import com.fretoptim.matching.MoteurMatching.Camion;
import com.fretoptim.matching.MoteurMatching.Critere;
import com.fretoptim.matching.MoteurMatching.Demande;
import com.fretoptim.matching.MoteurMatching.Dispo;
import com.fretoptim.matching.MoteurMatching.Evaluation;
import com.fretoptim.matching.MoteurMatching.Periode;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Cas limites demandés par le cahier (prompt 8). Scénario de base : 12 t de tomates Agadir → Casablanca. */
class MoteurMatchingTest {

    static final LocalDate J = LocalDate.of(2026, 12, 25);
    static final long AGADIR = 1, CASA = 2, RABAT = 3, FRIGO = 10, PLATEAU = 11;

    static Demande tomates(String poids) {
        return new Demande(1L, Set.of(FRIGO), null, new BigDecimal(poids), null, AGADIR, CASA, J.plusDays(2), J.plusDays(3));
    }

    static Dispo dispo(LocalDate debut, LocalDate fin, String capacite) {
        return new Dispo(100L, AGADIR, null, debut, fin, new BigDecimal(capacite));
    }

    static Camion camion(long type, String capacite, boolean actif, boolean valide, List<String> pieces, List<Dispo> dispos, List<Periode> missions) {
        return new Camion(50L, type, type == FRIGO ? "Frigorifique" : "Plateau", new BigDecimal(capacite), new BigDecimal("60"),
                actif, valide, pieces, dispos, missions);
    }

    static Camion frigo20t() {
        return camion(FRIGO, "20000", true, true, List.of(), List.of(dispo(J, J.plusDays(5), "20000")), List.of());
    }

    static Critere critere(Evaluation e, String code) {
        return e.criteres().stream().filter(c -> c.code().equals(code)).findFirst().orElseThrow();
    }

    @Test
    void scenarioDeReferenceCompatible() {
        Evaluation e = MoteurMatching.evaluer(tomates("12000"), frigo20t(), J);
        assertTrue(e.compatible(), e.criteres().toString());
        assertEquals(100L, e.disponibiliteId());
        assertEquals(6, e.criteres().size());
    }

    @Test
    void capaciteExactementEgaleCompatible() {
        assertTrue(MoteurMatching.evaluer(tomates("20000"), frigo20t(), J).compatible());
    }

    @Test
    void capaciteInsuffisanteExclue() {
        Evaluation e = MoteurMatching.evaluer(tomates("20000.01"), frigo20t(), J);
        assertFalse(e.compatible());
        assertFalse(critere(e, "C2").ok());
        assertTrue(critere(e, "C2").detail().contains("Capacité du camion"));
    }

    @Test
    void capaciteDisponibleInsuffisanteExclue() {
        Camion c = camion(FRIGO, "20000", true, true, List.of(), List.of(dispo(J, J.plusDays(5), "8000")), List.of());
        Evaluation e = MoteurMatching.evaluer(tomates("12000"), c, J);
        assertFalse(critere(e, "C2").ok());
        assertTrue(critere(e, "C2").detail().contains("Capacité disponible"));
    }

    @Test
    void volumeInsuffisantExclu() {
        Demande d = new Demande(1L, Set.of(FRIGO), null, new BigDecimal("1000"), new BigDecimal("80"), AGADIR, CASA, J.plusDays(2), J.plusDays(3));
        assertFalse(critere(MoteurMatching.evaluer(d, frigo20t(), J), "C2").ok());
    }

    @Test
    void mauvaisTypeDeCamionExclu() {
        Camion plateau = camion(PLATEAU, "20000", true, true, List.of(), List.of(dispo(J, J.plusDays(5), "20000")), List.of());
        Evaluation e = MoteurMatching.evaluer(tomates("12000"), plateau, J);
        assertFalse(e.compatible());
        assertFalse(critere(e, "C1").ok());
    }

    @Test
    void typeExigeDifferentExclu() {
        Demande d = new Demande(1L, Set.of(FRIGO, PLATEAU), PLATEAU, new BigDecimal("1000"), null, AGADIR, CASA, J.plusDays(2), J.plusDays(3));
        assertFalse(critere(MoteurMatching.evaluer(d, frigo20t(), J), "C1").ok());
    }

    @Test
    void autreVilleDeDepartOuDestinationExclue() {
        Camion rabat = camion(FRIGO, "20000", true, true, List.of(),
                List.of(new Dispo(100L, RABAT, null, J, J.plusDays(5), new BigDecimal("20000"))), List.of());
        assertFalse(critere(MoteurMatching.evaluer(tomates("12000"), rabat, J), "C3").ok());

        Camion versRabat = camion(FRIGO, "20000", true, true, List.of(),
                List.of(new Dispo(100L, AGADIR, RABAT, J, J.plusDays(5), new BigDecimal("20000"))), List.of());
        assertFalse(critere(MoteurMatching.evaluer(tomates("12000"), versRabat, J), "C3").ok());

        Camion versCasa = camion(FRIGO, "20000", true, true, List.of(),
                List.of(new Dispo(100L, AGADIR, CASA, J, J.plusDays(5), new BigDecimal("20000"))), List.of());
        assertTrue(MoteurMatching.evaluer(tomates("12000"), versCasa, J).compatible());
    }

    @Test
    void chargementHorsDisponibiliteExclu() {
        Camion c = camion(FRIGO, "20000", true, true, List.of(), List.of(dispo(J, J.plusDays(1), "20000")), List.of());
        assertFalse(critere(MoteurMatching.evaluer(tomates("12000"), c, J), "C4").ok());
    }

    @Test
    void disponibiliteExpireeExclue() {
        Camion c = camion(FRIGO, "20000", true, true, List.of(), List.of(dispo(J.minusDays(5), J.minusDays(1), "20000")), List.of());
        Evaluation e = MoteurMatching.evaluer(tomates("12000"), c, J);
        assertFalse(critere(e, "C4").ok());
        assertTrue(critere(e, "C4").detail().contains("terminée"));
    }

    @Test
    void sansDisponibiliteExclu() {
        Camion c = camion(FRIGO, "20000", true, true, List.of(), List.of(), List.of());
        Evaluation e = MoteurMatching.evaluer(tomates("12000"), c, J);
        assertFalse(e.compatible());
        assertFalse(critere(e, "C3").ok());
    }

    /** RM3 : périodes bornes incluses ; des dates qui se touchent se chevauchent (H13). */
    @Test
    void datesQuiSeTouchentEtChevauchement() {
        assertTrue(MoteurMatching.chevauche(J, J.plusDays(2), J.plusDays(2), J.plusDays(4)), "se touchent le même jour");
        assertTrue(MoteurMatching.chevauche(J, J.plusDays(5), J.plusDays(2), J.plusDays(3)), "inclusion");
        assertFalse(MoteurMatching.chevauche(J, J.plusDays(1), J.plusDays(2), J.plusDays(3)), "consécutives sans jour commun");

        Camion touche = camion(FRIGO, "20000", true, true, List.of(), List.of(dispo(J, J.plusDays(5), "20000")),
                List.of(new Periode(J, J.plusDays(2))));
        Evaluation e = MoteurMatching.evaluer(tomates("12000"), touche, J);
        assertFalse(critere(e, "C5").ok());

        Camion libre = camion(FRIGO, "20000", true, true, List.of(), List.of(dispo(J, J.plusDays(5), "20000")),
                List.of(new Periode(J, J.plusDays(1))));
        assertTrue(MoteurMatching.evaluer(tomates("12000"), libre, J).compatible());
    }

    @Test
    void camionIndisponibleExclu() {
        Camion c = camion(FRIGO, "20000", false, true, List.of(), List.of(dispo(J, J.plusDays(5), "20000")), List.of());
        assertFalse(critere(MoteurMatching.evaluer(tomates("12000"), c, J), "C5").ok());
    }

    @Test
    void compteNonValideOuPiecesManquantesExclu() {
        Camion nonValide = camion(FRIGO, "20000", true, false, List.of(), List.of(dispo(J, J.plusDays(5), "20000")), List.of());
        assertFalse(critere(MoteurMatching.evaluer(tomates("12000"), nonValide, J), "C6").ok());

        Camion pieces = camion(FRIGO, "20000", true, true, List.of("Carte grise"), List.of(dispo(J, J.plusDays(5), "20000")), List.of());
        Critere c6 = critere(MoteurMatching.evaluer(tomates("12000"), pieces, J), "C6");
        assertFalse(c6.ok());
        assertTrue(c6.detail().contains("Carte grise"));
    }

    @Test
    void laMeilleureDisponibiliteEstRetenue() {
        Camion c = camion(FRIGO, "20000", true, true, List.of(), List.of(
                new Dispo(1L, RABAT, null, J, J.plusDays(5), new BigDecimal("20000")),
                new Dispo(2L, AGADIR, null, J, J.plusDays(5), new BigDecimal("20000"))), List.of());
        Evaluation e = MoteurMatching.evaluer(tomates("12000"), c, J);
        assertTrue(e.compatible());
        assertEquals(2L, e.disponibiliteId());
    }
}
