package com.fretoptim.securite;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtCodecTest {

    private static final byte[] SECRET = "un-secret-de-test-suffisamment-long-0123456789".getBytes(StandardCharsets.UTF_8);
    private static final Instant T0 = Instant.parse("2026-12-25T10:00:00Z");

    private static JwtCodec codecA(Instant maintenant) {
        return new JwtCodec(SECRET, Clock.fixed(maintenant, ZoneOffset.UTC));
    }

    @Test
    void jetonValideRestitueLesClaims() {
        JwtCodec.Jeton jeton = codecA(T0).creer(42, "CHARGEUR", Duration.ofHours(8));
        JwtCodec.Claims claims = codecA(T0.plusSeconds(60)).verifier(jeton.valeur()).orElseThrow();

        assertEquals(42, claims.userId());
        assertEquals("CHARGEUR", claims.role());
        assertEquals(jeton.jti(), claims.jti());
        assertEquals(T0.plus(Duration.ofHours(8)), claims.expireLe());
    }

    @Test
    void jetonExpireEstRefuse() {
        JwtCodec.Jeton jeton = codecA(T0).creer(1, "ADMIN", Duration.ofHours(8));
        assertTrue(codecA(T0.plus(Duration.ofHours(8))).verifier(jeton.valeur()).isEmpty(), "refusé à l'instant exact d'expiration");
        assertTrue(codecA(T0.plus(Duration.ofHours(9))).verifier(jeton.valeur()).isEmpty());
    }

    @Test
    void jetonFalsifieEstRefuse() {
        String valeur = codecA(T0).creer(1, "CHARGEUR", Duration.ofHours(1)).valeur();
        String[] parties = valeur.split("\\.");
        // On remplace le rôle par ADMIN sans pouvoir re-signer.
        String payloadFalsifie = Base64.getUrlEncoder().withoutPadding().encodeToString(
                new String(Base64.getUrlDecoder().decode(parties[1]), StandardCharsets.UTF_8)
                        .replace("CHARGEUR", "ADMIN").getBytes(StandardCharsets.UTF_8));
        String falsifie = parties[0] + "." + payloadFalsifie + "." + parties[2];

        assertTrue(codecA(T0).verifier(falsifie).isEmpty());
    }

    @Test
    void jetonSigneAvecUnAutreSecretEstRefuse() {
        JwtCodec autre = new JwtCodec("un-autre-secret-tout-aussi-long-9876543210abc".getBytes(StandardCharsets.UTF_8),
                Clock.fixed(T0, ZoneOffset.UTC));
        String valeur = autre.creer(1, "ADMIN", Duration.ofHours(1)).valeur();
        assertTrue(codecA(T0).verifier(valeur).isEmpty());
    }

    @Test
    void jetonsMalFormesSontRefusesSansException() {
        JwtCodec codec = codecA(T0);
        assertTrue(codec.verifier(null).isEmpty());
        assertTrue(codec.verifier("").isEmpty());
        assertTrue(codec.verifier("abc").isEmpty());
        assertTrue(codec.verifier("a.b.c").isEmpty());
        assertTrue(codec.verifier("%%%.###.!!!").isEmpty());
    }

    @Test
    void algorithmeNoneEstRefuse() {
        String header = Base64.getUrlEncoder().withoutPadding().encodeToString("{\"alg\":\"none\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String valeur = codecA(T0).creer(1, "ADMIN", Duration.ofHours(1)).valeur();
        String[] parties = valeur.split("\\.");
        assertTrue(codecA(T0).verifier(header + "." + parties[1] + ".").isEmpty());
    }

    @Test
    void chaqueJetonAUnIdentifiantUnique() {
        JwtCodec codec = codecA(T0);
        assertNotEquals(codec.creer(1, "ADMIN", Duration.ofHours(1)).jti(), codec.creer(1, "ADMIN", Duration.ofHours(1)).jti());
    }

    @Test
    void secretTropCourtEstInterdit() {
        assertThrows(IllegalArgumentException.class, () -> new JwtCodec("court".getBytes(StandardCharsets.UTF_8), Clock.systemUTC()));
    }
}
