package com.fretoptim.offre;

import com.fretoptim.compte.Entreprise;
import com.fretoptim.compte.Utilisateur;
import com.fretoptim.demande.DemandeTransport;
import com.fretoptim.flotte.Camion;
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
@Table(name = "offre")
public class Offre {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "demande_id", nullable = false, updatable = false)
    private DemandeTransport demande;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "entreprise_id", nullable = false, updatable = false)
    private Entreprise entreprise;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "auteur_id", nullable = false, updatable = false)
    private Utilisateur auteur;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "camion_id", nullable = false, updatable = false)
    private Camion camion;

    @Column(nullable = false, precision = 12, scale = 2, updatable = false)
    private BigDecimal prix;

    @Column(length = 1000, updatable = false)
    private String commentaire;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutOffre statut = StatutOffre.EN_ATTENTE;

    @Column(name = "date_proposition", nullable = false, updatable = false)
    private Instant dateProposition = Instant.now();

    @Column(name = "date_decision")
    private Instant dateDecision;

    @Version
    private long version;

    protected Offre() {
        // JPA
    }

    public Offre(DemandeTransport demande, Entreprise entreprise, Utilisateur auteur, Camion camion,
                 BigDecimal prix, String commentaire) {
        this.demande = demande;
        this.entreprise = entreprise;
        this.auteur = auteur;
        this.camion = camion;
        this.prix = prix;
        this.commentaire = commentaire;
    }

    public void accepter(Instant quand) {
        this.statut = StatutOffre.ACCEPTEE;
        this.dateDecision = quand;
    }

    public void nePasRetenir(Instant quand) {
        this.statut = StatutOffre.NON_RETENUE;
        this.dateDecision = quand;
    }

    public Long getId() {
        return id;
    }

    public DemandeTransport getDemande() {
        return demande;
    }

    public Entreprise getEntreprise() {
        return entreprise;
    }

    public Utilisateur getAuteur() {
        return auteur;
    }

    public Camion getCamion() {
        return camion;
    }

    public BigDecimal getPrix() {
        return prix;
    }

    public String getCommentaire() {
        return commentaire;
    }

    public StatutOffre getStatut() {
        return statut;
    }

    public Instant getDateProposition() {
        return dateProposition;
    }

    public Instant getDateDecision() {
        return dateDecision;
    }
}
