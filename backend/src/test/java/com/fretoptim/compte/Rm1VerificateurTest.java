package com.fretoptim.compte;

import com.fretoptim.common.ApiException;
import com.fretoptim.referentiel.Ville;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** RM1 : seules les entreprises validées peuvent publier une demande ou faire une offre. */
class Rm1VerificateurTest {

    private final Rm1Verificateur rm1 = new Rm1Verificateur();

    private static Utilisateur utilisateurDe(Entreprise e, Role role) {
        return new Utilisateur("x@test.ma", "hash", "Test", role, e);
    }

    private static Entreprise entreprise(TypeEntreprise type) {
        return new Entreprise("Test SARL", "RC-1", "0600000000", null, null, new Ville(), type);
    }

    @Test
    void entrepriseValideeAutorisee() {
        Entreprise e = entreprise(TypeEntreprise.TRANSPORTEUR);
        e.valider(null, Instant.now());
        assertSame(e, rm1.exigerEntrepriseValidee(utilisateurDe(e, Role.TRANSPORTEUR)));
    }

    @Test
    void entrepriseEnAttenteRefusee() {
        ApiException ex = assertThrows(ApiException.class,
                () -> rm1.exigerEntrepriseValidee(utilisateurDe(entreprise(TypeEntreprise.CHARGEUR), Role.CHARGEUR)));
        assertEquals(403, ex.getStatus());
        assertEquals("ENTREPRISE_NON_VALIDEE", ex.getCode());
    }

    @Test
    void entrepriseRefuseeRefusee() {
        Entreprise e = entreprise(TypeEntreprise.CHARGEUR);
        e.refuser(null, "Documents incomplets", Instant.now());
        ApiException ex = assertThrows(ApiException.class, () -> rm1.exigerEntrepriseValidee(utilisateurDe(e, Role.CHARGEUR)));
        assertEquals("ENTREPRISE_NON_VALIDEE", ex.getCode());
    }

    @Test
    void adminSansEntrepriseRefuse() {
        ApiException ex = assertThrows(ApiException.class, () -> rm1.exigerEntrepriseValidee(utilisateurDe(null, Role.ADMIN)));
        assertEquals(403, ex.getStatus());
        assertEquals("ENTREPRISE_REQUISE", ex.getCode());
    }
}
