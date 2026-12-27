package com.fretoptim.securite;

import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

/**
 * Création et vérification de jetons JWT signés HMAC-SHA256 (HS256), avec le JDK seul.
 * Classe sans dépendance au conteneur : testée unitairement (JwtCodecTest).
 */
public final class JwtCodec {

    private static final String ALGO_JWT = "HS256";
    private static final String ALGO_MAC = "HmacSHA256";
    private static final int TAILLE_MIN_SECRET = 32;
    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64D = Base64.getUrlDecoder();

    /** Contenu vérifié d'un jeton. */
    public record Claims(long userId, String role, String jti, Instant emisLe, Instant expireLe) {
    }

    /** Jeton émis. */
    public record Jeton(String valeur, String jti, Instant expireLe) {
    }

    private final byte[] secret;
    private final Clock clock;

    public JwtCodec(byte[] secret, Clock clock) {
        if (secret == null || secret.length < TAILLE_MIN_SECRET) {
            throw new IllegalArgumentException("Secret JWT trop court (minimum " + TAILLE_MIN_SECRET + " octets)");
        }
        this.secret = secret.clone();
        this.clock = clock;
    }

    public Jeton creer(long userId, String role, Duration duree) {
        Instant maintenant = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        Instant expiration = maintenant.plus(duree);
        String jti = UUID.randomUUID().toString();

        String header = Json.createObjectBuilder().add("alg", ALGO_JWT).add("typ", "JWT").build().toString();
        String payload = Json.createObjectBuilder()
                .add("sub", String.valueOf(userId))
                .add("role", role)
                .add("jti", jti)
                .add("iat", maintenant.getEpochSecond())
                .add("exp", expiration.getEpochSecond())
                .build().toString();

        String aSigner = encoder(header) + "." + encoder(payload);
        String valeur = aSigner + "." + B64.encodeToString(signer(aSigner));
        return new Jeton(valeur, jti, expiration);
    }

    /** Jeton valide (signature correcte, algorithme HS256, non expiré) ou vide. Ne lève jamais d'exception. */
    public Optional<Claims> verifier(String jeton) {
        try {
            if (jeton == null) {
                return Optional.empty();
            }
            String[] parties = jeton.split("\\.", -1);
            if (parties.length != 3) {
                return Optional.empty();
            }
            byte[] attendue = signer(parties[0] + "." + parties[1]);
            byte[] recue = B64D.decode(parties[2]);
            if (!MessageDigest.isEqual(attendue, recue)) {
                return Optional.empty();
            }
            JsonObject header = lireJson(parties[0]);
            if (!ALGO_JWT.equals(header.getString("alg", null))) {
                return Optional.empty();
            }
            JsonObject payload = lireJson(parties[1]);
            Instant expiration = Instant.ofEpochSecond(payload.getJsonNumber("exp").longValueExact());
            if (!clock.instant().isBefore(expiration)) {
                return Optional.empty();
            }
            return Optional.of(new Claims(
                    Long.parseLong(payload.getString("sub")),
                    payload.getString("role"),
                    payload.getString("jti"),
                    Instant.ofEpochSecond(payload.getJsonNumber("iat").longValueExact()),
                    expiration));
        } catch (RuntimeException e) {
            // Jeton mal formé (Base64, JSON, champ manquant...) : simplement refusé.
            return Optional.empty();
        }
    }

    private byte[] signer(String donnees) {
        try {
            Mac mac = Mac.getInstance(ALGO_MAC);
            mac.init(new SecretKeySpec(secret, ALGO_MAC));
            return mac.doFinal(donnees.getBytes(StandardCharsets.US_ASCII));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 indisponible", e);
        }
    }

    private static String encoder(String json) {
        return B64.encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    private static JsonObject lireJson(String partie) {
        String json = new String(B64D.decode(partie), StandardCharsets.UTF_8);
        try (JsonReader reader = Json.createReader(new StringReader(json))) {
            return reader.readObject();
        }
    }
}
