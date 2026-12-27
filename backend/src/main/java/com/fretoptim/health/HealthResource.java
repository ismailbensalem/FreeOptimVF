package com.fretoptim.health;

import jakarta.annotation.Resource;
import jakarta.annotation.security.PermitAll;
import jakarta.enterprise.context.RequestScoped;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * GET /api/health : indique si l'application répond et si PostgreSQL est joignable.
 * 200 si tout va bien, 503 si la base est inaccessible.
 */
@Path("/health")
@RequestScoped
@PermitAll
public class HealthResource {

    private static final Logger LOG = Logger.getLogger(HealthResource.class.getName());
    private static final int DB_TIMEOUT_SECONDS = 3;

    /** Datasource déclarée dans WildFly par scripts/setup-wildfly.ps1. */
    @Resource(lookup = "java:jboss/datasources/FretOptimDS")
    private DataSource dataSource;

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public Response health() {
        Map<String, Object> database = checkDatabase();
        boolean dbUp = "UP".equals(database.get("status"));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", dbUp ? "UP" : "DOWN");
        body.put("application", "FretOptim");
        body.put("timestamp", Instant.now().toString());
        body.put("database", database);

        return Response.status(dbUp ? Response.Status.OK : Response.Status.SERVICE_UNAVAILABLE)
                .entity(body)
                .build();
    }

    private Map<String, Object> checkDatabase() {
        Map<String, Object> db = new LinkedHashMap<>();
        long start = System.nanoTime();
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.setQueryTimeout(DB_TIMEOUT_SECONDS);
            try (ResultSet rs = statement.executeQuery(
                    "SELECT current_database(), current_setting('server_version'), "
                            + "to_regclass('public.schema_version') IS NOT NULL")) {
                rs.next();
                db.put("status", "UP");
                db.put("name", rs.getString(1));
                db.put("version", rs.getString(2));
                boolean migrated = rs.getBoolean(3);
                db.put("schemaVersion", migrated ? lastMigration(statement) : null);
            }
        } catch (SQLException e) {
            // Détail technique dans les logs serveur uniquement, jamais dans la réponse.
            LOG.log(Level.WARNING, "Health check : base de données inaccessible", e);
            db.put("status", "DOWN");
            db.put("message", "Base de données inaccessible");
        }
        db.put("responseTimeMs", (System.nanoTime() - start) / 1_000_000);
        return db;
    }

    /** Numéro de la dernière migration appliquée par database/migrate.ps1. */
    private int lastMigration(Statement statement) throws SQLException {
        try (ResultSet rs = statement.executeQuery("SELECT COALESCE(MAX(version), 0) FROM schema_version")) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
