package com.fretoptim.mission;

import com.fretoptim.compte.Utilisateur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/** Incident déclaré sur une mission (D10, H6). La plateforme ne désigne jamais de responsable. */
@Entity
@Table(name = "incident")
public class Incident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mission_id", nullable = false, updatable = false)
    private Mission mission;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "auteur_id", nullable = false, updatable = false)
    private Utilisateur auteur;

    @Column(nullable = false, length = 2000, updatable = false)
    private String description;

    @Column(name = "date_heure_incident", nullable = false, updatable = false)
    private Instant dateHeureIncident;

    @Column(name = "date_declaration", nullable = false, updatable = false)
    private Instant dateDeclaration = Instant.now();

    protected Incident() {
        // JPA
    }

    public Incident(Mission mission, Utilisateur auteur, String description, Instant dateHeureIncident) {
        this.mission = mission;
        this.auteur = auteur;
        this.description = description;
        this.dateHeureIncident = dateHeureIncident;
    }

    public Long getId() {
        return id;
    }

    public Mission getMission() {
        return mission;
    }

    public Utilisateur getAuteur() {
        return auteur;
    }

    public String getDescription() {
        return description;
    }

    public Instant getDateHeureIncident() {
        return dateHeureIncident;
    }

    public Instant getDateDeclaration() {
        return dateDeclaration;
    }
}
