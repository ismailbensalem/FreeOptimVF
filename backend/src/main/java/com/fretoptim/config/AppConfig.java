package com.fretoptim.config;

import jakarta.enterprise.context.ApplicationScoped;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Configuration lue dans les variables d'environnement (fichier .env chargé par scripts/start-wildfly.ps1).
 * Aucun secret n'est écrit dans le code ni dans le dépôt.
 */
@ApplicationScoped
public class AppConfig {

    /** Durée de validité d'un jeton de connexion (hypothèse H9 validée). */
    public static final Duration DUREE_JETON = Duration.ofHours(8);

    /** Fuseau horaire métier (décision D6). */
    public static final java.time.ZoneId ZONE_METIER = java.time.ZoneId.of("Africa/Casablanca");

    /** Date du jour au fuseau métier. */
    public static java.time.LocalDate aujourdhui() {
        return java.time.LocalDate.now(ZONE_METIER);
    }
    private static final int TAILLE_MIN_SECRET = 32;

    public byte[] jwtSecret() {
        String secret = System.getenv("FRETOPTIM_JWT_SECRET");
        if (secret == null || secret.length() < TAILLE_MIN_SECRET) {
            throw new IllegalStateException(
                    "FRETOPTIM_JWT_SECRET absent ou trop court (minimum " + TAILLE_MIN_SECRET + " caractères)");
        }
        return secret.getBytes(StandardCharsets.UTF_8);
    }

    /** Dossier des pièces justificatives, hors du WAR et du dépôt Git (FRETOPTIM_UPLOAD_DIR). */
    public java.nio.file.Path uploadDir() {
        String dir = System.getenv("FRETOPTIM_UPLOAD_DIR");
        if (dir == null || dir.isBlank()) {
            throw new IllegalStateException("FRETOPTIM_UPLOAD_DIR n'est pas défini");
        }
        return java.nio.file.Path.of(dir).toAbsolutePath().normalize();
    }

    /** Taille maximale d'un fichier déposé (FRETOPTIM_UPLOAD_MAX_MB, 5 Mo par défaut — hypothèse H18). */
    public long uploadMaxOctets() {
        String mo = System.getenv("FRETOPTIM_UPLOAD_MAX_MB");
        long valeur = 5;
        if (mo != null && !mo.isBlank()) {
            try {
                valeur = Long.parseLong(mo.trim());
            } catch (NumberFormatException e) {
                throw new IllegalStateException("FRETOPTIM_UPLOAD_MAX_MB doit être un nombre entier de Mo");
            }
        }
        return valeur * 1024 * 1024;
    }

    /** true = envoi SMTP réel ; sinon (par défaut, « log ») aucune notification n'est envoyée, elle est journalisée. */
    public boolean mailSmtp() {
        return "smtp".equalsIgnoreCase(env("FRETOPTIM_MAIL_MODE", "log"));
    }

    public String smtpHost() {
        return env("FRETOPTIM_SMTP_HOST", "localhost");
    }

    public int smtpPort() {
        return Integer.parseInt(env("FRETOPTIM_SMTP_PORT", "587"));
    }

    public String smtpUser() {
        return env("FRETOPTIM_SMTP_USER", "");
    }

    public String smtpPassword() {
        return env("FRETOPTIM_SMTP_PASSWORD", "");
    }

    public String mailFrom() {
        return env("FRETOPTIM_MAIL_FROM", "no-reply@fretoptim.local");
    }

    private static String env(String nom, String parDefaut) {
        String v = System.getenv(nom);
        return v == null || v.isBlank() ? parDefaut : v.trim();
    }

    /** true = comptes de démonstration ENSIASD actifs (jamais en déploiement réel). */
    public boolean demoAccounts() {
        return "true".equalsIgnoreCase(System.getenv("FRETOPTIM_DEMO_ACCOUNTS"));
    }
}
