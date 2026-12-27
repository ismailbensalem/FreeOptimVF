package com.fretoptim.compte;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** Jeton invalidé par une déconnexion ; conservé jusqu'à son expiration naturelle. */
@Entity
@Table(name = "jeton_revoque")
public class JetonRevoque {

    @Id
    @Column(length = 64)
    private String jti;

    @Column(nullable = false)
    private Instant expiration;

    protected JetonRevoque() {
        // JPA
    }

    public JetonRevoque(String jti, Instant expiration) {
        this.jti = jti;
        this.expiration = expiration;
    }

    public String getJti() {
        return jti;
    }

    public Instant getExpiration() {
        return expiration;
    }
}
