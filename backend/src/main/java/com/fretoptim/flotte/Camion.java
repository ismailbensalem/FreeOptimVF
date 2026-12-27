package com.fretoptim.flotte;

import com.fretoptim.compte.Entreprise;
import com.fretoptim.referentiel.TypeCamion;
import com.fretoptim.referentiel.Ville;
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

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "camion")
public class Camion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "entreprise_id", nullable = false, updatable = false)
    private Entreprise entreprise;

    @Column(nullable = false, length = 20)
    private String immatriculation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "type_camion_id", nullable = false)
    private TypeCamion type;

    @Column(name = "capacite_kg", nullable = false, precision = 10, scale = 2)
    private BigDecimal capaciteKg;

    @Column(name = "volume_m3", nullable = false, precision = 10, scale = 2)
    private BigDecimal volumeM3;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ville_actuelle_id", nullable = false)
    private Ville villeActuelle;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EtatCamion etat = EtatCamion.ACTIF;

    @Column(name = "date_creation", nullable = false, updatable = false)
    private Instant dateCreation = Instant.now();

    /** Verrou optimiste ; le verrou pessimiste du lot « offres » portera sur cette ligne (CONCEPTION, section 9). */
    @Version
    private long version;

    protected Camion() {
        // JPA
    }

    public Camion(Entreprise entreprise) {
        this.entreprise = entreprise;
    }

    public void modifier(String immatriculation, TypeCamion type, BigDecimal capaciteKg, BigDecimal volumeM3,
                         Ville villeActuelle, EtatCamion etat) {
        this.immatriculation = immatriculation;
        this.type = type;
        this.capaciteKg = capaciteKg;
        this.volumeM3 = volumeM3;
        this.villeActuelle = villeActuelle;
        this.etat = etat;
    }

    public Long getId() {
        return id;
    }

    public Entreprise getEntreprise() {
        return entreprise;
    }

    public String getImmatriculation() {
        return immatriculation;
    }

    public TypeCamion getType() {
        return type;
    }

    public BigDecimal getCapaciteKg() {
        return capaciteKg;
    }

    public BigDecimal getVolumeM3() {
        return volumeM3;
    }

    public Ville getVilleActuelle() {
        return villeActuelle;
    }

    public EtatCamion getEtat() {
        return etat;
    }

    public Instant getDateCreation() {
        return dateCreation;
    }
}
