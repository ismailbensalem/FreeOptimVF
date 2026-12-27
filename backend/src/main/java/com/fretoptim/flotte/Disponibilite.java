package com.fretoptim.flotte;

import com.fretoptim.referentiel.Ville;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Disponibilité d'un camion (décision D5) : ville de départ, destination facultative, dates, capacité. */
@Entity
@Table(name = "disponibilite")
public class Disponibilite {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "camion_id", nullable = false, updatable = false)
    private Camion camion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ville_depart_id", nullable = false)
    private Ville villeDepart;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ville_destination_id")
    private Ville villeDestination;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin", nullable = false)
    private LocalDate dateFin;

    @Column(name = "capacite_disponible_kg", nullable = false, precision = 10, scale = 2)
    private BigDecimal capaciteDisponibleKg;

    @Column(name = "date_creation", nullable = false, updatable = false)
    private Instant dateCreation = Instant.now();

    protected Disponibilite() {
        // JPA
    }

    public Disponibilite(Camion camion) {
        this.camion = camion;
    }

    public void modifier(Ville villeDepart, Ville villeDestination, LocalDate dateDebut, LocalDate dateFin,
                         BigDecimal capaciteDisponibleKg) {
        this.villeDepart = villeDepart;
        this.villeDestination = villeDestination;
        this.dateDebut = dateDebut;
        this.dateFin = dateFin;
        this.capaciteDisponibleKg = capaciteDisponibleKg;
    }

    public Long getId() {
        return id;
    }

    public Camion getCamion() {
        return camion;
    }

    public Ville getVilleDepart() {
        return villeDepart;
    }

    public Ville getVilleDestination() {
        return villeDestination;
    }

    public LocalDate getDateDebut() {
        return dateDebut;
    }

    public LocalDate getDateFin() {
        return dateFin;
    }

    public BigDecimal getCapaciteDisponibleKg() {
        return capaciteDisponibleKg;
    }
}
