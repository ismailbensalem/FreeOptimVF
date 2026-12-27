package com.fretoptim.mission;

import com.fretoptim.demande.DemandeTransport;
import com.fretoptim.flotte.Camion;
import com.fretoptim.flotte.Chauffeur;
import com.fretoptim.offre.Offre;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.time.LocalDate;

/** Mission créée à l'acceptation d'une offre ; réserve le camion du jour de chargement au jour de livraison (H13). */
@Entity
@Table(name = "mission")
public class Mission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "demande_id", nullable = false, updatable = false)
    private DemandeTransport demande;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "offre_id", nullable = false, updatable = false)
    private Offre offre;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "camion_id", nullable = false, updatable = false)
    private Camion camion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "chauffeur_id")
    private Chauffeur chauffeur;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutMission statut = StatutMission.ATTRIBUEE;

    @Column(name = "date_debut", nullable = false, updatable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin", nullable = false, updatable = false)
    private LocalDate dateFin;

    @Column(name = "date_creation", nullable = false, updatable = false)
    private Instant dateCreation = Instant.now();

    @Version
    private long version;

    protected Mission() {
        // JPA
    }

    public Mission(Offre offre) {
        this.offre = offre;
        this.demande = offre.getDemande();
        this.camion = offre.getCamion();
        this.dateDebut = demande.getDateChargement();
        this.dateFin = demande.getDateLivraisonSouhaitee();
    }

    public void changerStatut(StatutMission nouveau) {
        this.statut = nouveau;
    }

    public void affecter(Chauffeur chauffeur) {
        this.chauffeur = chauffeur;
    }

    public Long getId() {
        return id;
    }

    public DemandeTransport getDemande() {
        return demande;
    }

    public Offre getOffre() {
        return offre;
    }

    public Camion getCamion() {
        return camion;
    }

    public Chauffeur getChauffeur() {
        return chauffeur;
    }

    public StatutMission getStatut() {
        return statut;
    }

    public LocalDate getDateDebut() {
        return dateDebut;
    }

    public LocalDate getDateFin() {
        return dateFin;
    }

    public Instant getDateCreation() {
        return dateCreation;
    }
}
