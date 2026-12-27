package com.fretoptim.flotte;

import com.fretoptim.compte.Entreprise;
import com.fretoptim.compte.StatutValidation;
import com.fretoptim.compte.Utilisateur;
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
import java.util.Objects;

/** Chauffeur : fiche gérée par le transporteur, sans compte utilisateur (décision D4). */
@Entity
@Table(name = "chauffeur")
public class Chauffeur {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "entreprise_id", nullable = false, updatable = false)
    private Entreprise entreprise;

    @Column(nullable = false, length = 100)
    private String nom;

    @Column(nullable = false, length = 100)
    private String prenom;

    @Column(name = "numero_identite", nullable = false, length = 30)
    private String numeroIdentite;

    @Column(name = "numero_permis", nullable = false, length = 30)
    private String numeroPermis;

    @Column(name = "categorie_permis", nullable = false, length = 10)
    private String categoriePermis;

    @Column(name = "expiration_permis", nullable = false)
    private LocalDate expirationPermis;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutValidation statut = StatutValidation.EN_ATTENTE;

    @Column(length = 1000)
    private String motif;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "validateur_id")
    private Utilisateur validateur;

    @Column(name = "date_decision")
    private Instant dateDecision;

    @Column(name = "date_creation", nullable = false, updatable = false)
    private Instant dateCreation = Instant.now();

    @Version
    private long version;

    protected Chauffeur() {
        // JPA
    }

    public Chauffeur(Entreprise entreprise) {
        this.entreprise = entreprise;
    }

    /**
     * Met à jour la fiche. Si l'identité ou le permis changent sur une fiche déjà vérifiée,
     * elle repasse EN_ATTENTE : l'admin doit vérifier les nouvelles informations. Renvoie true dans ce cas.
     */
    public boolean modifier(String nom, String prenom, String numeroIdentite, String numeroPermis,
                            String categoriePermis, LocalDate expirationPermis) {
        boolean verifie = !Objects.equals(this.numeroIdentite, numeroIdentite)
                || !Objects.equals(this.numeroPermis, numeroPermis)
                || !Objects.equals(this.categoriePermis, categoriePermis)
                || !Objects.equals(this.expirationPermis, expirationPermis);
        boolean retourEnAttente = id != null && verifie && statut != StatutValidation.EN_ATTENTE;
        this.nom = nom;
        this.prenom = prenom;
        this.numeroIdentite = numeroIdentite;
        this.numeroPermis = numeroPermis;
        this.categoriePermis = categoriePermis;
        this.expirationPermis = expirationPermis;
        if (retourEnAttente) {
            this.statut = StatutValidation.EN_ATTENTE;
            this.motif = null;
            this.validateur = null;
            this.dateDecision = null;
        }
        return retourEnAttente;
    }

    public void valider(Utilisateur admin, Instant quand) {
        this.statut = StatutValidation.VALIDE;
        this.motif = null;
        this.validateur = admin;
        this.dateDecision = quand;
    }

    public void refuser(Utilisateur admin, String motif, Instant quand) {
        this.statut = StatutValidation.REFUSE;
        this.motif = motif;
        this.validateur = admin;
        this.dateDecision = quand;
    }

    public Long getId() {
        return id;
    }

    public Entreprise getEntreprise() {
        return entreprise;
    }

    public String getNom() {
        return nom;
    }

    public String getPrenom() {
        return prenom;
    }

    public String getNomComplet() {
        return prenom + " " + nom;
    }

    public String getNumeroIdentite() {
        return numeroIdentite;
    }

    public String getNumeroPermis() {
        return numeroPermis;
    }

    public String getCategoriePermis() {
        return categoriePermis;
    }

    public LocalDate getExpirationPermis() {
        return expirationPermis;
    }

    public StatutValidation getStatut() {
        return statut;
    }

    public String getMotif() {
        return motif;
    }

    public Utilisateur getValidateur() {
        return validateur;
    }

    public Instant getDateDecision() {
        return dateDecision;
    }
}
