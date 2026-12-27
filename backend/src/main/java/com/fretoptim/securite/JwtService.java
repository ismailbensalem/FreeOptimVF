package com.fretoptim.securite;

import com.fretoptim.compte.Role;
import com.fretoptim.config.AppConfig;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Clock;
import java.util.Optional;

/** Accès CDI au {@link JwtCodec}, configuré avec le secret de FRETOPTIM_JWT_SECRET. */
@ApplicationScoped
public class JwtService {

    @Inject
    AppConfig config;

    private volatile JwtCodec codec;

    private JwtCodec codec() {
        if (codec == null) {
            codec = new JwtCodec(config.jwtSecret(), Clock.systemUTC());
        }
        return codec;
    }

    public JwtCodec.Jeton creer(long userId, Role role) {
        return codec().creer(userId, role.name(), AppConfig.DUREE_JETON);
    }

    public Optional<JwtCodec.Claims> verifier(String jeton) {
        return codec().verifier(jeton);
    }
}
