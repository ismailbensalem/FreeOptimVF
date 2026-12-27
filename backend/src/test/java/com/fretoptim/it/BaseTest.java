package com.fretoptim.it;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * Accès direct à la base de TEST, uniquement pour préparer des cas impossibles à créer par l'API
 * (ex. une demande dont la date d'expiration est passée). Variables lues dans .env
 * (chargé par scripts/run-integration-tests.ps1). Refuse de toucher une autre base que la base de test.
 */
final class BaseTest {

    private BaseTest() {
    }

    static int executer(String sql, Object... parametres) {
        String base = System.getenv("FRETOPTIM_DB_TEST_NAME");
        if (base == null || !base.endsWith("_test")) {
            throw new IllegalStateException("FRETOPTIM_DB_TEST_NAME absent ou ne désignant pas une base de test");
        }
        String url = "jdbc:postgresql://" + System.getenv("FRETOPTIM_DB_HOST") + ":" + System.getenv("FRETOPTIM_DB_PORT") + "/" + base;
        try (Connection c = DriverManager.getConnection(url, System.getenv("FRETOPTIM_DB_USER"), System.getenv("FRETOPTIM_DB_PASSWORD"));
             PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < parametres.length; i++) {
                ps.setObject(i + 1, parametres[i]);
            }
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Préparation de la base de test impossible", e);
        }
    }
}
