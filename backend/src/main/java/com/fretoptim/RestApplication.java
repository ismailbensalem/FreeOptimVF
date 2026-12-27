package com.fretoptim;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;

/**
 * Point d'entrée JAX-RS : toutes les ressources REST sont servies sous /api.
 * URL complète en local : http://localhost:8080/fretoptim/api/...
 */
@ApplicationPath("/api")
public class RestApplication extends Application {
}
